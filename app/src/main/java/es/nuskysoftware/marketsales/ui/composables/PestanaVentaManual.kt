// app/src/main/java/es/nuskysoftware/marketsales/ui/composables/PestanaVentaManual.kt
package es.nuskysoftware.marketsales.ui.composables

// Responsabilidad: Permite introducir conceptos de venta que no pertenecen al catálogo.

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import es.nuskysoftware.marketsales.data.local.entity.MercadilloEntity
import es.nuskysoftware.marketsales.ui.components.ventas.BarraAccionesVenta
import es.nuskysoftware.marketsales.ui.viewmodel.VentasViewModel
import es.nuskysoftware.marketsales.utils.ConfigurationManager
import es.nuskysoftware.marketsales.utils.MonedaUtils
import es.nuskysoftware.marketsales.utils.StringResourceManager

@Composable
// Gestiona la introducción de conceptos manuales y transmite las acciones al estado de venta.
fun PestanaVentaManual(
    navController: NavController,
    ventasViewModel: VentasViewModel,
    mercadilloActivo: MercadilloEntity,
    onRealizarCargo: (totalFormateado: String) -> Unit
) {
    val uiState by ventasViewModel.uiState.collectAsState()
    val moneda by ConfigurationManager.moneda.collectAsState()
    val currentLanguage by ConfigurationManager.idioma.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 8.dp)
    ) {
        // Solo el formulario se desplaza. Añadir, cobrar y abrir el carrito quedan fijos.
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val compacto = maxHeight < 510.dp
            Column(
                Modifier.fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp)
            ) {
                // Importe grande
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CampoImporte(
                        importe = uiState.importeActual,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(Modifier.height(6.dp))

                // Descripción
                CampoDescripcion(
                    descripcion = uiState.descripcionActual,
                    onDescripcionChange = ventasViewModel::actualizarDescripcion,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp)
                )

                Spacer(Modifier.height(6.dp))

                // Teclado numérico
                TecladoImporte(
                    compacto = compacto,
                    onDigitClick = ventasViewModel::onDigitoPresionado,
                    onClearClick = ventasViewModel::onBorrarDigito,
                    onDoubleZeroClick = ventasViewModel::onDobleDecimalPresionado
                )
            }
        }

        Spacer(Modifier.height(4.dp))

        // Botón "Añadir venta"
        Button(
            onClick = {
                if (uiState.descripcionActual.isNotBlank() &&
                    ventasViewModel.obtenerImporteComoDouble() > 0
                ) {
                    ventasViewModel.añadirLineaManual()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp)
                .height(48.dp),
            enabled = uiState.descripcionActual.isNotBlank() &&
                    ventasViewModel.obtenerImporteComoDouble() > 0,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary
            )
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = StringResourceManager.getString("anadir", currentLanguage)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                StringResourceManager.getString("anadir_venta", currentLanguage),
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Spacer(Modifier.height(8.dp))

        // Botones inferiores (Realizar cargo + Carrito)
        val totalFmt = MonedaUtils.formatearImporte(uiState.totalTicket, moneda)
        BarraAccionesVenta(
            ventasViewModel = ventasViewModel,
            totalFormateado = totalFmt,
            enabledRealizarCargo = uiState.lineasTicket.isNotEmpty() && uiState.totalTicket > 0,
            onRealizarCargo = { if (uiState.totalTicket > 0) onRealizarCargo(totalFmt) },
            onAbrirCarrito = { navController.navigate("carrito/${mercadilloActivo.idMercadillo}") }
        )

        Spacer(Modifier.height(8.dp))
    }
}
