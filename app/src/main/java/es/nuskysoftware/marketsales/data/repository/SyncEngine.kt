package es.nuskysoftware.marketsales.data.repository

// Responsabilidad: Concilia los datos de negocio de Room y Firebase de cada cuenta. Las filas pendientes de Room constituyen la cola persistente de subida.

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import androidx.room.withTransaction
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import es.nuskysoftware.marketsales.data.local.database.AppDatabase
import es.nuskysoftware.marketsales.data.local.entity.*
import es.nuskysoftware.marketsales.utils.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.lang.reflect.Modifier

/**
 * Motor de conciliación de datos de negocio. Las filas pendientes de Room forman
 * la cola persistente de salida: la caída de red no elimina una modificación local.
 * La generación de cuenta evita restaurar datos anteriores a un reinicio confirmado.
 * @param context Contexto Android; se conserva únicamente su contexto de aplicación.
 */
class SyncEngine(context: Context) {
    private val app = context.applicationContext
    private val db = AppDatabase.getDatabase(app)
    private val fs = FirebaseFirestore.getInstance()
    // Exclusión mutua compartida por todas las instancias: evita dos conciliaciones simultáneas.
    companion object {
        private val mutex = Mutex()
        // Exclusivamente bajo mutex: no se conserva entre procesos ni se comparte entre cuentas.
        private var lastCompletedUid: String? = null
        private var lastCompletedAt = 0L
        private const val REDUNDANT_WINDOW_MS = 10_000L
    }

