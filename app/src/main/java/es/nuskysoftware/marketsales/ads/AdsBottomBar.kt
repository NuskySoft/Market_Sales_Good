package es.nuskysoftware.marketsales.ads

// Responsabilidad: Controla la visibilidad de la banda publicitaria según consentimiento y estado del plan.

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import es.nuskysoftware.marketsales.R
import es.nuskysoftware.marketsales.utils.ConfigurationManager

/**
 * Slot reutilizable para mostrar el banner de anuncios en el bottomBar.
 * Solo se muestra si:
 *  - hay consentimiento válido (UMP),
 *  - el usuario NO es premium.
 * Lee el ID del bloque desde recursos (debug=prueba, release=real).
 */
@Composable
fun AdsBottomBar() {
    val canRequestAds by AdsConsentManager.canRequestAds.collectAsState()
    val esPremium by ConfigurationManager.esPremium.collectAsState()
    val premiumReady by ConfigurationManager.esPremiumReady.collectAsState()

    androidx.compose.runtime.LaunchedEffect(canRequestAds, premiumReady, esPremium) {
        android.util.Log.i("MarketSalesAds", "banner gate: consent=$canRequestAds planReady=$premiumReady premium=$esPremium")
    }
    val adPolicy by FreeAdSettings.policy.collectAsState()
    if (adPolicy.banners && canRequestAds && premiumReady && !esPremium) {
        BannerAdBottom(
            adUnitId = stringResource(id = R.string.admob_banner_id)
        )
    }
}
