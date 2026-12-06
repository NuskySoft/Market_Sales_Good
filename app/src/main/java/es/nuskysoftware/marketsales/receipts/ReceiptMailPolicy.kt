package es.nuskysoftware.marketsales.receipts

/**
 * Proveedores directos autorizados para la primera versión.
 * Un proveedor antiguo o desconocido nunca puede convertirse implícitamente en otro.
 */
object ReceiptMailPolicy {
    const val GMAIL = "gmail_oauth"
    const val OUTLOOK = "outlook"

    fun supported(provider: String): Boolean = provider == GMAIL || provider == OUTLOOK

    /** La autorización de cada solicitud vincula proveedor y remitente. */
    fun matches(provider: String, sender: String, configuredProvider: String, configuredSender: String): Boolean =
        supported(provider) && provider == configuredProvider &&
            sender.isNotBlank() && sender.equals(configuredSender, ignoreCase = true)
}
