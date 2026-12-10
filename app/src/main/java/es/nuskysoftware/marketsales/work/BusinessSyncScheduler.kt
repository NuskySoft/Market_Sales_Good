package es.nuskysoftware.marketsales.work

// Responsabilidad: Programa la sincronización de negocio con WorkManager, separada del guardado local.

import android.content.Context
import androidx.work.*
import java.util.concurrent.TimeUnit
import es.nuskysoftware.marketsales.data.repository.SyncEngine
import es.nuskysoftware.marketsales.utils.ConfigurationManager
import es.nuskysoftware.marketsales.utils.DemoAccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

object BusinessSyncScheduler {
    // Impulso inmediato independiente de la cadena persistente de WorkManager.
    // Un trabajo anterior en backoff no debe retrasar una nueva modificación local.
    private val foregroundScope = kotlinx.coroutines.CoroutineScope(
        kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO
    )
    private val signals = kotlinx.coroutines.channels.Channel<Unit>(kotlinx.coroutines.channels.Channel.CONFLATED)
    private var immediateStarted = false
    @Synchronized private fun immediate(context: Context) {
        if (!immediateStarted) {
            immediateStarted = true
            val app = context.applicationContext
            foregroundScope.launch {
                for (signal in signals) {
                    val uid = ConfigurationManager.getCurrentUserId()
                    if (uid == null || !DemoAccess.canSync(uid)) continue
                    if (!es.nuskysoftware.marketsales.utils.ConnectivityObserver(app).isConnected.value) continue
                    try {
                        SyncEngine(app).sync(uid)
                    } catch (e: CancellationException) { throw e }
                    catch (e: Exception) {
                        val code = (e as? com.google.firebase.firestore.FirebaseFirestoreException)?.code?.name ?: e.javaClass.simpleName
                        android.util.Log.w("MarketSalesSync", "Immediate sync failed: "+code)
                        // Room conserva pendientes y WorkManager mantiene el reintento persistente.
                    }
                }
            }
        }
        signals.trySend(Unit)
    }
    private fun constraints() = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
    private var observing = false
    @Synchronized private fun observeReconnect(context: Context) {
        if (observing) return
        val app = context.applicationContext
        val connection = es.nuskysoftware.marketsales.utils.ConnectivityObserver(app)
        observing = true
        foregroundScope.launch {
            combine(connection.isConnected, ConfigurationManager.usuarioLogueado) { online, uid ->
                if (online && DemoAccess.canSync(uid)) uid else null
            }.distinctUntilChanged().collect { uid ->
                if (uid != null) request(app)
            }
        }
    }
    fun start(context: Context) {
        observeReconnect(context)
        WorkManager.getInstance(context).enqueueUniquePeriodicWork("business_sync_periodic", ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<BusinessSyncWorker>(15, TimeUnit.MINUTES).addTag("business_periodic_refresh").setConstraints(constraints()).build())
        request(context)
    }
    fun request(context: Context) {
        immediate(context)
        runCatching { WorkManager.getInstance(context).enqueueUniqueWork("business_sync", ExistingWorkPolicy.APPEND_OR_REPLACE,
            OneTimeWorkRequestBuilder<BusinessSyncWorker>().setConstraints(constraints()).setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS).build()) }.onFailure {
            android.util.Log.w("MarketSalesSync", "Could not schedule persistent sync: "+it.javaClass.simpleName)
        }
    }
}
class BusinessSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    // Ejecuta el trabajo programado; el resultado determina si WorkManager debe reintentar.
    override suspend fun doWork(): Result = try {
        val uid = ConfigurationManager.getCurrentUserId()
        if (uid != null && DemoAccess.canSync(uid)) SyncEngine(applicationContext).sync(uid, forceRefresh = tags.contains("business_periodic_refresh"))
        Result.success()
    } catch (cancelled: CancellationException) { throw cancelled } catch (e: Exception) {
        // Diagnóstico sin datos de negocio, identificadores de usuario ni cuerpos de respuesta.
        val code = (e as? com.google.firebase.firestore.FirebaseFirestoreException)?.code?.name ?: e.javaClass.simpleName
        android.util.Log.w("MarketSalesSync", "Sync failed: "+code)
        Result.retry()
    }
}
