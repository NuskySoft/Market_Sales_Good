package es.nuskysoftware.marketsales.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Base64
import androidx.compose.material3.*
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import es.nuskysoftware.marketsales.BuildConfig
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.File
import java.net.URL
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import javax.net.ssl.HttpsURLConnection

// Clave pública de publicación fijada en el cliente, obtenida de Market Sales Connect.
// No es la clave privada ni el certificado de firma Android.
private const val PUBLIC_KEY = "MIIBojANBgkqhkiG9w0BAQEFAAOCAY8AMIIBigKCAYEA7MXLjxd7lEPYaIgwdsdhU9PYPsdiogNZv4dYAGzdP9ylNEAH1ducqALlkynJZ/QLVo5BwcsQMTYjSge57UYr4l6j2S33c3+sz632kMi8hywyjQMC4c6RxJnsLJG5u0ghpE4+3obxXuDxNvP4xPHQ8HKS5r6ef4KTyt4nZP1VAmyDwRutpaudRwOmzBhJU7ErfbTB0lr7dnpHvq2qHYveilyFDiVP5uwD9UFfXpe4lsBqhTX5TJSkBztaT6nnacK3zTthCGD/Uv1dte5wTwl6BuJlvbSrqBs+IAA87N6N3vBp1F6I52nMp8mkowWl4fdc40xaAwaf5Sy3u1MpPJfHb4G8+4IY14Zu7VqUbZL7MEZ7MyiB8Wurv6i7Xeh8GY9ZIhoqaniOvn6pyJLep2aNOkQ0rKSmsZZM4McGko2bCHwgg2gbU8H5+IJxHgbzPud+Lm1XUh6p/Hv19fcPbil8wBhAYNxtqAcWFzrg94V/rz8dV5XrmWc05jIAR0Yeu5KXAgMBAAE="
private const val HOST = "marketsalesapp.es"
private const val MAX_APK = 536870912L
private const val CHECK_URL = "https://marketsalesapp.es/wp-json/market-sales/v1/update"
private data class Release(val code: Int, val name: String, val size: Long, val hash: String, val signer: String, val url: String)

// No seguir redirecciones ni permitir otro origen, credenciales o fragmentos.
private fun official(url: String): URL = URL(url).also {
    require(it.protocol == "https" && it.host.equals(HOST, true) &&
        (it.port == -1 || it.port == 443) && it.userInfo == null && it.ref == null)
}
private fun connection(url: String): HttpsURLConnection =
    (official(url).openConnection() as HttpsURLConnection).apply {
        instanceFollowRedirects = false
        connectTimeout = 10000
        readTimeout = 20000
        useCaches = false
        setRequestProperty("Accept-Encoding", "identity")
    }

private fun digest(bytes: ByteArray): String = bytes.joinToString("") { "%02x".format(it.toInt() and 255) }
private fun sha(bytes: ByteArray) = digest(MessageDigest.getInstance("SHA-256").digest(bytes))
private fun validHash(value: String) = value.matches(Regex("[0-9a-f]{64}"))

// La firma del manifiesto se comprueba sobre el texto original, no sobre campos reserializados.
private fun parse(response: JSONObject): Release? {
    if (response.getInt("schema") != 1 || response.getString("channel") != "stable" ||
        response.getString("package_name") != BuildConfig.APPLICATION_ID ||
        response.getString("status") != "available" || !response.getBoolean("update_available")) return null
    val envelope = response.getJSONObject("release")
    val raw = envelope.getString("manifest_json")
    require(raw.toByteArray(Charsets.UTF_8).size <= 32768)
    val key = KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(Base64.decode(PUBLIC_KEY, Base64.DEFAULT)))
    val verifier = Signature.getInstance("SHA256withRSA")
    verifier.initVerify(key)
    verifier.update(raw.toByteArray(Charsets.UTF_8))
    require(verifier.verify(Base64.decode(envelope.getString("manifest_signature"), Base64.DEFAULT)))
    val m = JSONObject(raw)
    require(m.getInt("schema") == 1 && m.getString("package_name") == BuildConfig.APPLICATION_ID)
    val code = m.getInt("version_code")
    if (code <= BuildConfig.VERSION_CODE || m.getInt("min_sdk") > Build.VERSION.SDK_INT) return null
    val size = m.getLong("size_bytes")
    val hash = m.getString("sha256")
    val signer = m.getString("signer_sha256")
    val url = envelope.getString("download_url")
    official(url)
    require(size in 1..MAX_APK && validHash(hash) && validHash(signer))
    return Release(code, m.getString("version_name"), size, hash, signer, url)
}

