package es.nuskysoftware.marketsales

// Responsabilidad: Punto de entrada Android: inicializa servicios y sincronización, observa la sesión y aloja la navegación Compose.

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.fillMaxSize
import es.nuskysoftware.marketsales.ui.components.DemoChrome
import es.nuskysoftware.marketsales.ui.components.DemoRestricted
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import es.nuskysoftware.marketsales.data.repository.ConfiguracionRepository
import es.nuskysoftware.marketsales.ui.navigation.addArqueoGraph
import es.nuskysoftware.marketsales.ui.pantallas.PantallaAltaMercadillo
import es.nuskysoftware.marketsales.ui.pantallas.PantallaArticulos
import es.nuskysoftware.marketsales.ui.pantallas.PantallaCambio
import es.nuskysoftware.marketsales.ui.pantallas.PantallaCategorias
import es.nuskysoftware.marketsales.ui.pantallas.PantallaConfiguracion
import es.nuskysoftware.marketsales.ui.pantallas.PantallaDatosEmpresa
import es.nuskysoftware.marketsales.ui.pantallas.PantallaEnviarRecibo
import es.nuskysoftware.marketsales.ui.pantallas.PantallaLogin
import es.nuskysoftware.marketsales.ui.pantallas.PantallaMercadillos
import es.nuskysoftware.marketsales.ui.pantallas.PantallaMetodoPago
import es.nuskysoftware.marketsales.ui.pantallas.PantallaPerfil
import es.nuskysoftware.marketsales.ui.pantallas.PantallaResumenVentas
import es.nuskysoftware.marketsales.ui.pantallas.PantallaSaldosPendientes
import es.nuskysoftware.marketsales.ui.pantallas.PantallaSplash
import es.nuskysoftware.marketsales.ui.pantallas.PantallaSplashDescarga
import es.nuskysoftware.marketsales.ui.pantallas.PantallaLogoutSplash
import es.nuskysoftware.marketsales.ui.pantallas.PantallaUtilidades
import es.nuskysoftware.marketsales.ui.pantallas.PantallaVentas
import es.nuskysoftware.marketsales.ui.pantallas.PantallaVentasCarrito
import es.nuskysoftware.marketsales.ui.theme.MarketSalesTheme
import es.nuskysoftware.marketsales.ui.viewmodel.ConfiguracionViewModel
import es.nuskysoftware.marketsales.ui.viewmodel.ConfiguracionViewModelFactory
import es.nuskysoftware.marketsales.ui.viewmodel.MercadilloViewModel
import es.nuskysoftware.marketsales.ui.viewmodel.MercadilloViewModelFactory
import es.nuskysoftware.marketsales.utils.ConfigurationManager
import es.nuskysoftware.marketsales.data.repository.MetodoPago as MetodoPagoRepo
import es.nuskysoftware.marketsales.utils.safePopBackStack
import es.nuskysoftware.marketsales.ads.AdsConsentManager
import es.nuskysoftware.marketsales.ads.FreeAdSettings
import com.google.android.gms.ads.MobileAds

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import es.nuskysoftware.marketsales.utils.StringResourceManager


import com.google.firebase.Firebase
import es.nuskysoftware.marketsales.ads.AdsInterstitialController   // ← mantiene import

import com.google.firebase.auth.auth
import com.google.firebase.firestore.firestore

import es.nuskysoftware.marketsales.ui.pantallas.PantallaDebugDatos
import es.nuskysoftware.marketsales.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.CancellationException
import es.nuskysoftware.marketsales.work.AutoEstadoScheduler
import es.nuskysoftware.marketsales.data.repository.AutoEstadoProcessor
import es.nuskysoftware.marketsales.data.local.database.AppDatabase
import es.nuskysoftware.marketsales.utils.AppModePolicy

class MainActivity : ComponentActivity() {

    companion object { private const val TAG = "MainActivity" }

