// app/src/main/java/es/nuskysoftware/marketsales/ui/composables/TecladoNumerico.kt
package es.nuskysoftware.marketsales.ui.composables

// Responsabilidad: Teclado numérico reutilizable para introducir importes y cantidades sin depender del teclado del sistema.

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import es.nuskysoftware.marketsales.utils.ConfigurationManager
import es.nuskysoftware.marketsales.utils.StringResourceManager

/**
 * Teclado numérico con estilo:
 * - Texto negro (onSurface), fondo blanco (surface)
 * - Borde circular 2dp verde (primary)
 * - Botón borrar con borde rojo (error)
 */
@Composable
// Teclado numérico reutilizable para introducir importes y cantidades sin depender del teclado del sistema.
fun TecladoNumerico(
    onDigitClick: (String) -> Unit,
    onClearClick: () -> Unit,
    onDoubleZeroClick: () -> Unit
) {
    TecladoImporte(onDigitClick, onClearClick, onDoubleZeroClick, compacto = false)
}

@Composable
internal fun TecladoImporte(
    onDigitClick: (String) -> Unit,
    onClearClick: () -> Unit,
    onDoubleZeroClick: () -> Unit,
    compacto: Boolean
) {
    val size = if (compacto) 48.dp else 64.dp
    val espacio = if (compacto) 4.dp else 12.dp
    val textSize = 22.sp
    val currentLanguage by ConfigurationManager.idioma.collectAsState()

    @Composable
    fun Numero(texto: String, isBorrar: Boolean = false, onClick: () -> Unit) {
        val borderColor = if (isBorrar) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
        Button(
            onClick = onClick,
            modifier = Modifier
                .size(size)
                .clip(CircleShape),
            shape = CircleShape,
            border = BorderStroke(2.dp, SolidColor(borderColor)),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface
            ),
            contentPadding = PaddingValues(0.dp)
        ) {
            if (isBorrar) {
                Icon(
                    imageVector = Icons.Default.Backspace,
                    contentDescription = StringResourceManager.getString("borrar", currentLanguage)
                )
            } else {
                Text(text = texto, fontSize = textSize, fontWeight = FontWeight.Medium)
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Numero("1") { onDigitClick("1") }
            Spacer(Modifier.width(12.dp))
            Numero("2") { onDigitClick("2") }
            Spacer(Modifier.width(12.dp))
            Numero("3") { onDigitClick("3") }
        }
        Spacer(Modifier.height(espacio))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Numero("4") { onDigitClick("4") }
            Spacer(Modifier.width(12.dp))
            Numero("5") { onDigitClick("5") }
            Spacer(Modifier.width(12.dp))
            Numero("6") { onDigitClick("6") }
        }
        Spacer(Modifier.height(espacio))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Numero("7") { onDigitClick("7") }
            Spacer(Modifier.width(12.dp))
            Numero("8") { onDigitClick("8") }
            Spacer(Modifier.width(12.dp))
            Numero("9") { onDigitClick("9") }
        }
        Spacer(Modifier.height(espacio))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Numero("00") { onDoubleZeroClick() }
            Spacer(Modifier.width(12.dp))
            Numero("0") { onDigitClick("0") }
            Spacer(Modifier.width(12.dp))
            Numero("⌫", isBorrar = true) { onClearClick() }
        }
    }
}

/**
 * Variante para PantallaCambio (mismo estilo).
 */
@Composable
fun TecladoNumericoPago(
    onDigitClick: (String) -> Unit,
    onClearClick: () -> Unit,
    compacto: Boolean = false
) {
    TecladoImporte(
        compacto = compacto,
        onDigitClick = onDigitClick,
        onClearClick = onClearClick,
        onDoubleZeroClick = { onDigitClick("0"); onDigitClick("0") }
    )
}
