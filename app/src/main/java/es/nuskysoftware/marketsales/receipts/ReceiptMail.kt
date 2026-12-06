package es.nuskysoftware.marketsales.receipts

import android.util.Base64
import es.nuskysoftware.marketsales.BuildConfig
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import javax.mail.internet.InternetAddress

/** Resultado de transporte: solo se repite automáticamente un fallo inequívocamente anterior a la aceptación. */
class MailFailure(val state:String, message:String): Exception(message)

/** Valida direcciones y selecciona Gmail API o Microsoft Graph, directamente desde el dispositivo. */
object ReceiptMail {
    fun validAddress(value:String):Boolean = runCatching {
        val a=InternetAddress(value,true); a.validate()
        a.address==value && value.contains("@") && !value.contains('\n') && !value.contains('\r')
    }.getOrDefault(false)

    /** Solo Gmail API y Microsoft Graph. No hay transporte alternativo ni fallback SMTP. */
    suspend fun send(config:MailConfig, recipient:String, file:File?, settings:ReceiptSettings, english:Boolean=false, persistRefresh:Boolean=true):MailConfig {
        if(!config.usable)throw MailFailure("ERROR","Conecta Gmail u Outlook/Hotmail en Configuración de correo.")
        require(validAddress(recipient) && validAddress(config.address))
        // La confirmación de configuración sin PDF se dirige solo a la cuenta propia.
        require(file!=null || recipient.equals(config.address,true))
        require(config.name.none { it=='\r' || it=='\n' })
        if(!settings.activeOwner() || (persistRefresh && settings.mail()!=config))
            throw MailFailure("ERROR","La sesión o configuración de correo cambió. Revisa la solicitud.")
        return when(config.provider){
            ReceiptMailPolicy.GMAIL -> GmailMail.send(settings,config,recipient,file,english,persistRefresh)
            ReceiptMailPolicy.OUTLOOK -> MicrosoftMail.send(config,recipient,file,settings,english,persistRefresh)
            else -> throw MailFailure("ERROR","Proveedor de correo no disponible.")
        }
    }
}

/** Cliente público Microsoft: autorización en navegador, sin contraseña ni secreto de aplicación. */
object MicrosoftMail {
    private const val BASE="https://login.microsoftonline.com/consumers/oauth2/v2.0/"
    private const val SCOPES="https://graph.microsoft.com/Mail.Send https://graph.microsoft.com/User.Read offline_access"
    val available get()=BuildConfig.MS_MAIL_CLIENT_ID.isNotBlank()
    data class DeviceCode(val code:String,val device:String,val url:String,val seconds:Int,val interval:Int)
    data class Reply(val status:Int,val body:JSONObject)