    private val subscriptionNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            Log.i(TAG, "Permiso de avisos de suscripción: $granted")
        }

    private fun requestSubscriptionNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < 33) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return
        val preferences = getSharedPreferences("subscription_notice_permissions", MODE_PRIVATE)
        if (preferences.getBoolean("requested", false)) return
        preferences.edit().putBoolean("requested", true).apply()
        subscriptionNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    @RequiresApi(Build.VERSION_CODES.O)
    // Inicializa los servicios de la actividad y establece su contenido Compose.
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Reanuda las obligaciones locales de recibos tras cerrar o reiniciar Android.
        runCatching { es.nuskysoftware.marketsales.work.ReceiptWorker.start(applicationContext) }
        es.nuskysoftware.marketsales.data.repository.AccountSession.start(applicationContext)
        es.nuskysoftware.marketsales.work.BusinessSyncScheduler.start(applicationContext)
        iniciarAutoestados()
        runCatching { es.nuskysoftware.marketsales.work.StockMovementScheduler.start(applicationContext) }
            .onFailure { Log.w(TAG, "Stock retry will be scheduled on next startup", it) }


        // 🔹 Sincronización híbrida (Room ↔ Firebase) al iniciar la app
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = es.nuskysoftware.marketsales.data.repository.AuthRepository(this@MainActivity)
                repo.refreshUserConfiguration()
            } catch (e: Exception) {
                Log.e(TAG, "❌ Error ejecutando sincronización inicial", e)
            }
        }

        // 1) Inicializa el gestor UMP
        FreeAdSettings.restore(applicationContext)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (isActive) {
                    val wait = FreeAdSettings.refresh(applicationContext)
                    if (!FreeAdSettings.policy.value.interstitials) {
                        AdsInterstitialController.dropPreloaded()
                    } else {
                        AdsInterstitialController.preload(applicationContext)
                    }
                    delay(wait)
                }
            }
        }
        AdsConsentManager.init(this)

        Log.d(TAG, "🚀 MainActivity iniciada")
        // 2) Pide/actualiza consentimiento y muestra el formulario si hace falta
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                // Retry a transient UMP failure, with a bounded delay, only while visible.
                repeat(3) { attempt ->
                    if (AdsConsentManager.canRequestAds.value) return@repeatOnLifecycle
                    if (attempt > 0) delay(15_000L * attempt)
                    AdsConsentManager.requestConsentAndShowFormIfRequired(this@MainActivity) {
                        android.util.Log.i("MarketSalesAds", "Consent attempt completed")
                    }
                    delay(20_000L)
                }
            }
        }
        lifecycleScope.launch {
            AdsConsentManager.canRequestAds.collectLatest { allowed ->
                if (allowed) MobileAds.initialize(this@MainActivity) {
                    AdsInterstitialController.preload(this@MainActivity)
                }
            }
        }

        setContent {
            val configuracionRepository = remember { ConfiguracionRepository(this@MainActivity) }
            val configuracionViewModel: ConfiguracionViewModel =
                viewModel(factory = ConfiguracionViewModelFactory(configuracionRepository))

            MarketSalesTheme(configurationManager = ConfigurationManager) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val owner by ConfigurationManager.usuarioLogueado.collectAsState()
                    key(owner) { NavigationSystem(configuracionViewModel) }
                    es.nuskysoftware.marketsales.ui.composables.RecoveryDialogs()
                }
            }
        }
    }
    // Mantiene las comprobaciones temporales ligadas al ciclo de vida visible y a la cuenta activa.
    private fun iniciarAutoestados() {
        runCatching { AutoEstadoScheduler.scheduleDaily(applicationContext) }
            .onFailure { Log.w(TAG, "No se pudo programar autoestados", it) }
        val processor = AutoEstadoProcessor(AppDatabase.getDatabase(applicationContext))
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                ConfigurationManager.usuarioLogueado.collectLatest { owner ->
                    if (owner.isNullOrBlank()) return@collectLatest
                    es.nuskysoftware.marketsales.data.repository.CatalogDefaults.ensure(AppDatabase.getDatabase(applicationContext), owner)
                    if (owner == AppModePolicy.DEMO_USER_ID) return@collectLatest
                    runCatching {
                        val cancellationPending = es.nuskysoftware.marketsales.work.SubscriptionNoticeScheduler
                            .refreshAndSchedule(applicationContext, owner)
                        if (cancellationPending) requestSubscriptionNotificationPermissionIfNeeded()
                    }.onFailure { Log.w(TAG, "No se pudieron actualizar los avisos de vencimiento Premium", it) }
                    runCatching { es.nuskysoftware.marketsales.work.ReceiptWorker.request(applicationContext) }
                    // Refrescar al entrar en primer plano o cambiar de cuenta, no cada minuto.
                    es.nuskysoftware.marketsales.work.BusinessSyncScheduler.request(applicationContext)
                    // El reloj de autoestados sigue siendo local; solo solicita subida si modifica datos.
                    while (isActive) {
                        try {
                            if (processor.apply(owner) > 0) AutoEstadoScheduler.requestUpload(applicationContext)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (failure: Exception) {
                            Log.w(TAG, "Reintento de autoestados", failure)
                        }
                        delay(60_000L)
                    }
                }
            }
        }
    }
}