    // Comparte la exclusión mutua de la sincronización para no resubir filas durante el reinicio.
    suspend fun resetDebugData(uid: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            lastCompletedUid = null
            RecoveryGate(app).resetDebugData(uid)
        }
    }

    // Describe la correspondencia tabla Room ↔ colección Firebase, campo de propietario y clave primaria.
    internal data class Table(val name: String, val remote: String, val owner: String, val keys: List<String>, val type: Class<*>)
    // Se recorren también las filas inactivas; son necesarias para propagar una baja a otro dispositivo.
    private val tables = listOf(
        Table("categorias", "categorias", "userId", listOf("idCategoria"), CategoriaEntity::class.java),
        Table("articulos", "articulos", "userId", listOf("idArticulo"), ArticuloEntity::class.java),
        Table("mercadillos", "mercadillos", "userId", listOf("idMercadillo"), MercadilloEntity::class.java),
        Table("recibos", "recibos", "idUsuario", listOf("idRecibo"), ReciboEntity::class.java),
        Table("lineas_venta", "lineas_venta", "idUsuario", listOf("idMercadillo", "idLinea"), LineaVentaEntity::class.java),
        Table("LineasGastos", "LineasGastos", "idUsuario", listOf("idMercadillo", "numeroLinea"), LineaGastoEntity::class.java),
        Table("saldos_guardados", "saldosGuardados", "idUsuario", listOf("idRegistro"), SaldoGuardadoEntity::class.java),
        Table("empresa", "empresa", "userId", listOf("userId"), EmpresaEntity::class.java)
    )
    // Selecciona los campos de entidad que se pueden persistir.
    private fun fields(t: Table) = t.type.declaredFields.filter { !Modifier.isStatic(it.modifiers) && !it.isSynthetic }
    // Obtiene valores de referencia de la entidad para completar campos compatibles.
    private fun defaults(t: Table): Map<String, Any?> {
        // Los constructores sin argumentos proporcionan valores compatibles con documentos antiguos.
        val obj = if (t.type == SaldoGuardadoEntity::class.java) SaldoGuardadoEntity(idRegistro = "") else t.type.getDeclaredConstructor().newInstance()
        return fields(t).associate { it.isAccessible = true; it.name to it.get(obj) }
    }
    // Lee las filas del propietario; dirtyOnly limita la consulta a los cambios pendientes.
    private fun rows(t: Table, uid: String, dirtyOnly: Boolean = false): List<Map<String, Any?>> {
        val result = mutableListOf<Map<String, Any?>>()
        // El parámetro UID acota la lectura a una sola cuenta; el nombre de tabla procede de la lista interna.
        db.openHelper.readableDatabase.query("SELECT * FROM `${t.name}` WHERE `${t.owner}` = ?" + if (dirtyOnly) " AND sincronizadoFirebase = 0" else "", arrayOf(uid)).use { c ->
            while (c.moveToNext()) result += fields(t).associate { f ->
                val i = c.getColumnIndexOrThrow(f.name)
                f.name to when {
                    // Se conserva null como ausencia de valor, no como cero o cadena vacía.
                    c.isNull(i) -> null
                    // SQLite guarda los booleanos como enteros; Firebase espera valores booleanos.
                    f.type == Boolean::class.javaPrimitiveType -> (c.getInt(i) != 0)
                    c.getType(i) == Cursor.FIELD_TYPE_INTEGER -> c.getLong(i)
                    c.getType(i) == Cursor.FIELD_TYPE_FLOAT -> c.getDouble(i)
                    else -> c.getString(i)
                }
            }
        }
        return result
    }
    // Compone el identificador de documento a partir de las claves de la tabla.
    private fun id(t: Table, row: Map<String, Any?>) = t.keys.joinToString(if (t.name == "lineas_venta") "_" else "-") { row[it].toString() }
    // Extrae la marca de modificación de origen, independiente de la hora de subida.
    private fun modified(row: Map<String, Any?>) = (row["lastModified"] as? Number)?.toLong() ?: 0L
    // Representación estable para resolver empates de fecha; omite metadatos de transporte y stock.
    private fun fingerprint(row: Map<String, Any?>) = row.filterKeys { it !in setOf("sincronizadoFirebase", "fechaSync", "stock", "_generation") }.toSortedMap().toString()
    // Selecciona el contenido que prevalece por fecha y, en empate, por representación estable.
    private fun newer(a: Map<String, Any?>, b: Map<String, Any?>): Boolean = modified(a) > modified(b) || (modified(a) == modified(b) && fingerprint(a) > fingerprint(b))
    // Persiste la representación de una fila en su tabla local.
    private fun write(t: Table, row: Map<String, Any?>) {
        // Convierte los campos remotos a los tipos que espera SQLite antes de sustituir la fila por su clave.
        val cv = ContentValues()
        for (f in fields(t)) when (val v = row[f.name]) {
            null -> cv.putNull(f.name)
            is Boolean -> cv.put(f.name, if (v) 1 else 0)
            is Number -> if (f.type == Double::class.javaPrimitiveType || f.type == java.lang.Double::class.java) cv.put(f.name, v.toDouble()) else cv.put(f.name, v.toLong())
            else -> cv.put(f.name, v.toString())
        }
        db.openHelper.writableDatabase.insert(t.name, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE, cv)
    }
    // Aplica una fila remota en una transacción; la instantánea esperada protege frente a cambios locales posteriores.
    private suspend fun apply(t: Table, uid: String, remote: Map<String, Any?>, expected: Map<String, Any?>? = null) = db.withTransaction {
        val local = rows(t, uid).firstOrNull { id(t, it) == id(t, remote) }
        // Si hubo una edición mientras se enviaba la instantánea, no confirmamos ni sobrescribimos esa edición.
        if (local != null && expected != null && fingerprint(local) != fingerprint(expected)) return@withTransaction
        // Una revisión local más reciente conserva su prioridad frente al documento remoto.
        if (local != null && newer(local, remote)) return@withTransaction
        // Un mercadillo definitivo ya confirmado no se vuelve a modificar por una descarga.
        if (t.name == "mercadillos" && local != null && (local["estado"] as? Number)?.toInt() in 6..7 && local["sincronizadoFirebase"] == true) return@withTransaction
        // Antes de escribir, se comprueba que la clave no esté ocupada por un propietario distinto.
        val keys = t.keys.joinToString(" AND ") { "`$it` = ?" }
        val args = t.keys.map { remote[it].toString() }.toTypedArray()
        db.openHelper.readableDatabase.query("SELECT `${t.owner}` FROM `${t.name}` WHERE $keys", args).use { c ->
            check(!c.moveToFirst() || c.getString(0) == uid) { "Local owner mismatch" }
        }
        // El stock visible se reconstruye a partir del stock base y los movimientos aplicados aún no incorporados.
        val adjusted = if (t.name == "articulos" && remote["stockBase"] is Number) {
            val articleId = remote["idArticulo"].toString()
            val quantity = db.openHelper.readableDatabase.query("SELECT COALESCE(SUM(cantidad),0) FROM stock_movements WHERE idArticulo = ? AND idUsuario = ? AND aplicado = 1 AND incorporadoEnBase = 0", arrayOf(articleId, uid)).use { c -> c.moveToFirst(); c.getInt(0) }
            remote + ("stock" to ((remote["stockBase"] as Number).toInt() - quantity))
        } else remote
        // La fecha de creación de un mercadillo es inmutable; un cliente antiguo puede omitirla.
        val preservingCreation = if (t.name == "mercadillos" && local?.get("creadoEn") != null)
            adjusted + ("creadoEn" to local["creadoEn"]) else adjusted
        // La elegibilidad PDF es inmutable; clientes anteriores pueden no conocerla.
        val preservingPdf = if (t.name == "recibos" && local?.get("pdfOriginal") == true)
            preservingCreation + ("pdfOriginal" to true) else preservingCreation
        val confirmed = preservingPdf + ("sincronizadoFirebase" to true)
        // Evita invalidar observadores Room con una fila idéntica (puede provocar otro ciclo).
        if (local == null || fields(t).any { local[it.name] != confirmed[it.name] }) write(t, confirmed)
    }
    // Registra exclusivamente etapa y código de error, sin datos personales ni documentos.
    private suspend fun <T> diagnosticPhase(phase: String, block: suspend () -> T): T {
        try { return block() }
        catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Exception) {
            val code = (e as? com.google.firebase.firestore.FirebaseFirestoreException)?.code?.name ?: e.javaClass.simpleName
            android.util.Log.w("MarketSalesSync", phase+" / "+code)
            throw e
        }
    }
    // Consulta solo Room: no consume lecturas remotas. Incluye perfil y obligaciones de stock.
    private fun hasPending(uid: String): Boolean {
        val checks = tables.map { it.name to it.owner } + listOf("usuarios" to "uid", "stock_movements" to "idUsuario")
        return checks.any { (table, owner) ->
            db.openHelper.readableDatabase.query(
                "SELECT 1 FROM `$table` WHERE `$owner` = ? AND sincronizadoFirebase = 0 LIMIT 1",
                arrayOf(uid)
            ).use { it.moveToFirst() }
        }
    }

    // Concilia un propietario en IO bajo exclusión mutua, incluidas bajas y cambios pendientes.
    suspend fun sync(uid: String, forceRefresh: Boolean = false) = withContext(Dispatchers.IO) { mutex.withLock {
        // Verifica la sesión antes de cualquier red. El perfil se concilia antes de resolver el acceso a datos.
        if (!DemoAccess.canSync(uid)) return@withLock
        val gate = RecoveryGate(app)
        // Un ciclo exitoso reciente cubre peticiones duplicadas, nunca modificaciones pendientes
        // ni recuperación pendiente. Los ciclos periódicos siguen forzando lectura del servidor.
        if (!forceRefresh && lastCompletedUid == uid &&
            android.os.SystemClock.elapsedRealtime() - lastCompletedAt < REDUNDANT_WINDOW_MS &&
            gate.canPull(uid) && !hasPending(uid)) {
            if (es.nuskysoftware.marketsales.BuildConfig.DEBUG)
                android.util.Log.i("MarketSalesSync", "Redundant sync skipped: no pending rows")
            return@withLock
        }
        // Un fallo o salida anticipada no debe habilitar el filtro de duplicados.
        lastCompletedUid = null
        if (es.nuskysoftware.marketsales.BuildConfig.DEBUG)
            android.util.Log.i("MarketSalesSync", "Sync started")
        if (es.nuskysoftware.marketsales.BuildConfig.DEBUG) {
            val saldos = db.saldoGuardadoDao()
            android.util.Log.i("MarketSalesSync", "Saldos Room: total="+saldos.getAllByUser(uid).first().size+", pendientes="+saldos.getNoSincronizados(uid).size)
            val gastos = db.lineasGastosDao()
            android.util.Log.i("MarketSalesSync", "Gastos Room: total="+gastos.contarPorUsuario(uid)+", pendientes="+gastos.getPendientesSync(uid).size)
        }
        diagnosticPhase("profile") { syncProfile(uid) }
        // Una generación no autorizada, reservada o en reinicio detiene la conciliación sin borrar pendientes.
        val generation = diagnosticPhase("recovery") { RecoveryGate(app).prepare(uid) } ?: run {
            android.util.Log.w("MarketSalesSync", "Sync paused: recovery state")
            return@withLock
        }
        for (t in tables) {
            if (!DemoAccess.canSync(uid)) return@withLock
            // La subida parte únicamente de las filas marcadas como pendientes en Room.
            val pendingRows = diagnosticPhase("read:"+t.remote) { rows(t, uid, true) }
            if (es.nuskysoftware.marketsales.BuildConfig.DEBUG && t.name in setOf("LineasGastos", "saldos_guardados")) android.util.Log.i("MarketSalesSync", t.remote+": pendientes="+pendingRows.size)
            for (row in pendingRows) {
                if (!DemoAccess.canSync(uid)) return@withLock
                val ref = fs.collection(t.remote).document(id(t, row))
                // Firebase compara y escribe la revisión ganadora de forma transaccional.
                val winner = diagnosticPhase("upload:"+t.remote) { fs.runTransaction { tx ->
                    check(DemoAccess.canSync(uid))
                    // El control de generación impide que una instalación antigua vuelva a subir datos borrados.
                    val control = tx.get(fs.collection("account_data_state").document(uid))
                    check((control.getString("generation") ?: "legacy") == generation) { "Account generation changed" }
                    check(control.getString("deleting") == null) { "Deletion pending" }
                    val snap = tx.get(ref)
                    val remote = snap.data
                    check(remote == null || remote[t.owner] == uid) { "Owner mismatch" }
                    // Solo se compara el contenido que pertenece a la generación actualmente autorizada.
                    val current = remote?.takeIf { (it["_generation"] ?: "legacy") == generation }
                    val selected = if (current != null && newer(current, row)) defaults(t) + current else row
                    // No perder el dato de creación al conciliar clientes con esquemas anteriores.
                    val winner = when (t.name) {
                        "mercadillos" -> selected + ("creadoEn" to (current?.get("creadoEn") ?: row["creadoEn"]))
                        "recibos" -> selected + ("pdfOriginal" to (current?.get("pdfOriginal") == true || row["pdfOriginal"] == true))
                        else -> selected
                    }
                    tx.set(ref, winner + mapOf("_generation" to generation, "sincronizadoFirebase" to true))
                    if (t.name == "articulos" && winner["stockBase"] == null) winner + ("stockBase" to winner["stock"]) else winner
                }.await() }
                // La confirmación local incluye la instantánea enviada; protege ediciones posteriores.
                diagnosticPhase("confirm:"+t.remote) { apply(t, uid, winner, row) }
                if (es.nuskysoftware.marketsales.BuildConfig.DEBUG && t.name in setOf("LineasGastos", "saldos_guardados")) android.util.Log.i("MarketSalesSync", t.remote+": subida confirmada por Firebase")
            }
            // Descarga revisiones individuales, incluidas las bajas. Contar registros no detecta modificaciones.
            if (RecoveryGate(app).canPull(uid)) {
                val docs = diagnosticPhase("download:"+t.remote) { fs.collection(t.remote).whereEqualTo(t.owner, uid).get(Source.SERVER).await() }
                if (es.nuskysoftware.marketsales.BuildConfig.DEBUG && t.name in setOf("LineasGastos", "saldos_guardados")) android.util.Log.i("MarketSalesSync", t.remote+": documentos remotos="+docs.size())
                for (doc in docs.documents) {
                    if (!DemoAccess.canSync(uid)) return@withLock
                    val raw = doc.data ?: continue
                    if ((raw["_generation"] ?: "legacy") != generation) continue
                    // Completa campos nuevos con sus valores por defecto sin inventar una fecha de modificación.
                    val row = defaults(t).toMutableMap().apply { putAll(raw) }
                    row["lastModified"] = (raw["lastModified"] as? Number)?.toLong() ?: 0L
                    if (t.name == "articulos" && raw["stockBase"] == null) row["stockBase"] = raw["stock"]
                    // Admite el identificador de gasto de versiones anteriores sin fabricar datos que falten.
                    if (t.name == "LineasGastos" && row["numeroLinea"].toString().isBlank()) row["numeroLinea"] = raw["idLineaGasto"] ?: continue
                    if (t.keys.any { row[it].toString().isBlank() }) continue
                    // Normaliza la fecha visible y su representación ordenable cuando se descarga un mercadillo.
                    if (t.name == "mercadillos") {
                        val day = CalendarDates.epochDay(row["fecha"].toString())
                        row["fechaEpochDay"] = day
                        if (day != null) row["fecha"] = CalendarDates.display(day)
                    }
                    if (t.name == "saldos_guardados") {
                        val day = CalendarDates.epochDay(row["fechaMercadillo"].toString())
                        row["fechaEpochDay"] = day
                        if (day != null) row["fechaMercadillo"] = CalendarDates.display(day)
                    }
                    diagnosticPhase("apply:"+t.remote) { apply(t, uid, row) }
                }
            }
        }
        diagnosticPhase("stock") { syncStock(uid, generation) }
        // Solo revisar duplicados futuros después de descargar todas las operaciones del propietario.
        // La baja lógica se sincroniza como cualquier edición; nunca borra filas ni tickets.
        if (RecoveryGate(app).canPull(uid) && DemoAccess.canSync(uid)) {
            val changed = FreePlanningReconciler(db).apply(uid)
            if (changed > 0) es.nuskysoftware.marketsales.work.BusinessSyncScheduler.request(app)
        }
        // Recalcula las existencias con la misma base y unión de movimientos en todos los dispositivos.
        db.withTransaction {
            val sql = db.openHelper.writableDatabase
            sql.execSQL("UPDATE articulos SET stock = stockBase - COALESCE((SELECT SUM(cantidad) FROM stock_movements m WHERE m.idUsuario = articulos.userId AND m.idArticulo = articulos.idArticulo AND m.aplicado = 1 AND m.incorporadoEnBase = 0),0) WHERE userId = ? AND stockBase IS NOT NULL AND stock IS NOT (stockBase - COALESCE((SELECT SUM(cantidad) FROM stock_movements m WHERE m.idUsuario = articulos.userId AND m.idArticulo = articulos.idArticulo AND m.aplicado = 1 AND m.incorporadoEnBase = 0),0))", arrayOf(uid))
        }
        // Notifica las escrituras SQL directas a los observadores de Room para refrescar la interfaz.
        db.invalidationTracker.refreshVersionsAsync()
        if (DemoAccess.canSync(uid)) {
            lastCompletedUid = uid
            lastCompletedAt = android.os.SystemClock.elapsedRealtime()
            if (es.nuskysoftware.marketsales.BuildConfig.DEBUG)
                android.util.Log.i("MarketSalesSync", "Sync completed")
        }
    } }
    // Concilia el perfil y publica el estado de la fila realmente guardada.
    private suspend fun syncProfile(uid: String) {
        val t = Table("usuarios", "usuarios", "uid", listOf("uid"), UserEntity::class.java)
        val local = rows(t, uid).firstOrNull()
        val ref = fs.collection("usuarios").document(uid)
        val winner = fs.runTransaction { tx ->
            check(DemoAccess.canSync(uid))
            val snap = tx.get(ref)
            val raw = snap.data
            val profileFields = fields(t).map { it.name }.toSet()
            val remote = raw?.let { defaults(t) + it.filterKeys { key -> key in profileFields } + mapOf("uid" to uid, "lastModified" to ((it["lastModified"] as? Number)?.toLong() ?: 0L)) }
            val selected = if (local != null && (remote == null || newer(local, remote))) local else remote ?: return@runTransaction null
            // El plan remoto es autoridad: una revisión local del perfil nunca puede cambiarlo.
            val serverPremium = raw?.get("esPremium") as? Boolean ?: false
            val result = selected.filterKeys { it in profileFields } +
                mapOf("sincronizadoFirebase" to true, "esPremium" to serverPremium)
            // Solo se escriben los campos del perfil; los metadatos de suscripción
            // y cualquier otro campo exclusivo del servidor permanecen intactos.
            if (raw == null) tx.set(ref, result)
            else {
                val changes = result.filter { (key, value) -> key != "esPremium" && (!raw.containsKey(key) || raw[key] != value) }
                if (changes.isNotEmpty()) tx.set(ref, changes, com.google.firebase.firestore.SetOptions.merge())
            }
            result
        }.await() ?: return
        if (!DemoAccess.canSync(uid)) return
        if (winner["esPremium"] != true) db.receiptDocumentDao().pauseForFree(uid)
        apply(t, uid, winner, local)
        // El plan del servidor prevalece incluso si hay una edición local de perfil más reciente.
        if (!DemoAccess.canSync(uid)) return
        if (db.userDao().isPremium(uid) != (winner["esPremium"] == true))
            db.userDao().updateUserPremium(uid, winner["esPremium"] == true)
        // apply() puede descartar una instantánea antigua; publica el perfil realmente guardado, no el resultado remoto.
        db.userDao().getUserById(uid)?.let { account ->
            ConfigurationManager.applyAccountFromRoom(uid, account.esPremium, account.email, account.displayName)
        }
    }
    // Concilia movimientos de stock de la generación activa y reconstruye existencias.
    private suspend fun syncStock(uid: String, generation: String) {
        val dao = db.stockMovementDao()
        // Los movimientos se identifican individualmente; una venta de otro dispositivo no sustituye otra.
        for (m in dao.allForOwner(uid)) {
            if (!DemoAccess.canSync(uid)) return
            if (m.sincronizadoFirebase) continue
            val ref = fs.collection("stock_movements").document(m.idMovimiento)
            fs.runTransaction { tx ->
                val control = tx.get(fs.collection("account_data_state").document(uid))
                check((control.getString("generation") ?: "legacy") == generation && control.getString("deleting") == null)
                val old = tx.get(ref)
                check(!old.exists() || old.getString("idUsuario") == uid)
                tx.set(ref, mapOf("idMovimiento" to m.idMovimiento, "idUsuario" to uid, "idRecibo" to m.idRecibo, "idArticulo" to m.idArticulo, "cantidad" to m.cantidad, "creadoEn" to m.creadoEn, "_generation" to generation))
            }.await()
            // Solo se marca enviado tras la confirmación de Firebase; la identidad permite reintentar sin duplicar.
            dao.markUploaded(m.idMovimiento, uid)
        }
        if (!RecoveryGate(app).canPull(uid)) return
        val docs = fs.collection("stock_movements").whereEqualTo("idUsuario", uid).get(Source.SERVER).await()
        for (doc in docs.documents) {
            if ((doc.getString("_generation") ?: "legacy") != generation || !DemoAccess.canSync(uid)) continue
            val m = StockMovementEntity(idMovimiento = doc.id, idUsuario = uid, idRecibo = doc.getString("idRecibo") ?: "", idArticulo = doc.getString("idArticulo") ?: continue, cantidad = (doc.getLong("cantidad") ?: continue).toInt(), creadoEn = doc.getLong("creadoEn") ?: 0, sincronizadoFirebase = true)
            // Inserta el movimiento recibido en la cola local; el DAO controla identidades ya existentes.
            dao.enqueue(listOf(m))
        }
        // Aplica las obligaciones que aún falten; si quedan pendientes, el trabajo debe reintentarse.
        check(StockMovementProcessor(db).processPending(uid)) { "Stock still pending" }
    }
}
