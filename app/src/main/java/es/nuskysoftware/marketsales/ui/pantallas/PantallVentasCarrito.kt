// app/src/main/java/es/nuskysoftware/marketsales/ui/pantallas/PantallaVentasCarrito.kt
package es.nuskysoftware.marketsales.ui.pantallas

// Responsabilidad: Presenta el contenido de la venta en preparación y permite revisar las líneas antes de confirmar.

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import es.nuskysoftware.marketsales.ads.AdsBottomBar
import es.nuskysoftware.marketsales.ui.viewmodel.VentasViewModel
import es.nuskysoftware.marketsales.ui.viewmodel.VentasViewModelFactory
import es.nuskysoftware.marketsales.utils.ConfigurationManager
import es.nuskysoftware.marketsales.utils.MonedaUtils
import es.nuskysoftware.marketsales.utils.safePopBackStack
import es.nuskysoftware.marketsales.utils.StringResourceManager

/**
 * Carrito de la compra (edición del ticket en curso)
 * - Encabezado: idRecibo provisional (RC hhmmss - IDIOMA)
 * - Lista de líneas en tarjetas horizontales
 * - Editar unidades y precio unitario
 * - Eliminar línea
 * - Total al pie y botones Cancelar/Aceptar
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
// Permite revisar las líneas que componen la venta y acceder a las acciones previas a su confirmación.
fun PantallaVentasCarrito(
    navController: NavController,
    // Para compartir el mismo VM de PantallaVentas, pásame su backStackEntry si lo usas así
    ventasViewModel: VentasViewModel? = null
) {
    val context = androidx.compose.ui.platform.LocalContext.current

    // Si no inyectan VM (porque llamas directo), crea uno normal; si compartes, pásalo desde el host
    val vm = ventasViewModel ?: viewModel<VentasViewModel>(factory = VentasViewModelFactory(context))

    val uiState by vm.uiState.collectAsState()
    val premium by ConfigurationManager.esPremium.collectAsState()
    var cancelTicket by remember { mutableStateOf(false) }
    val moneda by ConfigurationManager.moneda.collectAsState()
    val idioma by ConfigurationManager.idioma.collectAsState()
    val currentLanguage = idioma
    // Mostrar el aviso del ViewModel aquí también al incrementar una línea de catálogo.
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(uiState.error) {
        uiState.error?.let { snackbar.showSnackbar(it); vm.limpiarError() }
    }

    // Id provisional para mostrar (no se usa para persistir)
    val idReciboHeader by remember {
        mutableStateOf("RC" + java.text.SimpleDateFormat("HHmmss").format(java.util.Date()) + "-" + idioma.uppercase())
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(text = idReciboHeader) },
                navigationIcon = {
                    IconButton(onClick = { navController.safePopBackStack() }) {
                        Icon(
                            painter = androidx.compose.ui.res.painterResource(id = es.nuskysoftware.marketsales.R.drawable.ic_arrow_left),
                            contentDescription = StringResourceManager.getString("volver", currentLanguage)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Lista de líneas
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(uiState.lineasTicket, key = { it.id }) { linea ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp)
                        ) {
                            if (premium && linea.tipoLinea.name == "PRODUCTO") {
                                var price by remember(linea.id, linea.precioUnitario) { mutableStateOf(linea.precioUnitario.toString()) }
                                OutlinedTextField(value = price, onValueChange = { price = it }, label = { Text(StringResourceManager.getString("cart_unit_price", currentLanguage)) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                                TextButton(onClick = { price.replace(',', '.').toDoubleOrNull()?.let { vm.editarPrecioUnitarioLinea(linea.id, it) } }) { Text(StringResourceManager.getString("guardar", currentLanguage)) }
                            }
                            // Descripción
                            Text(text = linea.descripcion, style = MaterialTheme.typography.titleMedium)

                            Spacer(Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Unidades (–  [qty]  +)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(
                                        onClick = {
                                            val nueva = (linea.cantidad - 1).coerceAtLeast(0)
                                            vm.editarCantidadLinea(linea.id, nueva)
                                        }
                                    ) { Text("–") }

                                    Text(text = linea.cantidad.toString(), modifier = Modifier.widthIn(min = 24.dp))

                                    TextButton(onClick = { vm.editarCantidadLinea(linea.id, linea.cantidad + 1) }) {
                                        Text("+")
                                    }
                                }

                                // Total (calculado)
                                Text(
                                    text = MonedaUtils.formatearImporte(linea.subtotal, moneda),
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.weight(1f)
                                )

                                // Eliminar (texto no visible en pantalla; se mantiene literal)
                                IconButton(onClick = { vm.eliminarLinea(linea.id) }) {
                                    Icon(imageVector = Icons.Default.Delete, contentDescription = StringResourceManager.getString("eliminar", currentLanguage))
                                }
                            }
                        }
                    }
                }
            }

            // Total
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = StringResourceManager.getString("total", currentLanguage),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = MonedaUtils.formatearImporte(uiState.totalTicket, moneda),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // Botonera
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = { cancelTicket = true },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) { Text(StringResourceManager.getString("cancelar", currentLanguage)) }

                Button(
                    onClick = { navController.safePopBackStack() }, // los cambios ya están en el VM
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) { Text(StringResourceManager.getString("aceptar", currentLanguage)) }
            }
        }
        if (cancelTicket) AlertDialog(onDismissRequest = { cancelTicket = false }, title = { Text(StringResourceManager.getString("cancel_ticket_confirm", currentLanguage)) }, confirmButton = { TextButton(onClick = { vm.cancelarTicket(); cancelTicket = false; navController.safePopBackStack() }) { Text(StringResourceManager.getString("confirmar", currentLanguage)) } }, dismissButton = { TextButton(onClick = { cancelTicket = false }) { Text(StringResourceManager.getString("volver", currentLanguage)) } })
        AdsBottomBar()
    }
}