// Consulta limitada y no bloqueante; una incidencia de red nunca impide usar la aplicación.
private suspend fun check(): Release? = withContext(Dispatchers.IO) {
    val c = connection("$CHECK_URL?version_code=${BuildConfig.VERSION_CODE}")
    try {
        require(c.responseCode == 200)
        val data = c.inputStream.use { input ->
            val out = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(4096)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                require(out.size() + n <= 131072)
                out.write(buffer, 0, n)
            }
            out.toByteArray()
        }
        parse(JSONObject(String(data, Charsets.UTF_8)))
    } finally { c.disconnect() }
}

@Suppress("DEPRECATION")
private fun signerSet(context: Context, apk: File?): Set<String> {
    val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
    val pm = context.packageManager
    val info = if (apk == null) pm.getPackageInfo(context.packageName, flags)
        else requireNotNull(pm.getPackageArchiveInfo(apk.absolutePath, flags))
    require(info.packageName == context.packageName)
    val signatures = if (Build.VERSION.SDK_INT >= 28) info.signingInfo?.apkContentsSigners else info.signatures
    return requireNotNull(signatures).map { sha(it.toByteArray()) }.toSet()
}

// Descarga privada con límite, cancelación, SHA-256, paquete, código y certificado actual.
@Suppress("DEPRECATION")
private suspend fun download(context: Context, release: Release): File = withContext(Dispatchers.IO) {
    require(signerSet(context, null) == setOf(release.signer))
    val folder = File(context.cacheDir, "updates").apply { mkdirs() }
    require(folder.usableSpace > release.size + 10485760L)
    val file = File(folder, "market-sales-${release.code}.apk")
    val c = connection(release.url)
    try {
        require(c.responseCode == 200)
        val md = MessageDigest.getInstance("SHA-256")
        var count = 0L
        c.inputStream.use { input -> file.outputStream().use { output ->
            val buffer = ByteArray(65536)
            while (true) {
                ensureActive()
                val n = input.read(buffer)
                if (n < 0) break
                count += n
                require(count <= release.size)
                md.update(buffer, 0, n)
                output.write(buffer, 0, n)
            }
        } }
        require(count == release.size && digest(md.digest()) == release.hash)
        val info = requireNotNull(context.packageManager.getPackageArchiveInfo(file.absolutePath, 0))
        val code = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
        require(info.packageName == context.packageName && code == release.code.toLong())
        require(signerSet(context, file) == setOf(release.signer))
        file
    } catch (e: Exception) {
        file.delete()
        throw e
    } finally { c.disconnect() }
}

// Solo se compone en el calendario; no muestra avisos ni instala durante ventas o arqueos.
// La instalación es siempre una acción explícita y Android conserva la última comprobación de firma.
@Composable
fun WebUpdateNotice(safe: Boolean) {
    if (BuildConfig.DEBUG || BuildConfig.MS_PLAY || !safe) return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var release by remember { mutableStateOf<Release?>(null) }
    var ready by remember { mutableStateOf<File?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var hidden by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        // Durante sesiones largas se vuelve a consultar sin hacer peticiones por cada recomposición.
        while (isActive) {
            try { val next = check(); if (!busy && next?.code != release?.code) { ready = null; hidden = false; release = next } }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { /* Uso offline normal. */ }
            delay(6 * 60 * 60 * 1000L)
        }
    }
    val available = release ?: return
    if (hidden) return
    Column {
        Text("Market Sales ${available.name} disponible")
        if (message.isNotEmpty()) Text(message)
        if (busy) LinearProgressIndicator()
        else if (ready != null) {
            TextButton(onClick = {
                try {
                    if (!context.packageManager.canRequestPackageInstalls()) {
                        context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")))
                        message = "Autoriza la instalación desde Market Sales y vuelve a pulsar Instalar."
                    } else {
                        val verifiedFile = requireNotNull(ready)
                        require(verifiedFile.isFile && verifiedFile.length() == available.size)
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", verifiedFile)
                        context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                    }
                } catch (_: Exception) { ready = null; message = "No se pudo abrir el instalador. Reintenta la descarga o utiliza la web oficial." }
            }) { Text("Instalar actualización") }
        } else TextButton(onClick = {
            busy = true
            message = ""
            scope.launch {
                try { ready = download(context, available); message = "APK verificada. Instala cuando hayas terminado de trabajar." }
                catch (e: CancellationException) { throw e }
                catch (_: Exception) { message = "No se pudo verificar la actualización. Reintenta más tarde." }
                finally { busy = false }
            }
        }) { Text("Descargar actualización") }
        if (!busy) TextButton(onClick = { hidden = true }) { Text("Más tarde") }
    }
}
