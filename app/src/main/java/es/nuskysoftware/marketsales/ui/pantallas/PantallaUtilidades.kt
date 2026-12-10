package es.nuskysoftware.marketsales.ui.pantallas

// Responsabilidad: Menú de acceso a herramientas auxiliares de la aplicación.

import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import es.nuskysoftware.marketsales.R
import es.nuskysoftware.marketsales.ads.AdsBottomBar
import es.nuskysoftware.marketsales.utils.ConfigurationManager
import es.nuskysoftware.marketsales.utils.StringResourceManager
import es.nuskysoftware.marketsales.utils.safePopBackStack

@OptIn(ExperimentalMaterial3Api::class)
@Composable
// Menú de acceso a herramientas auxiliares de la aplicación.
fun PantallaUtilidades(navController: NavController? = null) {
    val currentLanguage = ConfigurationManager.idioma.collectAsState().value
    val esPremium = ConfigurationManager.esPremium.collectAsState().value
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val uid = ConfigurationManager.usuarioLogueado.collectAsState().value
    val debugAllowed = es.nuskysoftware.marketsales.BuildConfig.DEBUG &&
        com.google.firebase.FirebaseApp.getInstance().options.projectId == "market-sales-2168b" &&
        es.nuskysoftware.marketsales.utils.DemoAccess.canSync(uid)
    var confirm by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        StringResourceManager.getString("utilidades", currentLanguage),
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { navController?.safePopBackStack() }) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_arrow_left),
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
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (!esPremium) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Text(
                        text = StringResourceManager.getString("utilidades_premium_msg", currentLanguage),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
            OpcionUtilidad(
                iconRes = R.drawable.ic_money,
                title = StringResourceManager.getString("saldos_pendientes", currentLanguage),
                enabled = esPremium
            ) {
                navController?.navigate("saldos_pendientes")
            }
            OpcionUtilidad(
                iconRes = R.drawable.ic_account,
                title = StringResourceManager.getString("datos_empresa", currentLanguage),
                enabled = esPremium
            ) {
                navController?.navigate("datos_empresa")
            }
            if (esPremium) {
                es.nuskysoftware.marketsales.ui.recibos.CompanyMissingNotice()
                OpcionUtilidad(R.drawable.ic_account, if (currentLanguage == "en") "Mail settings" else "Configuración de correo") { navController?.navigate("recibo_correo") }
            }
            es.nuskysoftware.marketsales.ui.recibos.MailQueueEntry { navController?.navigate("recibo_envios") }
            if (debugAllowed) {
                Button(onClick = { confirm = true }, enabled = !busy,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth()) {
                    Text(if (busy) "Reiniciando datos…" else "Reiniciar datos de prueba (DEBUG)")
                }
                message?.let { Text(it) }
            }
        }
    }
    if (confirm && debugAllowed) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Reiniciar datos de prueba") },
            text = { Text("Se eliminarán los datos de negocio de la cuenta actual en Room y Firebase DEBUG. Se conservará el usuario y su plan. Esta operación es irreversible.") },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancelar") } },
            confirmButton = { TextButton(onClick = {
                confirm = false
                val owner = uid
                if (owner != null) {
                    busy = true
                    scope.launch {
                        try {
                            es.nuskysoftware.marketsales.data.repository.SyncEngine(context).resetDebugData(owner)
                            message = "Datos de prueba eliminados."
                        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                        catch (e: Exception) {
                            val code = (e as? com.google.firebase.firestore.FirebaseFirestoreException)?.code?.name ?: e.javaClass.simpleName
                            android.util.Log.w("MarketSalesReset", "Reset failed: "+code)
                            message = "Reinicio no confirmado: $code. Si quedó pendiente se reintentará."
                        }
                        finally { busy = false }
                    }
                }
            }) { Text("Borrar datos") } }
        )
    }
    AdsBottomBar()
}

@Composable
//private fun OpcionUtilidad(iconRes: Int, title: String, onClick: () -> Unit) {
private fun OpcionUtilidad(
    iconRes: Int,
    title: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
//            .clickable { onClick() },
            .alpha(if (enabled) 1f else 0.5f)
            .clickable(enabled = enabled) { onClick() },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = title,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
        }
    }
}