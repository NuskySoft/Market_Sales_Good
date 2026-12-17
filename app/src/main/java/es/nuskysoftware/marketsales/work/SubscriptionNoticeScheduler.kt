package es.nuskysoftware.marketsales.work

import es.nuskysoftware.marketsales.SubscriptionLinks

// Responsabilidad: programa y entrega los dos avisos Premium cuando el usuario ha cancelado la renovación.

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import es.nuskysoftware.marketsales.R
import es.nuskysoftware.marketsales.BuildConfig
import es.nuskysoftware.marketsales.utils.DemoAccess
import kotlinx.coroutines.tasks.await
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.util.Date
import java.util.Locale
import java.text.SimpleDateFormat
import java.util.concurrent.TimeUnit

/** Consulta el estado autoritativo en Firestore y programa/revoca avisos locales. */
object SubscriptionNoticeScheduler {
    private const val CHANNEL_ID = "premium_subscription_expiry"
    private const val WORK_PREFIX = "premium_expiry_notice_"
    private const val THREE_DAYS = "three_days"
    private const val LAST_DAY = "last_day"
    private const val DAY_MILLIS = 24L * 60L * 60L * 1000L

    /** Devuelve true si hay una cancelación programada que justifica pedir permiso de notificaciones. */
    suspend fun refreshAndSchedule(context: Context, uid: String): Boolean {
        if (uid.isBlank() || !DemoAccess.canSync(uid) || FirebaseAuth.getInstance().currentUser?.uid != uid) return false
        val snapshot = FirebaseFirestore.getInstance().collection("usuarios").document(uid)
            .get(Source.SERVER).await()
        if (!snapshot.exists()) {
            cancel(context, uid)
            return false
        }
        val premium = snapshot.getBoolean("esPremium") == true
        val cancelAtPeriodEnd = snapshot.getBoolean("mscSubscriptionCancelAtPeriodEnd") == true
        val expiry = snapshot.getTimestamp("mscPremiumExpiresAt")?.toDate()?.time ?: 0L
        if (!premium || !cancelAtPeriodEnd || expiry <= System.currentTimeMillis()) {
            cancel(context, uid)
            return false
        }
        schedule(context, uid, expiry, THREE_DAYS, daysBefore = 3)
        schedule(context, uid, expiry, LAST_DAY, daysBefore = 0)
        return true
    }

    /** Prueba explícita de entrega con la cuenta actual; no cambia fechas ni derechos. */
    suspend fun testNotices(context: Context, uid: String): Boolean {
        if (!BuildConfig.DEBUG || !DemoAccess.canSync(uid)) return false
        val doc = FirebaseFirestore.getInstance().collection("usuarios").document(uid).get(Source.SERVER).await()
        val expiry = doc.getTimestamp("mscPremiumExpiresAt")?.toDate()?.time ?: 0L
        if (doc.getBoolean("esPremium") != true || doc.getBoolean("mscSubscriptionCancelAtPeriodEnd") != true || expiry <= System.currentTimeMillis()) return false
        for ((type, seconds) in listOf(THREE_DAYS to 10L, LAST_DAY to 30L)) {
            val request = OneTimeWorkRequestBuilder<SubscriptionExpiryNoticeWorker>()
                .setInputData(workDataOf("uid" to uid, "expiry" to expiry, "notice_type" to type, "debug_test" to true))
                .setInitialDelay(seconds, TimeUnit.SECONDS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(workName(uid, type) + "_debug", ExistingWorkPolicy.REPLACE, request)
        }
        return true
    }

    private fun schedule(context: Context, uid: String, expiry: Long, type: String, daysBefore: Long) {
        val now = System.currentTimeMillis()
        if (context.getSharedPreferences("premium_notice_sent", Context.MODE_PRIVATE).getBoolean("$uid:$expiry:$type", false)) return
        if (type == THREE_DAYS && now >= expiry - DAY_MILLIS) {
            WorkManager.getInstance(context).cancelUniqueWork(workName(uid, type))
            return
        }
        val zone = ZoneId.systemDefault()
        val expiryDate = Instant.ofEpochMilli(expiry).atZone(zone).toLocalDate()
        var target = expiryDate.minusDays(daysBefore).atTime(LocalTime.of(10, 0)).atZone(zone).toInstant().toEpochMilli()
        if (type == LAST_DAY && target >= expiry) target = expiry - 15L * 60L * 1000L
        if (target >= expiry) {
            WorkManager.getInstance(context).cancelUniqueWork(workName(uid, type))
            return
        }
        val delay = (target - now).coerceAtLeast(0L)
        val request = OneTimeWorkRequestBuilder<SubscriptionExpiryNoticeWorker>()
            .setInputData(workDataOf("uid" to uid, "expiry" to expiry, "notice_type" to type))
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .addTag("premium_subscription_notice")
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(workName(uid, type), ExistingWorkPolicy.REPLACE, request)
    }

    private fun cancel(context: Context, uid: String) {
        WorkManager.getInstance(context).cancelUniqueWork(workName(uid, THREE_DAYS))
        WorkManager.getInstance(context).cancelUniqueWork(workName(uid, LAST_DAY))
        WorkManager.getInstance(context).cancelUniqueWork(workName(uid, THREE_DAYS) + "_debug")
        WorkManager.getInstance(context).cancelUniqueWork(workName(uid, LAST_DAY) + "_debug")
    }

    private fun workName(uid: String, type: String) = WORK_PREFIX + Integer.toHexString(uid.hashCode()) + "_" + type

    internal fun channelId() = CHANNEL_ID
    internal fun threeDaysType() = THREE_DAYS
    internal fun lastDayType() = LAST_DAY
}

/** Verifica de nuevo Firebase antes de mostrar cada aviso, evitando mensajes tras reactivar o vencer. */
class SubscriptionExpiryNoticeWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        return try {
            val uid = inputData.getString("uid") ?: return Result.failure()
            val expectedExpiry = inputData.getLong("expiry", 0L)
            val type = inputData.getString("notice_type") ?: return Result.failure()
            if (expectedExpiry <= 0L || type !in setOf(SubscriptionNoticeScheduler.threeDaysType(), SubscriptionNoticeScheduler.lastDayType())) return Result.failure()
            if (FirebaseAuth.getInstance().currentUser?.uid != uid) return Result.success()

