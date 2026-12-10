package es.nuskysoftware.marketsales.ui.theme

// Responsabilidad: Aplica la paleta de marca y la tipografía a toda la interfaz Compose.

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue

/** Aplica el tema elegido y comparte la configuración con los componentes descendientes. */
@Composable
fun MarketSalesTheme(
    configurationManager: es.nuskysoftware.marketsales.utils.ConfigurationManager,
    content: @Composable () -> Unit
) {
    // Recoge los ajustes de aspecto que el usuario puede cambiar en la aplicación.
    val isDarkTheme by configurationManager.temaOscuro.collectAsState()
    val currentFont by configurationManager.fuente.collectAsState()
    val colorScheme = if (isDarkTheme) darkMarketScheme else lightMarketScheme
    val typography = getTypographyForFont(currentFont)

    // Expone el ConfigurationManager a los componentes que dependen de sus preferencias.
    CompositionLocalProvider(
        LocalConfigurationManager provides configurationManager
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = Shapes,
            content = content
        )
    }
}

/** Selecciona la familia tipográfica solicitada en Ajustes. */
@Composable
private fun getTypographyForFont(fontName: String) = when (fontName) {
    "Montserrat" -> MontserratTypography
    "Poppins" -> PoppinsTypography
    "Roboto" -> RobotoTypography
    else -> MontserratTypography
}
