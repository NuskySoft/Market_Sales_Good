package es.nuskysoftware.marketsales

/** Fixed at build time. The server verifies the Firebase project and Stripe mode separately. */
internal object SubscriptionLinks {
    val webEnabled: Boolean get() = !BuildConfig.MS_PLAY

    private const val SITE = "https://marketsalesapp.es"

    val checkout: String
        get() {
            check(webEnabled) { "Web subscription links are unavailable on Play" }
            return if (BuildConfig.DEBUG) "${SITE}/ms-debug/alta/" else "${SITE}/contratar-premium/"
        }

    val portal: String
        get() {
            check(webEnabled) { "Web subscription links are unavailable on Play" }
            return if (BuildConfig.DEBUG) "${SITE}/ms-debug/gestion/" else "${SITE}/mi-cuenta/"
        }
}
