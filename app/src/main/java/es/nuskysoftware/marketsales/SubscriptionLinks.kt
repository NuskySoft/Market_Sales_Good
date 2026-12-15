package es.nuskysoftware.marketsales

/** Fixed at build time. The server verifies the Firebase project and Stripe mode separately. */
internal object SubscriptionLinks {
    private const val SITE = "https://marketsalesapp.es"

    val checkout: String
        get() = if (BuildConfig.DEBUG) "${SITE}/ms-debug/alta/" else "${SITE}/contratar-premium/"

    val portal: String
        get() = if (BuildConfig.DEBUG) "${SITE}/ms-debug/gestion/" else "${SITE}/mi-cuenta/"
}
