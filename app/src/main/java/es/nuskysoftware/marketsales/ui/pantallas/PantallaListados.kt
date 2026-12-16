// app/src/main/java/es/nuskysoftware/marketsales/ui/pantallas/PantallaListados.kt
package es.nuskysoftware.marketsales.ui.pantallas

// Responsabilidad: Muestra el listado básico de mercadillos y los informes Premium mínimos.

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import es.nuskysoftware.marketsales.R
import es.nuskysoftware.marketsales.ads.AdsBottomBar
import es.nuskysoftware.marketsales.data.local.dao.ArticuloMasVendidoInforme
import es.nuskysoftware.marketsales.data.local.dao.MetodoPagoInforme
import es.nuskysoftware.marketsales.data.local.dao.TotalesInforme
import es.nuskysoftware.marketsales.data.local.database.AppDatabase
import es.nuskysoftware.marketsales.data.local.entity.MercadilloEntity
import es.nuskysoftware.marketsales.ui.viewmodel.MercadilloViewModel
import es.nuskysoftware.marketsales.ui.viewmodel.MercadilloViewModelFactory
import es.nuskysoftware.marketsales.utils.ConfigurationManager
import es.nuskysoftware.marketsales.utils.Money
import es.nuskysoftware.marketsales.utils.StringResourceManager
import es.nuskysoftware.marketsales.utils.safePopBackStack
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
// Presenta un listado disponible en Free y estadísticas agregadas para Premium.
fun PantallaListados(navController: NavController? = null) {
    val context = LocalContext.current
    val language by ConfigurationManager.idioma.collectAsState()
    val currency by ConfigurationManager.moneda.collectAsState()
    val premium by ConfigurationManager.esPremium.collectAsState()
    val ready by ConfigurationManager.esPremiumReady.collectAsState()
    val isPremium = ready && premium
    val uid by ConfigurationManager.usuarioLogueado.collectAsState()
    val currentYear = remember { LocalDate.now().year }
    var showAllYears by remember { mutableStateOf(false) }
    val marketViewModel: MercadilloViewModel = viewModel(factory = MercadilloViewModelFactory(context))
    val markets by marketViewModel.mercadillos.collectAsState()

    val startDay = if (isPremium && showAllYears) Long.MIN_VALUE else LocalDate.of(currentYear, 1, 1).toEpochDay()
    val endDay = if (isPremium && showAllYears) Long.MAX_VALUE else LocalDate.of(currentYear + 1, 1, 1).toEpochDay()
    val salesDao = remember(context) { AppDatabase.getDatabase(context).lineasVentaDao() }
    val totalsFlow = remember(uid, startDay, endDay) {
        salesDao.observarTotalesInforme(uid.orEmpty(), startDay, endDay)
    }
    val methodsFlow = remember(uid, startDay, endDay) {
        salesDao.observarTotalesPorMetodo(uid.orEmpty(), startDay, endDay)
    }
    val bestItemsFlow = remember(uid, startDay, endDay) {
        salesDao.observarArticulosMasVendidos(uid.orEmpty(), startDay, endDay)
    }
    val totals by totalsFlow.collectAsState(initial = TotalesInforme(0, 0.0, 0.0))
    val paymentMethods by methodsFlow.collectAsState(initial = emptyList<MetodoPagoInforme>())
    val bestItems by bestItemsFlow.collectAsState(initial = emptyList<ArticuloMasVendidoInforme>())
    val t: (String) -> String = { key -> StringResourceManager.getString(key, language) }
    val amount: (Double) -> String = { value -> formatAmount(value, currency, language) }
    // La consulta del historial es común; solo Premium tiene el filtro de año y los totales agregados.
    val filteredMarkets = markets
        .filter { (isPremium && showAllYears) || ((it.fechaEpochDay ?: Long.MIN_VALUE) >= startDay && (it.fechaEpochDay ?: Long.MIN_VALUE) < endDay) }
        .sortedByDescending { it.fechaEpochDay ?: Long.MIN_VALUE }

    Scaffold(
        bottomBar = { AdsBottomBar() },
        topBar = {
            TopAppBar(
                title = { Text(t("listados"), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { navController?.safePopBackStack() }) {
                        Icon(painterResource(R.drawable.ic_arrow_left), contentDescription = t("volver"))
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
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isPremium) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !showAllYears, onClick = { showAllYears = false }, label = { Text(t("informe_este_ano").replace("{0}", currentYear.toString())) })
                        FilterChip(selected = showAllYears, onClick = { showAllYears = true }, label = { Text(t("informe_todos_los_anos")) })
                    }
                }
                item {
                    Card {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(t("informe_resumen"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("${t("informe_mercadillos")}: ${totals.mercadillos}")
                            Text("${t("total_ventas")}: ${amount(totals.ventas)}")
                            Text("${t("total_gastos")}: ${amount(totals.gastos)}")
                            Text("${t("resultado_mercadillo")}: ${amount(totals.ventas - totals.gastos)}", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                item {
                    Card {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(t("informe_metodos_pago"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            if (paymentMethods.isEmpty()) Text(t("sin_datos"))
                            paymentMethods.forEach { row ->
                                Text("${localizedPaymentMethod(row.metodoPago, t)}: ${amount(row.total)}")
                            }
                        }
                    }
                }
                item {
                    Card {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(t("informe_articulos_mas_vendidos"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            if (bestItems.isEmpty()) Text(t("sin_datos"))
                            bestItems.forEachIndexed { index, row ->
                                Text("${index + 1}. ${row.articulo} — ${row.unidades} ${t("informe_unidades")}")
                            }
                        }
                    }
                }
            }
            // Hace visible desde 1.0 qué informes Premium se ofrecerán en versiones posteriores.
            item {
                Text(
                    t("informes_premium_proximamente"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            listOf(
                "informes_graficas" to "informes_graficas_descripcion",
                "informes_comparativas" to "informes_comparativas_descripcion",
                "informes_exportar" to "informes_exportar_descripcion",
                "informes_rentabilidad" to "informes_rentabilidad_descripcion"
            ).forEach { (titleKey, descriptionKey) ->
                item(key = titleKey) {
                    PremiumReportComingSoon(
                        title = t(titleKey),
                        description = t(descriptionKey),
                        badge = t("premium_proximamente")
                    )
                }
            }
            item {
                Text(t("informe_listado_mercadillos"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            if (filteredMarkets.isEmpty()) {
                item { Text(t("informe_sin_mercadillos"), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            } else {
                items(filteredMarkets, key = { it.idMercadillo }) { market ->
                    MarketListingCard(market = market, t = t, amount = amount, includeTotals = isPremium)
                }
            }
        }
    }
}

@Composable
// Presenta una función Premium futura como informativa y no interactiva.
private fun PremiumReportComingSoon(title: String, description: String, badge: String) {
    Card {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(title, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                Text(
                    badge,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
// Resume los datos básicos de un mercadillo sin exponer información de otra cuenta.
private fun MarketListingCard(
    market: MercadilloEntity,
    t: (String) -> String,
    amount: (Double) -> String,
    includeTotals: Boolean
) {
    // La cuota de participación es un gasto del mercadillo, aunque se almacene en su propia columna.
    val gastosTotales = Money.sum(listOf(market.totalGastos, market.importeSuscripcion))
    Card {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(market.lugar.ifBlank { t("mercadillo_sin_lugar") }, fontWeight = FontWeight.SemiBold)
            Text(market.fecha, style = MaterialTheme.typography.bodyMedium)
            if (includeTotals) {
                Text("${t("total_ventas")}: ${amount(market.totalVentas)}")
                Text("${t("total_gastos")}: ${amount(gastosTotales)}")
                Text("${t("resultado_mercadillo")}: ${amount(Money.round(market.totalVentas - gastosTotales))}")
            }
        }
    }
}

// Formatea con el símbolo de moneda configurado y la convención del idioma de la aplicación.
private fun formatAmount(value: Double, configuredCurrency: String, language: String): String {
    val locale = if (language.equals("en", ignoreCase = true)) Locale.US else Locale("es", "ES")
    val symbol = configuredCurrency.substringBefore(' ').ifBlank { "€" }
    return "${NumberFormat.getNumberInstance(locale).format(value)} $symbol"
}

// Traduce las etiquetas de método que ya se guardan normalizadas en los recibos.
private fun localizedPaymentMethod(method: String, t: (String) -> String): String = when (method.uppercase()) {
    "EFECTIVO" -> t("efectivo")
    "BIZUM" -> "Bizum"
    "TARJETA" -> t("tarjeta")
    else -> method
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistorialMercadillos(navController: NavController) {
    val context = LocalContext.current
    val language by ConfigurationManager.idioma.collectAsState()
    val currency by ConfigurationManager.moneda.collectAsState()
    val isPremium by ConfigurationManager.esPremium.collectAsState()
    val ready by ConfigurationManager.esPremiumReady.collectAsState()
    val allYears = ready && isPremium
    val currentYear = LocalDate.now().year
    val marketViewModel: MercadilloViewModel = viewModel(factory = MercadilloViewModelFactory(context))
    val markets by marketViewModel.mercadillos.collectAsState()
    val t: (String) -> String = { key -> StringResourceManager.getString(key, language) }
    val amount: (Double) -> String = { value -> formatAmount(value, currency, language) }
    val groups = remember(markets, currentYear, allYears) {
        markets.mapNotNull { market ->
            val day = market.fechaEpochDay ?: return@mapNotNull null
            val year = LocalDate.ofEpochDay(day).year
            if (allYears || year == currentYear) year to market else null
        }.sortedByDescending { it.second.fechaEpochDay }
            .groupBy({ it.first }, { it.second })
    }
    Scaffold(
        bottomBar = { AdsBottomBar() },
        topBar = {
            TopAppBar(
                title = { Text(t("mercadillos"), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { navController.safePopBackStack() }) {
                        Icon(painterResource(R.drawable.ic_arrow_left), contentDescription = t("volver"))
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
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (groups.isEmpty()) {
                item { Text(t("informe_sin_mercadillos")) }
            }
            groups.forEach { (year, entries) ->
                item(key = "year-$year") {
                    Text(year.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                items(entries, key = { it.idMercadillo }) { market ->
                    MarketListingCard(market, t, amount, includeTotals = allYears)
                }
            }
        }
    }
}
