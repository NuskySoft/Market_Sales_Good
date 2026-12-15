package es.nuskysoftware.marketsales.ads

import android.content.Context
import android.os.SystemClock
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Public settings only. Never send Firebase credentials or advertising identifiers. */
internal object FreeAdSettings {
    private const val URL_SETTINGS = "https://marketsalesapp.es/wp-json/market-sales/v1/ads"
    private const val CACHE = "remote_ads_v1"
    const val REFRESH_MS = 300_000L
    private val current = MutableStateFlow(FreeAdPolicy())
    val policy: StateFlow<FreeAdPolicy> = current
    private var nextCheck = 0L

    private fun parse(raw: String): FreeAdPolicy {
        val data = JSONObject(raw)
        require(data.get("schema") == 1)
        return FreeAdPolicy(
            dailyGoal = data.get("daily_goal") as Int,
            intervalMinutes = data.get("interval_minutes") as Int,
            stopAtGoal = data.get("stop_at_goal") as Boolean,
            interstitials = data.get("interstitials") as Boolean,
            banners = data.get("banners") as Boolean
        )
    }

    fun restore(context: Context) {
        val saved = context.getSharedPreferences(CACHE, Context.MODE_PRIVATE).getString("policy", null)
        if (saved != null) runCatching { parse(saved) }.onSuccess { current.value = it }
    }

    /** Called on the main thread while STARTED. Keep the last valid policy on any network error. */
    suspend fun refresh(context: Context): Long {
        val now = SystemClock.elapsedRealtime()
        if (now < nextCheck) return nextCheck - now
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val connection = URL(URL_SETTINGS).openConnection() as HttpsURLConnection
                try {
                    connection.connectTimeout = 4000
                    connection.readTimeout = 4000
                    connection.instanceFollowRedirects = false
                    connection.useCaches = false
                    connection.setRequestProperty("Accept", "application/json")
                    require(connection.responseCode == 200)
                    val raw = connection.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                        val buffer = CharArray(2049)
                        var size = 0
                        while (size < buffer.size) {
                            val n = reader.read(buffer, size, buffer.size - size)
                            if (n < 0) break
                            size += n
                        }
                        require(size in 1..2048)
                        String(buffer, 0, size)
                    }
                    raw to parse(raw)
                } finally {
                    connection.disconnect()
                }
            }.getOrNull()
        }
        if (result != null) {
            current.value = result.second
            context.getSharedPreferences(CACHE, Context.MODE_PRIVATE).edit()
                .putString("policy", result.first).apply()
        }
        val wait = if (result == null) 60_000L else REFRESH_MS
        nextCheck = SystemClock.elapsedRealtime() + wait
        return wait
    }
}
