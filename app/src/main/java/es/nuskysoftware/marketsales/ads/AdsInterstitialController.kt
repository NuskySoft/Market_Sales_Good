package es.nuskysoftware.marketsales.ads

// Responsabilidad: Gestiona precarga, presentación y frecuencia de anuncios intersticiales, con identificadores de prueba en debug.

import android.app.Activity
import android.content.Context
import android.util.Log
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.LoadAdError
import es.nuskysoftware.marketsales.BuildConfig
import es.nuskysoftware.marketsales.R
import es.nuskysoftware.marketsales.utils.ConfigurationManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Interstitial unificado:
 * - Usa test unit en DEBUG y el id real en release.
 * - Respeta consentimiento (UMP) y estado Premium.
 * - Control de frecuencia (intervalo mínimo + objetivo diario configurable).
 * - Precarga automática tras mostrar/fallar.
 *
 * Uso típico:
 *   AdsInterstitialController.preload(context)
 *   AdsInterstitialController.maybeShow(activity) { continuar() }
 */
object AdsInterstitialController {

    private const val TAG = "AdsInterstitial"

    private var showing = false
    private var loadedAt = 0L

    // ======= PREFERENCIAS (conteo/fecha) =======
    private const val PREFS = "ads_prefs"
    private const val KEY_LAST_MS = "inter_last_ms"
    private const val KEY_DAY = "inter_day"
    private const val KEY_COUNT_DAY = "inter_count_day"

    @Volatile private var interstitial: InterstitialAd? = null
    private val isLoading = AtomicBoolean(false)
    @Volatile private var onAfterClose: (() -> Unit)? = null

    // Selecciona el identificador de anuncio según la variante de compilación.
    private fun adUnitId(context: Context): String =
        if (BuildConfig.DEBUG) {
            // Test ID oficial de Google para Interstitials
            "ca-app-pub-3940256099942544/1033173712"
        } else {
            context.getString(R.string.admob_interstitial_id)
        }

    /** Llama tras MobileAds.initialize() y cada vez que quieras tener uno preparado. */
    // Solicita un anuncio intersticial si las condiciones permiten hacerlo y no hay otro preparado.
    fun preload(context: Context, requested: Boolean = false) {
        if (showing || isLoading.get()) return
        if (!FreeAdSettings.policy.value.shouldLoad(todayCount(context), requested)) return
        if (interstitial != null && android.os.SystemClock.elapsedRealtime() - loadedAt >= 3_300_000L) interstitial = null
        if (interstitial != null) return
        if (!canServeAds()) return

        val appCtx = context.applicationContext
        val unitId = adUnitId(appCtx)

        isLoading.set(true)
        InterstitialAd.load(
            appCtx,
            unitId,
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    isLoading.set(false)
                    if (!canServeAds()) return
                    loadedAt = android.os.SystemClock.elapsedRealtime()
                    interstitial = ad
                    attachCallbacks(appCtx, ad)
                    Log.d(TAG, "Interstitial cargado.")
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    interstitial = null
                    isLoading.set(false)
                    Log.w("MarketSalesAds", "Interstitial failed: code=${error.code} message=${error.message}")
                }
            }
        )
    }

    /**
     * Muestra el interstitial si:
     *  - hay consentimiento UMP,
     *  - NO es premium,
     *  - respeta intervalo mínimo y política diaria,
     *  - y está precargado.
     * Si no cumple, ejecuta inmediatamente [onFinished].
     */
    // Intenta mostrar el intersticial respetando modalidad, consentimiento y frecuencia.
    fun maybeShow(activity: Activity, onFinished: () -> Unit = {}) {
        if (showing || activity.isFinishing || activity.isDestroyed || !canServeAds() || !isWithinPolicy(activity)) {
            onFinished()
            return
        }

        if (android.os.SystemClock.elapsedRealtime() - loadedAt >= 3_300_000L) interstitial = null
        val ad = interstitial
        if (ad == null) {
            preload(activity, requested = true)
            onFinished()
            return
        }

        interstitial = null
        showing = true
        onAfterClose = onFinished
        try {
            ad.show(activity)
        } catch (_: RuntimeException) {
            finish(activity.applicationContext)
        }
    }

    // 💡 NUEVO: permitir “tirar” el interstitial precargado (cuando el usuario pasa a premium)
    // Descarta la referencia al anuncio preparado.
    fun dropPreloaded() {
        interstitial = null
    }

    // ======= Internos =======

    private fun finish(context: Context) {
        if (!showing) return
        showing = false
        val cb = onAfterClose
        onAfterClose = null
        preload(context)
        cb?.invoke()
    }

    private fun attachCallbacks(context: Context, ad: InterstitialAd) {
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            private var counted = false

            override fun onAdImpression() {
                if (!counted) {
                    counted = true
                    markShown(context)
                }
            }

            override fun onAdShowedFullScreenContent() {
                Log.d(TAG, "Interstitial mostrado.")
                interstitial = null // invalidar referencia para forzar nueva precarga
            }

            override fun onAdDismissedFullScreenContent() {
                Log.d(TAG, "Interstitial cerrado.")
                finish(context)
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                Log.w(TAG, "Error al mostrar interstitial: ${adError.message}")
                finish(context)
            }
        }
    }

    /** Verifica consentimiento + premium de forma síncrona. */
    // Comprueba las condiciones de consentimiento y plan antes de servir publicidad.
    private fun canServeAds(): Boolean {
        val consentOk = try {
            AdsConsentManager.canRequestAds.value
        } catch (_: Throwable) { false }

        val isPremium = ConfigurationManager.esPremium.value

        // No servir anuncios mientras se resuelve el plan, ni a Premium.
        return FreeAdSettings.policy.value.interstitials && consentOk && ConfigurationManager.esPremiumReady.value && !isPremium
    }

    private fun todayCount(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return if (todayKey() == prefs.getString(KEY_DAY, null)) prefs.getInt(KEY_COUNT_DAY, 0) else 0
    }

    private fun isWithinPolicy(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return FreeAdSettings.policy.value.canShow(
            todayCount(context), prefs.getLong(KEY_LAST_MS, 0L), System.currentTimeMillis()
        )
    }

    /** Guarda el último momento y el conteo del día. */
    private fun markShown(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val todayKey = todayKey()
        val savedDay = prefs.getString(KEY_DAY, null)
        val currentCount = if (todayKey == savedDay) prefs.getInt(KEY_COUNT_DAY, 0) else 0

        prefs.edit()
            .putLong(KEY_LAST_MS, System.currentTimeMillis())
            .putString(KEY_DAY, todayKey)
            .putInt(KEY_COUNT_DAY, currentCount + 1)
            .apply()
    }

    private fun todayKey(): String =
        SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
}