@RequiresApi(Build.VERSION_CODES.O)
@SuppressLint("UnrememberedGetBackStackEntry", "ContextCastToActivity")
@Composable
// Define los destinos de navegación y sus restricciones, observando la cuenta y modalidad actuales.
fun NavigationSystem(configuracionViewModel: ConfiguracionViewModel) {
    val navController = rememberNavController()
    var showSplash by remember { mutableStateOf(true) }

    // ▼▼ Evaluar intersticial solo al entrar en pantallas permitidas (GATE por premium resuelto) ▼▼
    val activity = LocalContext.current as? ComponentActivity
    val canRequestAds by AdsConsentManager.canRequestAds.collectAsState()
    val esPremium by ConfigurationManager.esPremium.collectAsState()
    val esPremiumReady by ConfigurationManager.esPremiumReady.collectAsState()
    val backStackEntry by navController.currentBackStackEntryAsState()

    LaunchedEffect(backStackEntry?.destination?.route, canRequestAds, esPremium, esPremiumReady) {
        val route = backStackEntry?.destination?.route ?: return@LaunchedEffect
        // Lista positiva de pantallas no críticas; nunca interrumpir ventas, cobros o gastos.
        val safeRoutes = setOf("configuracion", "perfil", "categorias", "articulos", "utilidades", "listados", "inventario")
        if (activity != null && esPremiumReady && canRequestAds && !esPremium && route in safeRoutes) {
            AdsInterstitialController.maybeShow(activity)
        }
    }

    // Si pasa a premium en caliente, limpia cualquier interstitial precargado
    LaunchedEffect(esPremium, esPremiumReady, canRequestAds) {
        android.util.Log.i("MarketSalesAds", "session gate: consent=$canRequestAds planReady=$esPremiumReady premium=$esPremium")
        if (esPremium || !canRequestAds || !esPremiumReady) AdsInterstitialController.dropPreloaded()
        else if (activity != null) AdsInterstitialController.preload(activity)
    }
    // ▲▲ Fin interstitial ▲▲

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(2000)
        showSplash = false
    }

    androidx.compose.foundation.layout.Column(Modifier.fillMaxSize()) {
    es.nuskysoftware.marketsales.update.WebUpdateNotice(!showSplash && backStackEntry?.destination?.route == "mercadillos")

    androidx.compose.foundation.layout.Box(Modifier.weight(1f)) {
    DemoChrome(navController, ready = !showSplash) {
    if (showSplash) {
        PantallaSplash()
    } else {
        NavHost(navController = navController, startDestination = "mercadillos") {

            composable("logout") { PantallaLogoutSplash(navController) }

            composable("mercadillos") {
                PantallaMercadillos(navController)
                es.nuskysoftware.marketsales.ui.recibos.ReceiptWelcome(navController)
            }

            composable("registro") {
                PantallaLogin(navController = navController, initialRegister = true)
            }

            composable("login") {
                PantallaLogin(
                    onNavigateToMain = { navController.safePopBackStack() },
                    navController = navController
                )
            }

            composable("splash_descarga") {
                PantallaSplashDescarga(
                    navController = navController,
                    destinoDespues = "mercadillos"
                )
            }

            composable("configuracion") { PantallaConfiguracion(navController) }
            composable("perfil") { DemoRestricted(navController) { PantallaPerfil(navController) } }
            composable("categorias") { PantallaCategorias(navController) }
            composable("articulos") { PantallaArticulos(navController) }
            composable("inventario") { es.nuskysoftware.marketsales.ui.pantallas.PantallaInventario(navController) }
            composable("listados") { DemoRestricted(navController) { es.nuskysoftware.marketsales.ui.pantallas.PantallaListados(navController) } }
            composable("utilidades") { DemoRestricted(navController) { PantallaUtilidades(navController) } }
            composable("saldos_pendientes") { PremiumRoute(navController) { PantallaSaldosPendientes(navController) } }
            composable("datos_empresa") { PremiumRoute(navController) { PantallaDatosEmpresa(navController) } }
            composable("recibo_correo") { PremiumRoute(navController) { es.nuskysoftware.marketsales.ui.recibos.MailSettingsScreen(navController) } }
            // En Free siguen siendo visibles las solicitudes previamente autorizadas, sin crear otras.
            composable("recibo_envios") { DemoRestricted(navController) { es.nuskysoftware.marketsales.ui.recibos.MailQueueScreen(navController) } }

            // Pantalla de depuración para activar/desactivar datos (solo en compilaciones debug)
            if (BuildConfig.DEBUG) {
                composable("debug_datos") {
                    DemoRestricted(navController) { PantallaDebugDatos(navController) }
                }
            }

            composable("alta_mercadillo") { PantallaAltaMercadillo(navController) }

            // Ruta independiente de alta rápida, con fecha preseleccionada y permiso comprobado.
            composable(
                route = "alta_mercadillo_fecha/{fecha}",
                arguments = listOf(navArgument("fecha") { type = NavType.StringType })
            ) { entry ->
                val fecha = entry.arguments?.getString("fecha").orEmpty()
                if (esPremium && esPremiumReady) {
                    PantallaAltaMercadillo(navController, fechaPreseleccionada = fecha)
                } else {
                    LaunchedEffect(Unit) {
                        es.nuskysoftware.marketsales.utils.DemoAccess.show("premium_calendar_create")
                        navController.safePopBackStack()
                    }
                }
            }

            composable(
                route = "editar_mercadillo/{mercadilloId}",
                arguments = listOf(navArgument("mercadilloId") { type = NavType.StringType })
            ) { backStackEntry ->
                val mercadilloId = backStackEntry.arguments?.getString("mercadilloId")
                PantallaAltaMercadillo(navController, mercadilloId)
            }

            // Ventas
            composable(
                route = "ventas/{mercadilloId}",
                arguments = listOf(navArgument("mercadilloId") { type = NavType.StringType })
            ) { backStackEntry ->
                val mercadilloId = backStackEntry.arguments?.getString("mercadilloId")
                if (mercadilloId != null) {
                    PantallaVentasWrapper(navController, mercadilloId)
                }
            }

            // Gastos
            composable(
                route = "gastos/{mercadilloId}",
                arguments = listOf(navArgument("mercadilloId") { type = NavType.StringType })
            ) { backStackEntry ->
                val mercadilloId = backStackEntry.arguments?.getString("mercadilloId") ?: return@composable
                PantallaGastosWrapper(navController, mercadilloId)
            }

            // Método de pago
            composable(
                route = "metodo_pago/{mercadilloId}/{totalFmt}",
                arguments = listOf(
                    navArgument("mercadilloId") { type = NavType.StringType },
                    navArgument("totalFmt") { type = NavType.StringType }
                )
            ) { backStackEntry ->
                val mercadilloId = backStackEntry.arguments?.getString("mercadilloId") ?: ""
                val totalFmt = backStackEntry.arguments?.getString("totalFmt") ?: ""

                PantallaMetodoPago(
                    totalFormateado = totalFmt,
                    onMetodoSeleccionado = { metodo ->
                        when (metodo) {
                            es.nuskysoftware.marketsales.ui.pantallas.MetodoPago.EFECTIVO -> {
                                navController.navigate(
                                    "cambio/${Uri.encode(mercadilloId)}/${Uri.encode(totalFmt)}"
                                )
                            }
                            es.nuskysoftware.marketsales.ui.pantallas.MetodoPago.BIZUM -> {
                                navController.navigate(
                                    "enviar_recibo/${Uri.encode(mercadilloId)}/${Uri.encode(totalFmt)}/bizum"
                                )
                            }
                            es.nuskysoftware.marketsales.ui.pantallas.MetodoPago.TARJETA -> {
                                navController.navigate(
                                    "enviar_recibo/${Uri.encode(mercadilloId)}/${Uri.encode(totalFmt)}/tarjeta"
                                )
                            }
                        }
                    },
                    onBack = { navController.safePopBackStack() }
                )
            }

            // Cambio (efectivo)
            composable(
                route = "cambio/{mercadilloId}/{totalFmt}",
                arguments = listOf(
                    navArgument("mercadilloId") { type = NavType.StringType },
                    navArgument("totalFmt") { type = NavType.StringType }
                )
            ) { backStackEntry ->
                val mercadilloId = backStackEntry.arguments?.getString("mercadilloId") ?: ""
                val totalFmt = backStackEntry.arguments?.getString("totalFmt") ?: ""
                PantallaCambio(
                    totalFormateado = totalFmt,
                    onBack = { navController.safePopBackStack() },
                    onConfirmarCambio = {
                        navController.navigate(
                            "enviar_recibo/${Uri.encode(mercadilloId)}/${Uri.encode(totalFmt)}/efectivo"
                        )
                    }
                )
            }

            // Carrito de gastos
            composable(
                route = "carrito_gastos/{mercadilloId}",
                arguments = listOf(navArgument("mercadilloId") { type = NavType.StringType })
            ) { backStackEntry ->
                val activity = LocalContext.current as ComponentActivity
                val gastosVM: es.nuskysoftware.marketsales.ui.viewmodel.GastosViewModel =
                    viewModel(activity, key = "gastos-${ConfigurationManager.getCurrentUserId()}", factory = es.nuskysoftware.marketsales.ui.viewmodel.GastosViewModelFactory(activity.applicationContext))

                es.nuskysoftware.marketsales.ui.pantallas.gastos.PantallaGastosCarrito(
                    navController = navController,
                    gastosViewModel = gastosVM
                )
            }

            // Método de pago de gastos
            composable(
                route = "metodo_pago_gastos/{mercadilloId}/{totalFmt}",
                arguments = listOf(
                    navArgument("mercadilloId") { type = NavType.StringType },
                    navArgument("totalFmt") { type = NavType.StringType }
                )
            ) { backStackEntry ->
                val mercadilloId = backStackEntry.arguments?.getString("mercadilloId") ?: ""
                val totalFmt = backStackEntry.arguments?.getString("totalFmt") ?: ""
                val activity = LocalContext.current as ComponentActivity
                val gastosVM: es.nuskysoftware.marketsales.ui.viewmodel.GastosViewModel =
                    viewModel(
                        activity,
                        key = "gastos-${ConfigurationManager.getCurrentUserId()}",
                        factory = es.nuskysoftware.marketsales.ui.viewmodel.GastosViewModelFactory(
                            activity.applicationContext
                        )
                    )

                val currentLanguage by ConfigurationManager.idioma.collectAsState()
                var mostrarDialogoCaja by remember { mutableStateOf(false) }

                PantallaMetodoPago(
                    totalFormateado = totalFmt,
                    onMetodoSeleccionado = { metodo ->
                        when (metodo) {
                            es.nuskysoftware.marketsales.ui.pantallas.MetodoPago.EFECTIVO -> {
                                // Primero preguntamos si se descuenta de caja o no
                                mostrarDialogoCaja = true
                            }
                            es.nuskysoftware.marketsales.ui.pantallas.MetodoPago.BIZUM -> {
                                val metodoStr = "bizum"
                                gastosVM.configurarDescontarDeCajaParaEfectivo(false)
                                gastosVM.cargarGastos(mercadilloId, metodoStr) {
                                    navController.safePopBackStack(
                                        route = "mercadillos",
                                        inclusive = false
                                    )
                                }
                            }
                            es.nuskysoftware.marketsales.ui.pantallas.MetodoPago.TARJETA -> {
                                val metodoStr = "tarjeta"
                                gastosVM.configurarDescontarDeCajaParaEfectivo(false)
                                gastosVM.cargarGastos(mercadilloId, metodoStr) {
                                    navController.safePopBackStack(
                                        route = "mercadillos",
                                        inclusive = false
                                    )
                                }
                            }
                        }
                    },
                    onBack = { navController.safePopBackStack() }
                )

                if (mostrarDialogoCaja) {
                    AlertDialog(
                        onDismissRequest = { mostrarDialogoCaja = false },
                        title = {
                            Text(
                                StringResourceManager.getString(
                                    "gasto_efectivo_caja_titulo",
                                    currentLanguage
                                )
                            )
                        },
                        text = {
                            Text(
                                StringResourceManager.getString(
                                    "gasto_efectivo_caja_mensaje",
                                    currentLanguage
                                )
                            )
                        },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    // Sí: descontar de caja
                                    gastosVM.configurarDescontarDeCajaParaEfectivo(true)
                                    val metodoStr = "efectivo"
                                    gastosVM.cargarGastos(mercadilloId, metodoStr) {
                                        navController.safePopBackStack(
                                            route = "mercadillos",
                                            inclusive = false
                                        )
                                    }
                                    mostrarDialogoCaja = false
                                }
                            ) {
                                Text(
                                    StringResourceManager.getString(
                                        "SI",
                                        currentLanguage
                                    )
                                )
                            }
                        },
                        dismissButton = {
                            TextButton(
                                onClick = {
                                    // No: no se descuenta de caja
                                    gastosVM.configurarDescontarDeCajaParaEfectivo(false)
                                    val metodoStr = "efectivo"
                                    gastosVM.cargarGastos(mercadilloId, metodoStr) {
                                        navController.safePopBackStack(
                                            route = "mercadillos",
                                            inclusive = false
                                        )
                                    }
                                    mostrarDialogoCaja = false
                                }
                            ) {
                                Text(
                                    StringResourceManager.getString(
                                        "NO",
                                        currentLanguage
                                    )
                                )
                            }
                        }
                    )
                }
            }

            // Enviar recibo
            composable(
                route = "enviar_recibo/{mercadilloId}/{totalFmt}/{metodo}",
                arguments = listOf(
                    navArgument("mercadilloId") { type = NavType.StringType },
                    navArgument("totalFmt") { type = NavType.StringType },
                    navArgument("metodo") { type = NavType.StringType }
                )
            ) { backStackEntry ->
                val mercadilloId = backStackEntry.arguments?.getString("mercadilloId") ?: ""
                val totalFmt = backStackEntry.arguments?.getString("totalFmt") ?: ""
                val metodo = backStackEntry.arguments?.getString("metodo") ?: ""
                val ventasRoute = "ventas/$mercadilloId"
                val parent = navController.getBackStackEntry(ventasRoute)
                val context = LocalContext.current
                val ventasVM: es.nuskysoftware.marketsales.ui.viewmodel.VentasViewModel =
                    viewModel(parent, factory = es.nuskysoftware.marketsales.ui.viewmodel.VentasViewModelFactory(context))

                PantallaEnviarRecibo(
                    totalFormateado = totalFmt,
                    metodo = metodo,
                    onBack = { navController.safePopBackStack() },
                    onFinalizarVenta = {
                        val metodoRepo = when (metodo.lowercase()) {
                            "efectivo" -> MetodoPagoRepo.EFECTIVO
                            "bizum" -> MetodoPagoRepo.BIZUM
                            else -> MetodoPagoRepo.TARJETA
                        }
                        ventasVM.finalizarVenta(metodoRepo)
                        navController.safePopBackStack(route = ventasRoute, inclusive = false)
                    }
                )
            }

            // Carrito
            composable(
                route = "carrito/{mercadilloId}",
                arguments = listOf(navArgument("mercadilloId") { type = NavType.StringType })
            ) { backStackEntry ->
                val mercadilloId = backStackEntry.arguments?.getString("mercadilloId") ?: return@composable
                val parent = navController.getBackStackEntry("ventas/$mercadilloId")
                val context = LocalContext.current
                val ventasVM: es.nuskysoftware.marketsales.ui.viewmodel.VentasViewModel =
                    viewModel(parent, factory = es.nuskysoftware.marketsales.ui.viewmodel.VentasViewModelFactory(context))

                es.nuskysoftware.marketsales.ui.pantallas.PantallaVentasCarrito(
                    navController = navController,
                    ventasViewModel = ventasVM
                )
            }

            // Resumen
            composable(
                route = "resumen/{mercadilloId}",
                arguments = listOf(navArgument("mercadilloId") { type = NavType.StringType })
            ) { backStackEntry ->
                val mercadilloId = backStackEntry.arguments?.getString("mercadilloId") ?: return@composable

                val cameFromArqueo = navController.previousBackStackEntry
                    ?.destination
                    ?.route
                    ?.startsWith("arqueo") == true

                PantallaResumenVentas(
                    mercadilloId = mercadilloId,
                    onBack = { navController.safePopBackStack() },
                    mostrarAbono = !cameFromArqueo
                )
            }

            composable("historial_mercadillos") {
                es.nuskysoftware.marketsales.ui.pantallas.HistorialMercadillos(navController)
            }

            // Subgrafo Arqueo
            addArqueoGraph(navController)
        }
    }
    }
    }
    es.nuskysoftware.marketsales.utils.FooterMarca()
    }
}

