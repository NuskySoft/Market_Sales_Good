// app/src/main/java/es/nuskysoftware/marketsales/ads/BannerAd.kt
package es.nuskysoftware.marketsales.ads

// Responsabilidad: Crea y libera la vista publicitaria adaptativa del pie de pantalla.

import android.view.ViewGroup
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView

/**
 * Banner adaptativo anclado abajo.
 * Crea un AdView nuevo cuando cambian el ID o el ancho para fijar el tamaño SOLO una vez.
 */
@Composable
// Crea la vista adaptativa de banner y vincula su liberación al ciclo de composición.
fun BannerAdBottom(
    modifier: Modifier = Modifier,
    adUnitId: String, // usa el TEST ID de Google en desarrollo
) {
    val context = LocalContext.current
    BoxWithConstraints(modifier.fillMaxWidth().padding(top = 12.dp)) {
        val adWidthDp = maxWidth.value.toInt()
        if (adWidthDp < 320) return@BoxWithConstraints
        androidx.compose.runtime.key(context, adUnitId, adWidthDp) {

        // Re-crear el AdView si cambian el ID o el ancho (no reasignar tamaño en la misma instancia)
        val adView = remember(adUnitId, adWidthDp) {
            AdView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
                setAdUnitId(adUnitId) // solo una vez por instancia
                setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, adWidthDp)) // solo una vez
                adListener = object : com.google.android.gms.ads.AdListener() {
                    override fun onAdLoaded() {
                        android.util.Log.i("MarketSalesAds", "Banner loaded")
                    }
                    override fun onAdFailedToLoad(error: com.google.android.gms.ads.LoadAdError) {
                        android.util.Log.w("MarketSalesAds", "Banner failed: code=${error.code} domain=${error.domain} message=${error.message}")
                    }
                }
                android.util.Log.i("MarketSalesAds", "Requesting banner")
                loadAd(AdRequest.Builder().build())
            }
        }

        // Liberar correctamente
        DisposableEffect(adView) {
            onDispose { adView.destroy() }
        }

        AndroidView(
            modifier = Modifier.fillMaxWidth(),
            factory = { adView }
        )
    }
        }
    }
