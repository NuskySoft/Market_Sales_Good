// app/src/main/java/es/nuskysoftware/marketsales/ui/composables/gastos/PestanaGastosManual.kt
package es.nuskysoftware.marketsales.ui.composables.gastos

// Responsabilidad: Permite introducir gastos manuales, incluyendo descripción e importe.

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import es.nuskysoftware.marketsales.data.local.entity.MercadilloEntity
import es.nuskysoftware.marketsales.ui.components.gastos.BarraAccionesGasto
import es.nuskysoftware.marketsales.ui.composables.CampoDescripcion
import es.nuskysoftware.marketsales.ui.composables.CampoImporte
import es.nuskysoftware.marketsales.ui.viewmodel.GastosViewModel
import es.nuskysoftware.marketsales.utils.ConfigurationManager
import es.nuskysoftware.marketsales.utils.MonedaUtils
import es.nuskysoftware.marketsales.utils.StringResourceManager

@Composable
// Permite introducir gastos manuales, incluyendo descripción e importe.
fun PestanaGastosManual(
    gastosViewModel: GastosViewModel,
    mercadilloActivo: MercadilloEntity,
    onAbrirCarrito: () -> Unit,
    onCargarGasto: (totalFormateado: String) -> Unit
) {
    val ui by gastosViewModel.uiState.collectAsState()
    val moneda by ConfigurationManager.moneda.collectAsState()
    val currentLanguage by ConfigurationManager.idioma.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(8.dp)
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val compacto = maxHeight < 510.dp
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            ) {
                // Importe (solo lectura + grande)
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    CampoImporte(importe = ui.importeActual, modifier = Modifier.fillMaxWidth())
                }

                Spacer(Modifier.height(4.dp))

                // Descripción
                CampoDescripcion(
                    descripcion = ui.descripcionActual,
                    onDescripcionChange = gastosViewModel::actualizarDescripcion,
                    modifier = Modifier.fillMaxWidth(),
                    placeholderText = if (currentLanguage == "en") "Coffee / Water / Other" else "Café / Agua / Otros"
                )

                Spacer(Modifier.height(4.dp))

                // Teclado numérico
                es.nuskysoftware.marketsales.ui.composables.TecladoImporte(
                    compacto = compacto,
                    onDigitClick = gastosViewModel::onDigitoPresionado,
                    onClearClick = gastosViewModel::onBorrarDigito,
                    onDoubleZeroClick = gastosViewModel::onDobleDecimalPresionado
                )
            }
        }

        Spacer(Modifier.height(4.dp))

        // Botón Añadir gasto
        Button(
            onClick = { gastosViewModel.añadirGastoManual() },
            enabled = ui.descripcionActual.isNotBlank() && gastosViewModel.obtenerImporteComoDouble() > 0.0,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(
                StringResourceManager.getString("anadir_gasto", currentLanguage),
                fontSize = 16.sp
            )
        }

        Spacer(Modifier.height(4.dp))

        // Acciones inferiores (sin tarjeta de “Total gastos”)
        val totalFmt = MonedaUtils.formatearImporte(ui.totalCarrito, moneda)
        BarraAccionesGasto(
            enabledCargar = ui.lineasCarrito.isNotEmpty() && ui.totalCarrito > 0.0,
            numLineas = ui.lineasCarrito.size,
            onCargarGasto = { if (ui.totalCarrito > 0.0) onCargarGasto(totalFmt) },
            onAbrirCarrito = onAbrirCarrito,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
