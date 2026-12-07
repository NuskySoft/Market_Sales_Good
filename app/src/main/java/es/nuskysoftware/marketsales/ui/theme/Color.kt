package es.nuskysoftware.marketsales.ui.theme

// Responsabilidad: Define la paleta clara y oscura inspirada en el icono de Market Sales.

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Paleta clara: terracota, verde salvia, miel y crema del icono.
private val MarketPrimary = Color(0xFFA64F36)
private val MarketOnPrimary = Color(0xFFFFFFFF)
private val MarketPrimaryContainer = Color(0xFFF6D8CB)
private val MarketOnPrimaryContainer = Color(0xFF4A2015)

private val MarketSecondary = Color(0xFF65764F)
private val MarketOnSecondary = Color(0xFFFFFFFF)
private val MarketSecondaryContainer = Color(0xFFE1E9D8)
private val MarketOnSecondaryContainer = Color(0xFF26351D)

private val MarketTertiary = Color(0xFF8A682F)
private val MarketOnTertiary = Color(0xFFFFFFFF)
private val MarketTertiaryContainer = Color(0xFFF2E3BD)
private val MarketOnTertiaryContainer = Color(0xFF30240C)

private val MarketBackground = Color(0xFFFCF7EF)
private val MarketOnBackground = Color(0xFF211B16)
private val MarketSurface = Color(0xFFFFFBF6)
private val MarketOnSurface = Color(0xFF211B16)
private val MarketSurfaceVariant = Color(0xFFEEE2D4)
private val MarketOnSurfaceVariant = Color(0xFF4D4239)
private val MarketOutline = Color(0xFF81736A)
private val MarketOutlineVariant = Color(0xFFD8C8B7)

private val MarketError = Color(0xFFBA1A1A)
private val MarketOnError = Color(0xFFFFFFFF)
private val MarketErrorContainer = Color(0xFFFFDAD6)
private val MarketOnErrorContainer = Color(0xFF410002)

// Paleta oscura: tonos cálidos y salvia con contraste para lectura nocturna.
private val MarketPrimaryDark = Color(0xFFF2B69E)
private val MarketOnPrimaryDark = Color(0xFF4F2114)
private val MarketPrimaryContainerDark = Color(0xFF713B28)
private val MarketOnPrimaryContainerDark = Color(0xFFFFDCCB)

private val MarketSecondaryDark = Color(0xFFC5D6B8)
private val MarketOnSecondaryDark = Color(0xFF293923)
private val MarketSecondaryContainerDark = Color(0xFF40533A)
private val MarketOnSecondaryContainerDark = Color(0xFFE1EBD7)

private val MarketTertiaryDark = Color(0xFFE5C47F)
private val MarketOnTertiaryDark = Color(0xFF3B2A00)
private val MarketTertiaryContainerDark = Color(0xFF594313)
private val MarketOnTertiaryContainerDark = Color(0xFFF4E0A9)

private val MarketBackgroundDark = Color(0xFF181410)
private val MarketOnBackgroundDark = Color(0xFFEEE2D6)
private val MarketSurfaceDark = Color(0xFF181410)
private val MarketOnSurfaceDark = Color(0xFFEEE2D6)
private val MarketSurfaceVariantDark = Color(0xFF51443C)
private val MarketOnSurfaceVariantDark = Color(0xFFD8C8BA)
private val MarketOutlineDark = Color(0xFFA08E82)
private val MarketOutlineVariantDark = Color(0xFF51443C)

private val MarketErrorDark = Color(0xFFFFB4AB)
private val MarketOnErrorDark = Color(0xFF690005)
private val MarketErrorContainerDark = Color(0xFF93000A)
private val MarketOnErrorContainerDark = Color(0xFFFFDAD6)

// Esquema claro que Material 3 aplica a pantallas, controles y superficies.
val lightMarketScheme = lightColorScheme(
    primary = MarketPrimary,
    onPrimary = MarketOnPrimary,
    primaryContainer = MarketPrimaryContainer,
    onPrimaryContainer = MarketOnPrimaryContainer,
    secondary = MarketSecondary,
    onSecondary = MarketOnSecondary,
    secondaryContainer = MarketSecondaryContainer,
    onSecondaryContainer = MarketOnSecondaryContainer,
    tertiary = MarketTertiary,
    onTertiary = MarketOnTertiary,
    tertiaryContainer = MarketTertiaryContainer,
    onTertiaryContainer = MarketOnTertiaryContainer,
    error = MarketError,
    onError = MarketOnError,
    errorContainer = MarketErrorContainer,
    onErrorContainer = MarketOnErrorContainer,
    background = MarketBackground,
    onBackground = MarketOnBackground,
    surface = MarketSurface,
    onSurface = MarketOnSurface,
    surfaceVariant = MarketSurfaceVariant,
    onSurfaceVariant = MarketOnSurfaceVariant,
    outline = MarketOutline,
    outlineVariant = MarketOutlineVariant,
)

// Esquema oscuro con los mismos matices de marca y contraste legible.
val darkMarketScheme = darkColorScheme(
    primary = MarketPrimaryDark,
    onPrimary = MarketOnPrimaryDark,
    primaryContainer = MarketPrimaryContainerDark,
    onPrimaryContainer = MarketOnPrimaryContainerDark,
    secondary = MarketSecondaryDark,
    onSecondary = MarketOnSecondaryDark,
    secondaryContainer = MarketSecondaryContainerDark,
    onSecondaryContainer = MarketOnSecondaryContainerDark,
    tertiary = MarketTertiaryDark,
    onTertiary = MarketOnTertiaryDark,
    tertiaryContainer = MarketTertiaryContainerDark,
    onTertiaryContainer = MarketOnTertiaryContainerDark,
    error = MarketErrorDark,
    onError = MarketOnErrorDark,
    errorContainer = MarketErrorContainerDark,
    onErrorContainer = MarketOnErrorContainerDark,
    background = MarketBackgroundDark,
    onBackground = MarketOnBackgroundDark,
    surface = MarketSurfaceDark,
    onSurface = MarketOnSurfaceDark,
    surfaceVariant = MarketSurfaceVariantDark,
    onSurfaceVariant = MarketOnSurfaceVariantDark,
    outline = MarketOutlineDark,
    outlineVariant = MarketOutlineVariantDark,
)
