package es.nuskysoftware.marketsales.ui.pantallas

// Responsabilidad: Presenta la identidad de marca durante la carga inicial de Market Sales.

import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import es.nuskysoftware.marketsales.R
import es.nuskysoftware.marketsales.data.repository.MercadilloRepository
import es.nuskysoftware.marketsales.utils.ConfigurationManager
import es.nuskysoftware.marketsales.utils.StringResourceManager
import kotlinx.coroutines.launch

/** Muestra el icono de la aplicación y prepara los datos iniciales en segundo plano. */
@Composable
fun PantallaSplash() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentLanguage by ConfigurationManager.idioma.collectAsState()

    // Actualiza los estados automáticos y precarga los próximos mercadillos al entrar.
    LaunchedEffect(Unit) {
        scope.launch {
            val repo = MercadilloRepository(context)
            val userId = ConfigurationManager.getCurrentUserId()
                ?: es.nuskysoftware.marketsales.utils.AppModePolicy.DEMO_USER_ID
            repo.actualizarEstadosAutomaticos(userId)
            try {
                repo.getProximosMercadillos(userId)
            } catch (_: Exception) {
                // La carga visual debe continuar aunque falle la precarga.
            }
        }
    }

    // Mantiene un movimiento leve para que el icono no se recorte al animarse.
    val infiniteTransition = rememberInfiniteTransition(label = "splash_animation")
    val scale by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = EaseInOutCubic),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale_animation"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.secondaryContainer
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Usa el mismo arte de mercado que compone el icono adaptativo de la aplicación.
            Card(
                modifier = Modifier
                    .size(168.dp)
                    .scale(scale),
                shape = RoundedCornerShape(32.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Image(
                    painter = painterResource(id = R.drawable.market_sales_art),
                    contentDescription = StringResourceManager.getString("app_name", currentLanguage),
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = StringResourceManager.getString("app_name", currentLanguage),
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = StringResourceManager.getString("gestion_mercadillos", currentLanguage),
                fontSize = 16.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(48.dp))

            CircularProgressIndicator(
                modifier = Modifier.size(32.dp),
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 3.dp
            )
        }
    }
}