            val snapshot = FirebaseFirestore.getInstance().collection("usuarios").document(uid)
                .get(Source.SERVER).await()
            val premium = snapshot.getBoolean("esPremium") == true
            val cancelAtPeriodEnd = snapshot.getBoolean("mscSubscriptionCancelAtPeriodEnd") == true
            val currentExpiry = snapshot.getTimestamp("mscPremiumExpiresAt")?.toDate()?.time ?: 0L
            val now = System.currentTimeMillis()
            if (!snapshot.exists() || !premium || !cancelAtPeriodEnd || currentExpiry != expectedExpiry || now >= expectedExpiry) return Result.success()
            if (!inputData.getBoolean("debug_test", false) && type == SubscriptionNoticeScheduler.threeDaysType() && now >= expectedExpiry - 24L * 60L * 60L * 1000L) return Result.success()
            if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return Result.success()
            if (!NotificationManagerCompat.from(applicationContext).areNotificationsEnabled()) return Result.success()

            val test = inputData.getBoolean("debug_test", false)
            if (test && !BuildConfig.DEBUG) return Result.failure()
            if (FirebaseAuth.getInstance().currentUser?.uid != uid) return Result.success()
            val prefs = applicationContext.getSharedPreferences("premium_notice_sent", Context.MODE_PRIVATE)
            val key = "$uid:$expectedExpiry:$type"
            if (!test && prefs.getBoolean(key, false)) return Result.success()
            if (showNotice(uid, expectedExpiry, type, test) && !test) prefs.edit().putBoolean(key, true).apply()
            Result.success()
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            Result.retry()
        }
    }

    @SuppressLint("MissingPermission")
    private fun showNotice(uid: String, expiry: Long, type: String, test: Boolean): Boolean {
        val context = applicationContext
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(
                SubscriptionNoticeScheduler.channelId(),
                "Avisos de suscripción Premium",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "Recordatorios del vencimiento de Premium cuando se ha cancelado la renovación." }
        )
        val url = if (SubscriptionLinks.webEnabled) Uri.parse(SubscriptionLinks.portal) else null
        val openPortal = if (url == null) null else PendingIntent.getActivity(
            context,
            uid.hashCode() xor type.hashCode(),
            Intent(Intent.ACTION_VIEW, url),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val date = SimpleDateFormat("d 'de' MMMM 'de' yyyy", Locale("es", "ES")).format(Date(expiry))
        val isLastDay = type == SubscriptionNoticeScheduler.lastDayType()
        val title = if (isLastDay) "Hoy termina tu Premium" else "Tu Premium termina en 3 días"
        val body = if (openPortal == null) "Tu acceso Premium termina el $date."
            else "Tu acceso Premium termina el $date. Renueva tu suscripción para seguir disfrutando de todas las funciones."
        val notification = NotificationCompat.Builder(context, SubscriptionNoticeScheduler.channelId())
            .setSmallIcon(R.drawable.ic_notification_premium)
            .setContentTitle(if (test) "PRUEBA — $title" else title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .apply {
                if (openPortal != null) {
                    setContentIntent(openPortal)
                    addAction(0, "Renovar Premium", openPortal)
                }
            }
            .build()
        try {
            NotificationManagerCompat.from(context).notify(uid.hashCode() xor type.hashCode() xor (if (test) 0x40000000 else 0), notification)
            return true
        } catch (_: SecurityException) {
            // El permiso puede revocarse entre la comprobación y el envío.
            return false
        }
    }
}
