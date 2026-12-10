// app/src/main/java/es/nuskysoftware/marketsales/data/repository/ArticuloRepository.kt
package es.nuskysoftware.marketsales.data.repository

// Responsabilidad: Gestiona artículos, precios, existencias y cambios locales del catálogo de cada propietario.
import es.nuskysoftware.marketsales.utils.DemoAccess


import androidx.room.withTransaction
import android.content.Context
import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import es.nuskysoftware.marketsales.data.local.dao.ArticuloDao
import es.nuskysoftware.marketsales.data.local.database.AppDatabase
import es.nuskysoftware.marketsales.data.local.entity.ArticuloEntity
import es.nuskysoftware.marketsales.utils.ConfigurationManager
import es.nuskysoftware.marketsales.utils.ConnectivityObserver
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * ArticuloRepository V11 - Market Sales
 *
 * ARQUITECTURA HÍBRIDA "RELOJ SUIZO":
 * - Local First: Toda operación se ejecuta primero en Room
 * - Sync When Possible: Sincronización automática cuando hay conexión
 * - Never Block UI: La interfaz nunca espera operaciones de red
 * - Graceful Degradation: Funcionamiento completo offline
 * - Filtrado por usuario: Cada usuario solo ve sus datos
 */
class ArticuloRepository(
    context: Context,
    private val database: AppDatabase = AppDatabase.getDatabase(context),
    observeNetwork: Boolean = true
) : java.io.Closeable {
    private val appContext = context.applicationContext
    private val articuloDao: ArticuloDao = database.articuloDao()
    private val firestore = FirebaseFirestore.getInstance()
    private val connectivityObserver = ConnectivityObserver(context)
    private val repositoryScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val localDb = database

    companion object {
        private const val TAG = "ArticuloRepository"
        private val uploadMutex = Mutex()
    }

    init {
        es.nuskysoftware.marketsales.work.BusinessSyncScheduler.request(appContext)
    }

    override fun close() {
        repositoryScope.cancel()
        connectivityObserver.close()
    }

    /** Push only: a background stock retry must never pull a stale server snapshot. */
    // Solicita o ejecuta la subida de cambios locales pendientes para el propietario indicado.
    suspend fun sincronizarPendientesLocales(uid: String) {
        if (DemoAccess.canSync(uid)) SyncEngine(appContext).sync(uid)
    }

    // ========== OPERACIONES PRINCIPALES ==========

    /**
     * Obtiene todos los artículos del usuario actual
     */
    fun getArticulosUsuarioActual(): Flow<List<ArticuloEntity>> {
        return ConfigurationManager.usuarioLogueado.flatMapLatest { uid ->
            val owner = uid ?: es.nuskysoftware.marketsales.utils.AppModePolicy.DEMO_USER_ID
            articuloDao.getArticulosByUser(owner)
        }
    }

    /**
     * Obtiene artículos filtrados por categoría
     */
    fun getArticulosByCategoria(categoriaId: String): Flow<List<ArticuloEntity>> {
        return ConfigurationManager.usuarioLogueado.flatMapLatest { uid ->
            articuloDao.getArticulosByUserAndCategoria(uid ?: es.nuskysoftware.marketsales.utils.AppModePolicy.DEMO_USER_ID, categoriaId)
        }
    }

    /**
     * Crea un nuevo artículo - PATRÓN HÍBRIDO
     */
    suspend fun crearArticulo(
        nombre: String,
        idCategoria: String,
        precioVenta: Double,
        precioCoste: Double? = null,
        stock: Int? = null,
        controlarStock: Boolean = false,
        controlarCoste: Boolean = false,
        favorito: Boolean = false,
        fotoUri: String? = null
    ): String = withContext(Dispatchers.IO) {
        val userId = ConfigurationManager.getCurrentUserId()
            ?: throw IllegalStateException(es.nuskysoftware.marketsales.utils.StringResourceManager.getString("sin_usuario_articulo", ConfigurationManager.idioma.value))

        RecoveryGate(appContext).beforeWrite(userId)
        Log.d(TAG, "🔄 Creando artículo para usuario: $userId")

        // Free puede mantener el catálogo, pero no activar el control de costes ni existencias.
        val premium = DemoAccess.mode() == es.nuskysoftware.marketsales.utils.AppMode.PREMIUM
        val nuevoArticulo = ArticuloEntity(
            userId = userId,
            nombre = nombre,
            idCategoria = idCategoria.ifBlank { CatalogDefaults.ensure(database, userId) },
            precioVenta = es.nuskysoftware.marketsales.utils.Money.round(precioVenta),
            precioCoste = if (premium) precioCoste?.let { es.nuskysoftware.marketsales.utils.Money.round(it) } else null,
            stock = if (premium) stock else null,
            controlarStock = premium && controlarStock,
            controlarCoste = premium && controlarCoste,
            favorito = favorito,
            fotoUri = fotoUri,
            sincronizadoFirebase = false
        )

        try {
            // 1. GUARDAR EN ROOM PRIMERO (respuesta inmediata)
            localDb.withTransaction {
                DemoAccess.requireOwner(userId)
                DemoAccess.checkLimit("articulos", articuloDao.contarDemo(userId))
                es.nuskysoftware.marketsales.utils.AppModePolicy.catalogCreationLimitKey(DemoAccess.mode(), "articulos", articuloDao.getArticuloCountByUser(userId))?.let { DemoAccess.deny(it) }
                val allowed = DemoAccess.mode() == es.nuskysoftware.marketsales.utils.AppMode.PREMIUM
                articuloDao.insertArticulo(if (allowed) nuevoArticulo else nuevoArticulo.copy(favorito = false, precioCoste = null, stock = null, stockBase = null, controlarStock = false, controlarCoste = false))
            }
            Log.d(TAG, "✅ Artículo guardado en Room: ${nuevoArticulo.nombre}")

            // 2. INTENTAR SINCRONIZAR CON FIREBASE
            sincronizarArticuloConFirebase(nuevoArticulo)

            return@withContext nuevoArticulo.idArticulo

        } catch (e: Exception) {
            Log.e(TAG, "❌ Error creando artículo", e)
            throw e
        }
    }

    /**
     * Actualiza un artículo existente - PATRÓN HÍBRIDO
     */
    suspend fun actualizarArticulo(articulo: ArticuloEntity): Boolean = withContext(Dispatchers.IO) {
        try {
            DemoAccess.requireOwner(articulo.userId)
            // La edición Free conserva los campos Premium de la fila persistida, no los valores
            // vacíos del formulario. También conserva los movimientos de stock pendientes.
            val articuloActualizado = database.withTransaction {
                DemoAccess.requireOwner(articulo.userId)
                val anterior = articuloDao.getArticuloById(articulo.idArticulo) ?: error("Article not found")
                check(anterior.userId == articulo.userId)
                val premium = DemoAccess.mode() == es.nuskysoftware.marketsales.utils.AppMode.PREMIUM
                val applied = database.stockMovementDao().allForOwner(articulo.userId).filter { it.idArticulo == articulo.idArticulo && it.aplicado && !it.incorporadoEnBase }.sumOf { it.cantidad }
                val actualizado = articulo.copy(
                    favorito = if (premium) articulo.favorito else anterior.favorito,
                    stock = if (premium) articulo.stock else anterior.stock,
                    stockBase = if (premium) articulo.stock?.plus(applied) else anterior.stockBase,
                    controlarStock = if (premium) articulo.controlarStock else anterior.controlarStock,
                    controlarCoste = if (premium) articulo.controlarCoste else anterior.controlarCoste,
                    precioVenta = es.nuskysoftware.marketsales.utils.Money.round(articulo.precioVenta),
                    precioCoste = if (premium) articulo.precioCoste?.let { es.nuskysoftware.marketsales.utils.Money.round(it) } else anterior.precioCoste,
                    version = anterior.version + 1,
                    lastModified = System.currentTimeMillis(),
                    sincronizadoFirebase = false
                )
                articuloDao.updateArticulo(actualizado)
                actualizado
            }
            Log.d(TAG, "✅ Artículo actualizado en Room: ${articuloActualizado.nombre}")

            // 2. INTENTAR SINCRONIZAR CON FIREBASE
            sincronizarArticuloConFirebase(articuloActualizado)

            true
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error actualizando artículo", e)
            false
        }
    }

    /**
     * Registra una entrada aditiva o fija el recuento físico de un artículo Premium.
     * El ajuste físico aplica primero las ventas locales aún pendientes para evitar que se descuenten
     * otra vez después del recuento; todo se confirma en una transacción Room y se sincroniza al terminar.
     *
     * @param idArticulo Identificador estable del artículo que se modifica.
     * @param owner Cuenta propietaria, que debe coincidir con la sesión actual.
     * @param unidades Unidades que se añaden o nuevo recuento físico, según `esEntrada`.
     * @param esEntrada `true` suma unidades; `false` sustituye la existencia por el recuento físico.
     * @throws IllegalStateException Si la cuenta, modalidad o artículo no permite gestionar existencias.
     * @throws IllegalArgumentException Si la cantidad queda fuera del intervalo admitido.
     */
    suspend fun actualizarStockInventario(
        idArticulo: String,
        owner: String,
        unidades: Int,
        esEntrada: Boolean
    ) = withContext(Dispatchers.IO) {
        DemoAccess.requireOwner(owner)
        check(DemoAccess.mode() == es.nuskysoftware.marketsales.utils.AppMode.PREMIUM) {
            "Inventory stock is available only in Premium"
        }
        require(if (esEntrada) unidades in 1..999999 else unidades in 0..999999) {
            "Stock quantity is outside the allowed range"
        }
        RecoveryGate(appContext).beforeWrite(owner)

        database.withTransaction {
            DemoAccess.requireOwner(owner)
            val articulo = articuloDao.getArticuloById(idArticulo, owner)
                ?: error("Article not found")
            check(articulo.userId == owner && articulo.activo && articulo.controlarStock && articulo.stock != null) {
                "Article has no active stock tracking"
            }
            val movimientosDao = database.stockMovementDao()

            // Un recuento físico ya incluye las ventas confirmadas conocidas por este dispositivo.
            // Aplicar sus obligaciones antes del recuento impide que el trabajador las descuente después.
            if (!esEntrada) {
                movimientosDao.pending()
                    .filter { it.idUsuario == owner && it.idArticulo == idArticulo }
                    .forEach { movimiento ->
                        check(movimientosDao.applyStock(idArticulo, owner, movimiento.cantidad) == 1) {
                            "Article missing while applying stock movement ${movimiento.idMovimiento}"
                        }
                        movimientosDao.markApplied(movimiento.idMovimiento)
                    }
            }

            val actual = articuloDao.getArticuloById(idArticulo, owner)
                ?: error("Article not found")
            val nuevoStock = if (esEntrada) actual.stock!! + unidades else unidades
            require(nuevoStock in 0..999999) { "Stock quantity is outside the allowed range" }
            val movimientosAplicadosNoIncorporados = movimientosDao.allForOwner(owner)
                .asSequence()
                .filter { it.idArticulo == idArticulo && it.aplicado && !it.incorporadoEnBase }
                .sumOf { it.cantidad }
            val actualizado = actual.copy(
                stock = nuevoStock,
                stockBase = nuevoStock + movimientosAplicadosNoIncorporados,
                version = actual.version + 1,
                lastModified = System.currentTimeMillis(),
                sincronizadoFirebase = false
            )
            articuloDao.updateArticulo(actualizado)
        }

        // El trabajador procesa/sube obligaciones de stock persistidas; sincronizar no bloquea la venta ni la pantalla.
        es.nuskysoftware.marketsales.work.StockMovementScheduler.request(appContext)
    }

    /**
     * Elimina un artículo - PATRÓN HÍBRIDO
     */
    suspend fun eliminarArticulo(articulo: ArticuloEntity): Boolean = withContext(Dispatchers.IO) {
        try {
            DemoAccess.requireOwner(articulo.userId)
            // 1. ELIMINAR DE ROOM PRIMERO
            articuloDao.updateArticulo(articulo.copy(activo = false, version = articulo.version + 1, lastModified = System.currentTimeMillis(), sincronizadoFirebase = false))
            Log.d(TAG, "✅ Artículo eliminado de Room: ${articulo.nombre}")

            // 2. INTENTAR ELIMINAR DE FIREBASE
            eliminarArticuloDeFirebase(articulo.idArticulo)

            true
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error eliminando artículo", e)
            false
        }
    }

    /**
     * Obtiene artículo por ID
     */
    suspend fun getArticuloById(id: String): ArticuloEntity? = withContext(Dispatchers.IO) {
        articuloDao.getArticuloById(id)?.takeIf { it.userId == ConfigurationManager.getCurrentUserId() }
    }

    // ========== ESTRATEGIA HÍBRIDA INTELIGENTE ==========

    /**
     * Obtiene datos híbridos: combina lo mejor de Room y Firebase
     */
    suspend fun getHybridArticulos(userId: String): List<ArticuloEntity> = withContext(Dispatchers.IO) {
        DemoAccess.requireOwner(userId)
        es.nuskysoftware.marketsales.work.BusinessSyncScheduler.request(appContext)
        articuloDao.getArticulosByUser(userId).first()
    }

    // ========== SINCRONIZACIÓN CON FIREBASE ==========

    /**
     * Sincroniza un artículo específico con Firebase
     */
    private suspend fun sincronizarArticuloConFirebase(snapshot: ArticuloEntity) = uploadMutex.withLock {
        es.nuskysoftware.marketsales.work.BusinessSyncScheduler.request(appContext)
    }

    /**
     * Elimina artículo de Firebase
     */
    private suspend fun eliminarArticuloDeFirebase(articuloId: String) {
        es.nuskysoftware.marketsales.work.BusinessSyncScheduler.request(appContext)
    }

    /**
     * Sincroniza artículos no sincronizados cuando hay conexión
     */
    private suspend fun sincronizarArticulosNoSincronizados(userId: String) {
        try {
            val pendientes = articuloDao.getArticulosNoSincronizadosByUser(userId)
            Log.d(TAG, "🔄 Sincronizando ${pendientes.size} artículos pendientes")

            pendientes.forEach { articulo ->
                sincronizarArticuloConFirebase(articulo)
                delay(100) // Evitar saturar Firebase
            }
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error sincronizando pendientes", e)
        }
    }

    /**
     * Descarga artículos desde Firebase
     */
    private suspend fun descargarArticulosDesdeFirebase(userId: String): List<ArticuloEntity> {
        if (!DemoAccess.canSync(userId)) return emptyList()
        return try {
            val snapshot = firestore.collection("articulos")
                .whereEqualTo("userId", userId)
                .whereEqualTo("activo", true)
                .get()
                .await()

            val articulos = snapshot.documents.mapNotNull { doc ->
                try {
                    val data = doc.data ?: return@mapNotNull null
                    ArticuloEntity(
                        idArticulo = data["idArticulo"] as? String ?: "",
                        userId = data["userId"] as? String ?: "",
                        nombre = data["nombre"] as? String ?: "",
                        idCategoria = data["idCategoria"] as? String ?: "",
                        precioVenta = (data["precioVenta"] as? Number)?.toDouble() ?: 0.0,
                        precioCoste = (data["precioCoste"] as? Number)?.toDouble(),
                        stock = (data["stock"] as? Long)?.toInt(),
                        controlarStock = data["controlarStock"] as? Boolean ?: false,
                        controlarCoste = data["controlarCoste"] as? Boolean ?: false,
                        favorito = data["favorito"] as? Boolean ?: false,
                        fotoUri = data["fotoUri"] as? String,
                        activo = data["activo"] as? Boolean ?: true,
                        version = data["version"] as? Long ?: 1L,
                        lastModified = data["lastModified"] as? Long ?: System.currentTimeMillis(),
                        sincronizadoFirebase = true
                    )
                } catch (e: Exception) {
                    Log.w(TAG, "⚠️ Error parseando artículo de Firebase", e)
                    null
                }
            }

            Log.d(TAG, "☁️ Descargados ${articulos.size} artículos de Firebase")
            articulos

        } catch (e: Exception) {
            Log.e(TAG, "❌ Error descargando de Firebase", e)
            emptyList()
        }
    }

    // ========== UTILIDADES ==========

    /**
     * Verifica si existe un artículo con el mismo nombre
     */
    suspend fun existeArticuloConNombre(nombre: String, excludeId: String = ""): Boolean {
        val userId = ConfigurationManager.getCurrentUserId() ?: return false
        return articuloDao.existeArticuloConNombre(userId, nombre, excludeId)
    }

    /**
     * Busca artículos por nombre
     */
    fun searchArticulos(query: String): Flow<List<ArticuloEntity>> {
        val userId = ConfigurationManager.getCurrentUserId()
        return if (userId != null && query.isNotBlank()) {
            articuloDao.searchArticulosByNombre(userId, query)
        } else {
            flowOf(emptyList())
        }
    }

    /**
     * Fuerza sincronización completa
     */
    suspend fun forzarSincronizacion(): Boolean = withContext(Dispatchers.IO) {
        try {
            val userId = ConfigurationManager.getCurrentUserId() ?: return@withContext false

            sincronizarArticulosNoSincronizados(userId)
            getHybridArticulos(userId) // Esto descargará datos frescos de Firebase

            true
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error en sincronización forzada", e)
            false
        }
    }
}