@Composable
fun PantallaVentasWrapper(navController: NavController, mercadilloId: String) {
    val context = LocalContext.current
    val mercadilloViewModel: MercadilloViewModel = viewModel(
        factory = MercadilloViewModelFactory(context)
    )

    LaunchedEffect(mercadilloId) { mercadilloViewModel.cargarMercadillo(mercadilloId) }

    val mercadilloParaEditar by mercadilloViewModel.mercadilloParaEditar.collectAsState()

    mercadilloParaEditar?.let { mercadillo ->
        PantallaVentas(
            navController = navController,
            mercadilloActivo = mercadillo
        )
    }
}

@Composable
fun PantallaGastosWrapper(navController: NavController, mercadilloId: String) {
    val context = LocalContext.current
    val mercadilloViewModel: MercadilloViewModel = viewModel(
        factory = MercadilloViewModelFactory(context)
    )

    LaunchedEffect(mercadilloId) { mercadilloViewModel.cargarMercadillo(mercadilloId) }

    val mercadilloParaEditar by mercadilloViewModel.mercadilloParaEditar.collectAsState()

    mercadilloParaEditar?.let { mercadillo ->
        es.nuskysoftware.marketsales.ui.pantallas.gastos.PantallaGastos(
            navController = navController,
            mercadilloActivo = mercadillo
        )
    }
}

