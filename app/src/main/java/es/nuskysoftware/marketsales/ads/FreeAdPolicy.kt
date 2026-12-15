package es.nuskysoftware.marketsales.ads

/** Local calendar day per installation. The interval also applies across midnight. */
internal data class FreeAdPolicy(
    val dailyGoal: Int = 10,
    val intervalMinutes: Int = 10,
    val stopAtGoal: Boolean = false,
    val interstitials: Boolean = true,
    val banners: Boolean = true
) {
    init {
        require(dailyGoal in 1..144 && intervalMinutes in 10..1440)
    }

    fun canShow(count: Int, last: Long, now: Long): Boolean =
        interstitials && (!stopAtGoal || count < dailyGoal) &&
            (last == 0L || now - last >= intervalMinutes * 60_000L)

    fun shouldLoad(count: Int, requested: Boolean): Boolean =
        interstitials && (count < dailyGoal || (!stopAtGoal && requested))
}
