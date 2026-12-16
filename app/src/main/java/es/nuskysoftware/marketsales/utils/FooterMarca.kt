// app/src/main/java/es/nuskysoftware/marketsales/utils/FooterMarca.kt
package es.nuskysoftware.marketsales.utils

// Responsabilidad: Presenta el pie de marca utilizado en la interfaz.

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun FooterMarca() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .windowInsetsPadding(WindowInsets.navigationBars) // ✅ Respeta barras de navegación
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "© Nusky Software",
            fontSize = 12.sp,
            fontWeight = FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            textAlign = TextAlign.Center
        )
    }
}
@Composable
fun FlechaVolver(enabled: Boolean = true, onClick: () -> Unit) {
    val language by ConfigurationManager.idioma.collectAsState()
    androidx.compose.material3.IconButton(enabled = enabled, onClick = onClick) {
        androidx.compose.material3.Icon(
            androidx.compose.ui.res.painterResource(es.nuskysoftware.marketsales.R.drawable.ic_arrow_left),
            contentDescription = StringResourceManager.getString("volver", language)
        )
    }
}