private fun NavController.tryGetBackStackEntrySafe(route: String)
        : androidx.navigation.NavBackStackEntry? =
    try { getBackStackEntry(route) } catch (_: IllegalArgumentException) { null }

fun pingFirestoreProd() {
    val uid = Firebase.auth.currentUser?.uid ?: run {
        Log.w("MS-FB", "No hay usuario autenticado")
        return
    }
    val data = mapOf("uid" to uid, "when" to System.currentTimeMillis())
    Firebase.firestore.collection("healthchecks").document(uid)
        .set(data)
        .addOnSuccessListener { Log.d("MS-FB", "Ping Firestore PROD OK") }
        .addOnFailureListener { e -> Log.e("MS-FB", "Ping Firestore PROD FAIL", e) }
}


/** Protege las pantallas profesionales, incluso ante navegación directa o un cambio de plan. */
@Composable
private fun PremiumRoute(navController: androidx.navigation.NavController, content: @Composable () -> Unit) {
    val premium by ConfigurationManager.esPremium.collectAsState()
    val ready by ConfigurationManager.esPremiumReady.collectAsState()
    if (!ready) return
    if (premium && !es.nuskysoftware.marketsales.utils.DemoAccess.isDemo()) {
        content()
    } else {
        LaunchedEffect(Unit) {
            es.nuskysoftware.marketsales.utils.DemoAccess.show("premium_required")
            navController.safePopBackStack()
        }
    }
}