    private fun request(url:String,method:String,body:String?=null,token:String?=null,json:Boolean=false):Reply {
        val connection=URL(url).openConnection() as HttpURLConnection
        try {
            connection.instanceFollowRedirects=false
            connection.requestMethod=method; connection.connectTimeout=15000;connection.readTimeout=30000
            token?.let { connection.setRequestProperty("Authorization","Bearer "+it) }
            if(body!=null) {
                connection.doOutput=true
                connection.setRequestProperty("Content-Type",if(json) "application/json" else "application/x-www-form-urlencoded")
                connection.outputStream.use{it.write(body.toByteArray(Charsets.UTF_8))}
            }
            val status=connection.responseCode
            val text=(if(status>=400) connection.errorStream else connection.inputStream)?.bufferedReader()?.use{it.readText()}.orEmpty()
            return Reply(status,runCatching{JSONObject(text)}.getOrDefault(JSONObject()))
        } finally { connection.disconnect() }
    }
    /** Solo códigos técnicos permitidos; nunca cuerpos OAuth, tokens ni datos de cuenta. */
    class AuthorizationFailure(val diagnostic:String, val dnsFailure:Boolean=false): Exception(diagnostic)
    private fun failure(phase:String,r:Reply):Nothing {
        val raw=r.body.optString("error")
        val oauth=raw.takeIf { it.matches(Regex("[a-z_]{1,48}")) } ?: "unknown"
        val aad=Regex("AADSTS[0-9]{4,10}").find(r.body.optString("error_description"))?.value
        throw AuthorizationFailure(listOfNotNull(phase,"HTTP ${r.status}",oauth,aad).joinToString(" / "))
    }
    /** Identifica fase y servidor fijo sin revelar URL completa, códigos ni credenciales. */
    private fun authRequest(phase:String,url:String,method:String,body:String?=null,token:String?=null):Reply {
        return try { request(url,method,body,token) }
        catch(e:java.io.IOException) {
            throw AuthorizationFailure(phase+" / "+URL(url).host+" / "+e.javaClass.simpleName, e is java.net.UnknownHostException)
        }
    }
    private fun form(vararg fields:Pair<String,String>)=fields.joinToString("&"){URLEncoder.encode(it.first,"UTF-8")+"="+URLEncoder.encode(it.second,"UTF-8")}
    fun begin():DeviceCode {
        check(available){"Outlook pendiente de registrar en Microsoft"}
        val r=authRequest("devicecode",BASE+"devicecode","POST",form("client_id" to BuildConfig.MS_MAIL_CLIENT_ID,"scope" to SCOPES))
        if(r.status!=200) failure("devicecode",r)
        // Abrir exactamente la URI de verificación devuelta para esta solicitud.
        val verificationUri=runCatching { java.net.URI(r.body.getString("verification_uri")) }.getOrNull()
        if(verificationUri==null || !verificationUri.scheme.equals("https",true) ||
            verificationUri.userInfo!=null || verificationUri.port !in listOf(-1,443) ||
            verificationUri.host?.lowercase(java.util.Locale.ROOT) !in setOf("microsoft.com","www.microsoft.com","login.microsoftonline.com","login.live.com","aka.ms"))
            throw AuthorizationFailure("devicecode / invalid_verification_uri")
        return DeviceCode(r.body.getString("user_code"),r.body.getString("device_code"),verificationUri.toString(),r.body.getInt("expires_in"),r.body.optInt("interval",5))
    }
    /** Espera únicamente durante la sesión explícita de autorización, respetando el intervalo del proveedor. */
    suspend fun authorize(code:DeviceCode):MailConfig {
        // El reloj monotónico evita que los cambios de hora prolonguen la autorización.
        val end=android.os.SystemClock.elapsedRealtime()+code.seconds*1000L
        var interval=code.interval.coerceAtLeast(5).toLong()
        var dnsBackoff=interval
        var lastDns:AuthorizationFailure?=null
        while(android.os.SystemClock.elapsedRealtime()<end) {
            val remaining=end-android.os.SystemClock.elapsedRealtime()
            if(remaining<=0) break
            delay(minOf(maxOf(interval,dnsBackoff)*1000L,remaining))
            if(android.os.SystemClock.elapsedRealtime()>=end) break
            // Un fallo DNS previo a la conexión no consume el código de dispositivo.
            // No reintentar otros errores de transporte que podrían haber consumido el código.
            val r=try {
                authRequest("token",BASE+"token","POST",form("client_id" to BuildConfig.MS_MAIL_CLIENT_ID,"grant_type" to "urn:ietf:params:oauth:grant-type:device_code","device_code" to code.device))
            } catch(e:AuthorizationFailure) {
                if(!e.dnsFailure) throw e
                lastDns=e
                dnsBackoff=maxOf(interval,minOf(dnsBackoff*2,60L))
                continue
            }
            lastDns=null
            dnsBackoff=interval
            if(r.status==200) {
                val me=authRequest("profile","https://graph.microsoft.com/v1.0/me","GET",token=r.body.getString("access_token"))
                if(me.status!=200) failure("profile",me)
                val address=me.body.optString("mail").ifBlank { me.body.getString("userPrincipalName") }
                check(ReceiptMail.validAddress(address))
                return MailConfig("outlook",me.body.optString("displayName"),address,"",0,"",address,r.body.getString("refresh_token"))
            }
            when(r.body.optString("error")){"authorization_pending"->Unit;"slow_down"->interval+=5;else->failure("token",r)}
        }
        throw AuthorizationFailure(lastDns?.let { it.diagnostic+" / expired_token" } ?: "token / expired_token")
    }
    fun send(config:MailConfig,recipient:String,file:File?,settings:ReceiptSettings,english:Boolean,persistRefresh:Boolean):MailConfig {
        val r=try { request(BASE+"token","POST",form("client_id" to BuildConfig.MS_MAIL_CLIENT_ID,"grant_type" to "refresh_token","refresh_token" to config.secret,"scope" to SCOPES)) }
        catch(e:Exception){throw MailFailure("PENDING","Conexión Microsoft no disponible")}
        if(r.status==429 || r.status>=500) throw MailFailure("PENDING","Microsoft temporalmente no disponible")
        if(r.status!=200) throw MailFailure("ERROR","Vuelve a autorizar Outlook")
        val updated=r.body.optString("refresh_token")
        val refreshed=if(updated.isNotBlank()) config.copy(secret=updated) else config
        if(persistRefresh && refreshed!=config && settings.mail()==config) settings.save(refreshed)
        val token=r.body.getString("access_token")
        val message=JSONObject().put("subject",ReceiptMailText.subject(file!=null,english))
            .put("body",JSONObject().put("contentType","Text").put("content",ReceiptMailText.body(file!=null,english)))
            .put("toRecipients",JSONArray().put(JSONObject().put("emailAddress",JSONObject().put("address",recipient))))
        if(file!=null) {
            if(file.length()>2_500_000L) throw MailFailure("ERROR","PDF demasiado grande para el envío directo de Outlook")
            message.put("attachments",JSONArray().put(JSONObject().put("@odata.type","#microsoft.graph.fileAttachment")
                .put("name","recibo.pdf").put("contentType","application/pdf").put("contentBytes",Base64.encodeToString(file.readBytes(),Base64.NO_WRAP))))
        }
        val result=try{request("https://graph.microsoft.com/v1.0/me/sendMail","POST",JSONObject().put("message",message).toString(),token,true)}
        catch(e:Exception){throw MailFailure("UNCERTAIN","No se pudo confirmar la aceptación por Microsoft")}
        when(result.status){
            202->return refreshed
            429->throw MailFailure("PENDING","Límite temporal de Microsoft")
            400,401,403,413->throw MailFailure("ERROR","Microsoft rechazó la solicitud")
            else->throw MailFailure("UNCERTAIN","No se pudo confirmar la aceptación por Microsoft")
        }
    }
}
