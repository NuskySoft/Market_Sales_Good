package es.nuskysoftware.marketsales.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import es.nuskysoftware.marketsales.data.local.database.AppDatabase
import es.nuskysoftware.marketsales.data.local.entity.LineaVentaEntity
import es.nuskysoftware.marketsales.data.local.entity.MercadilloEntity
import es.nuskysoftware.marketsales.data.local.entity.ReciboEntity
import es.nuskysoftware.marketsales.data.repository.MercadilloRepository
import es.nuskysoftware.marketsales.ui.viewmodel.ArqueoViewModel
import es.nuskysoftware.marketsales.utils.ConfigurationManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MercadilloHistorialTest {
    @Test
    fun consultarCerradoNoRecalculaNiModificaHistorial() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        val oldOwner = ConfigurationManager.getCurrentUserId()
        val oldPremium = ConfigurationManager.getIsPremium()
        val owner = "history-regression-test"
        ConfigurationManager.setUsuarioLogueado(owner)
        try {
            MercadilloRepository(context, db, observeNetwork = false).use { repo ->
                val dao = db.mercadilloDao()
                // El total almacenado se deja deliberadamente distinto de las líneas:
                // abrir la ficha histórica no debe reparar ni sincronizar ese registro.
                val closed = MercadilloEntity(
                    idMercadillo = "historic-closed", userId = owner,
                    fecha = "01-11-2026", lugar = "Prueba", estado = 6,
                    saldoInicial = 100.0, saldoFinal = 110.0, arqueoCaja = 110.0,
                    totalVentas = 25.0, totalGastos = 5.0,
                    version = 7L, lastModified = 123456L, sincronizadoFirebase = true
                )
                val cancelled = closed.copy(idMercadillo = "historic-cancelled", estado = 7)
                val foreign = closed.copy(idMercadillo = "foreign", userId = "other-owner")
                val receipt = ReciboEntity(
                    idRecibo = "historic-receipt", idMercadillo = closed.idMercadillo,
                    idUsuario = owner, fechaHora = 1L, metodoPago = "EFECTIVO", totalTicket = 15.0
                )
                val line = LineaVentaEntity(
                    idLinea = "1", idRecibo = receipt.idRecibo, idMercadillo = closed.idMercadillo,
                    idUsuario = owner, numeroLinea = 1, tipoLinea = "MANUAL",
                    descripcion = "Prueba", cantidad = 1, precioUnitario = 15.0, subtotal = 15.0
                )
                listOf(closed, cancelled, foreign).forEach { dao.insertMercadillo(it) }
                db.recibosDao().insertarRecibo(receipt)
                db.lineasVentaDao().insertarLinea(line)

                for (premium in listOf(false, true)) {
                    ConfigurationManager.setPremiumForDevelopment(premium)
                    assertFalse(repo.corregirTotalVentasSiIncongruente(closed.idMercadillo))
                    assertFalse(repo.corregirTotalVentasSiIncongruente(cancelled.idMercadillo))
                    assertNull(repo.getMercadilloById(foreign.idMercadillo))
                    assertEquals(setOf(closed, cancelled), repo.getMercadillosPorMes(2026, 11).first().toSet())

                    // Misma carga que realiza PantallaArqueo al pulsar una fecha cerrada.
                    val vm = withContext(Dispatchers.Main) {
                        ArqueoViewModel(repo, context).also { it.cargar(closed.idMercadillo) }
                    }
                    val result = withTimeout(10_000) { vm.ui.first { !it.loading } }
                    assertNull(result.error)
                    val data = requireNotNull(result.mercadillo)
                    assertEquals(closed.idMercadillo, data.id)
                    assertEquals(6, data.estado)
                    assertEquals(25.0, data.totalVentas, 0.001)
                    assertEquals(15.0, data.ventasEfectivo, 0.001)
                    assertEquals(5.0, data.totalGastos, 0.001)
                    assertEquals(110.0, requireNotNull(data.arqueoCaja), 0.001)
                    assertEquals(closed, dao.getMercadilloById(closed.idMercadillo, owner))
                    assertEquals(cancelled, dao.getMercadilloById(cancelled.idMercadillo, owner))
                    assertEquals(receipt, db.recibosDao().obtenerReciboPorId(receipt.idRecibo))
                    assertEquals(listOf(line), db.lineasVentaDao().obtenerLineasPorMercadillo(closed.idMercadillo).first())
                }
            }
        } finally {
            ConfigurationManager.setUsuarioLogueado(oldOwner)
            ConfigurationManager.setPremiumForDevelopment(oldPremium)
            db.close()
        }
    }
}
