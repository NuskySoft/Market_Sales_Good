// app/src/main/java/es/nuskysoftware/marketsales/ui/pantallas/PantallaInventario.kt
package es.nuskysoftware.marketsales.ui.pantallas

// Responsabilidad: Consulta y actualiza las existencias Premium usando el flujo persistente del catálogo.

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import es.nuskysoftware.marketsales.R
import es.nuskysoftware.marketsales.ads.AdsBottomBar
import es.nuskysoftware.marketsales.data.local.entity.ArticuloEntity
import es.nuskysoftware.marketsales.ui.viewmodel.ArticuloViewModel
import es.nuskysoftware.marketsales.ui.viewmodel.ArticuloViewModelFactory
import es.nuskysoftware.marketsales.utils.ConfigurationManager
import es.nuskysoftware.marketsales.utils.MonedaUtils
import es.nuskysoftware.marketsales.utils.Money
import es.nuskysoftware.marketsales.utils.StringResourceManager
import es.nuskysoftware.marketsales.utils.safePopBackStack

/**
 * Presenta artículos con control de existencias, coste conocido y acciones de entrada o recuento.
 * Los cambios se guardan mediante ArticuloViewModel para reutilizar la transacción Room y su sincronización.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaInventario(navController: NavController? = null) {
    val ready by ConfigurationManager.esPremiumReady.collectAsState()
    val premium by ConfigurationManager.esPremium.collectAsState()
    if (!ready || !premium) {
        val idioma by ConfigurationManager.idioma.collectAsState()
        Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        StringResourceManager.getString("inventario", idioma),
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { navController?.safePopBackStack() }) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_arrow_left),
                            contentDescription = StringResourceManager.getString("volver", idioma)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = androidx.compose.material3.MaterialTheme.colorScheme.primary,
                    titleContentColor = androidx.compose.material3.MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = androidx.compose.material3.MaterialTheme.colorScheme.onPrimary
                )
            )
        },
        bottomBar = { AdsBottomBar() }
        ) { padding ->
            androidx.compose.foundation.layout.Box(
                Modifier.fillMaxSize().padding(padding).padding(24.dp),
                contentAlignment = androidx.compose.ui.Alignment.Center
            ) {
                if (ready) Text(StringResourceManager.getString("utilidades_premium_msg", idioma))
                else androidx.compose.material3.CircularProgressIndicator()
            }
        }
        return
    }
    val context = LocalContext.current
    val articuloViewModel: ArticuloViewModel = viewModel(factory = ArticuloViewModelFactory(context))
    val idioma by ConfigurationManager.idioma.collectAsState()
    val moneda by ConfigurationManager.moneda.collectAsState()
    val esPremium by ConfigurationManager.esPremium.collectAsState()
    val articulos by articuloViewModel.articulos.collectAsState()
    val estado by articuloViewModel.uiState.collectAsState()
    val snackbar = remember { SnackbarHostState() }

    var busqueda by rememberSaveable { mutableStateOf("") }
    var articuloEnEdicion by remember { mutableStateOf<ArticuloEntity?>(null) }
    var tipoAccion by remember { mutableStateOf<AccionStock?>(null) }
    var cantidadTexto by rememberSaveable { mutableStateOf("") }

    val esIngles = idioma.startsWith("en", ignoreCase = true)
    fun texto(es: String, en: String) = if (esIngles) en else es

    // Los mensajes del repositorio se muestran sin ocultar el estado actualizado del inventario.
    LaunchedEffect(estado.message, estado.error) {
        val mensaje = estado.error ?: estado.message
        if (mensaje != null) {
            snackbar.showSnackbar(mensaje)
            articuloViewModel.limpiarMensajes()
        }
    }

    val articulosConStock = remember(articulos) {
        articulos.filter { it.activo && it.controlarStock && it.stock != null }
    }
    val articulosVisibles = remember(articulosConStock, busqueda) {
        if (busqueda.isBlank()) articulosConStock
        else articulosConStock.filter { it.nombre.contains(busqueda.trim(), ignoreCase = true) }
    }
    val unidadesTotales = articulosConStock.sumOf { it.stock ?: 0 }
    val articulosConCoste = articulosConStock.filter { it.controlarCoste && it.precioCoste != null }
    val valorConocido = Money.round(articulosConCoste.sumOf { (it.stock ?: 0) * (it.precioCoste ?: 0.0) })
    val articulosSinCoste = articulosConStock.size - articulosConCoste.size

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        StringResourceManager.getString("inventario", idioma),
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { navController?.safePopBackStack() }) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_arrow_left),
                            contentDescription = StringResourceManager.getString("volver", idioma)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = androidx.compose.material3.MaterialTheme.colorScheme.primary,
                    titleContentColor = androidx.compose.material3.MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = androidx.compose.material3.MaterialTheme.colorScheme.onPrimary
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = androidx.compose.material3.MaterialTheme.colorScheme.secondaryContainer)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(texto("Existencias controladas", "Tracked stock"), fontWeight = FontWeight.SemiBold)
                    Text(texto("$unidadesTotales unidades · ${articulosConStock.size} artículos", "$unidadesTotales units · ${articulosConStock.size} items"))
                    Text(
                        texto("Valor con coste registrado: ${MonedaUtils.formatearImporte(valorConocido, moneda)}", "Value with recorded cost: ${MonedaUtils.formatearImporte(valorConocido, moneda)}"),
                        fontWeight = FontWeight.Medium
                    )
                    if (articulosSinCoste > 0) {
                        Text(
                            texto("$articulosSinCoste artículos sin coste registrado; no se incluyen en el valor.", "$articulosSinCoste items have no recorded cost and are excluded from the value."),
                            style = androidx.compose.material3.MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            OutlinedTextField(
                value = busqueda,
                onValueChange = { busqueda = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(texto("Buscar artículo", "Search items")) },
                singleLine = true
            )

            if (estado.loading) LinearProgressIndicator(Modifier.fillMaxWidth())

            if (articulosVisibles.isEmpty()) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            if (articulosConStock.isEmpty()) texto("No hay artículos con control de stock.", "There are no items with stock tracking enabled.")
                            else texto("No hay artículos que coincidan con la búsqueda.", "No items match this search."),
                            fontWeight = FontWeight.SemiBold
                        )
                        if (articulosConStock.isEmpty()) {
                            Text(texto("Activa «Controlar stock» en los artículos que quieras gestionar.", "Enable “Control stock” on the items you want to manage."))
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(articulosVisibles, key = { it.idArticulo }) { articulo ->
                        FilaInventario(
                            articulo = articulo,
                            moneda = moneda,
                            esIngles = esIngles,
                            habilitado = esPremium && !estado.loading,
                            onEntrada = {
                                articuloEnEdicion = articulo
                                tipoAccion = AccionStock.ENTRADA
                                cantidadTexto = ""
                            },
                            onAjuste = {
                                articuloEnEdicion = articulo
                                tipoAccion = AccionStock.AJUSTE
                                cantidadTexto = articulo.stock?.toString().orEmpty()
                            }
                        )
                    }
                }
            }
            AdsBottomBar()
        }
    }

    val articulo = articuloEnEdicion
    val accion = tipoAccion
    if (articulo != null && accion != null) {
        val cantidad = cantidadTexto.toIntOrNull()
    val cantidadValida = when (accion) {
            AccionStock.ENTRADA -> cantidad != null && cantidad > 0 && (articulo.stock ?: 0) + cantidad <= 999999
            AccionStock.AJUSTE -> cantidad != null && cantidad in 0..999999
        }
        val titulo = when (accion) {
            AccionStock.ENTRADA -> texto("Registrar entrada", "Register stock entry")
            AccionStock.AJUSTE -> texto("Ajustar existencias", "Adjust stock")
        }
        AlertDialog(
            onDismissRequest = { if (!estado.loading) { articuloEnEdicion = null; tipoAccion = null } },
            title = { Text(titulo) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(articulo.nombre)
                    Text(
                        when (accion) {
                            AccionStock.ENTRADA -> texto("Unidades que se añaden al stock actual (${articulo.stock}).", "Units to add to current stock (${articulo.stock}).")
                            AccionStock.AJUSTE -> texto("Introduce el recuento físico. Se sustituirá el stock actual (${articulo.stock}).", "Enter the physical count. It will replace current stock (${articulo.stock}).")
                        }
                    )
                    OutlinedTextField(
                        value = cantidadTexto,
                        onValueChange = { cantidadTexto = it.filter(Char::isDigit).take(6) },
                        label = { Text(texto("Unidades", "Units")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        enabled = !estado.loading
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = cantidadValida && !estado.loading,
                    onClick = {
                        val unidades = cantidad ?: return@TextButton
                        when (accion) {
                            AccionStock.ENTRADA -> articuloViewModel.registrarEntradaStock(articulo.idArticulo, unidades)
                            AccionStock.AJUSTE -> articuloViewModel.ajustarStockARecuento(articulo.idArticulo, unidades)
                        }
                        articuloEnEdicion = null
                        tipoAccion = null
                    }
                ) { Text(texto("Guardar", "Save")) }
            },
            dismissButton = {
                TextButton(
                    enabled = !estado.loading,
                    onClick = { articuloEnEdicion = null; tipoAccion = null }
                ) { Text(texto("Cancelar", "Cancel")) }
            }
        )
    }
}

/** Muestra un artículo inventariable y sus controles de entrada o recuento físico. */
@Composable
private fun FilaInventario(
    articulo: ArticuloEntity,
    moneda: String,
    esIngles: Boolean,
    habilitado: Boolean,
    onEntrada: () -> Unit,
    onAjuste: () -> Unit
) {
    val stock = articulo.stock ?: 0
    val coste = articulo.precioCoste.takeIf { articulo.controlarCoste }
    val importe = coste?.let { Money.round(stock * it) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(articulo.nombre, fontWeight = FontWeight.SemiBold)
            Text(if (esIngles) "Stock: $stock units" else "Stock: $stock unidades")
            if (importe != null) {
                Text(
                    if (esIngles) "Recorded cost: ${MonedaUtils.formatearImporte(importe, moneda)}" else "Valor al coste registrado: ${MonedaUtils.formatearImporte(importe, moneda)}",
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    if (esIngles) "Cost not recorded" else "Coste no registrado",
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(enabled = habilitado, onClick = onEntrada) {
                    Text(if (esIngles) "Add stock" else "Entrada")
                }
                OutlinedButton(enabled = habilitado, onClick = onAjuste) {
                    Text(if (esIngles) "Set count" else "Ajustar")
                }
            }
        }
    }
}

/** Distingue sumar unidades de fijar el resultado de un recuento físico. */
private enum class AccionStock {
    ENTRADA,
    AJUSTE
}
