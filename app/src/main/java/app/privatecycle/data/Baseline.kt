package app.privatecycle.data

import android.content.SharedPreferences
import java.time.LocalDate

/**
 * What the user told us in the intro questions. Used for predictions until real data replaces it:
 * [lastStart] stands in for a logged period, [cycle] and [period] for the averages.
 * Null means "not sure".
 */
data class Baseline(
    val lastStart: LocalDate? = null,
    val cycle: Int? = null,
    val period: Int? = null,
) {
    companion object {
        val CYCLE_RANGE = 15..60
        val PERIOD_RANGE = 1..14
    }
}

/** Stored in the `settings` SharedPreferences, next to the other preferences. */
object BaselinePrefs {
    const val ONBOARDING_DONE = "onboarding_done"
    private const val LAST_START = "estimate_last_start"
    private const val CYCLE = "estimate_cycle"
    private const val PERIOD = "estimate_period"

    fun load(p: SharedPreferences) = Baseline(
        lastStart = p.getString(LAST_START, null)?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
        cycle = p.getInt(CYCLE, 0).takeIf { it in Baseline.CYCLE_RANGE },
        period = p.getInt(PERIOD, 0).takeIf { it in Baseline.PERIOD_RANGE },
    )

    fun save(p: SharedPreferences, b: Baseline) {
        val e = p.edit()
        if (b.lastStart != null) e.putString(LAST_START, b.lastStart.toString()) else e.remove(LAST_START)
        if (b.cycle != null) e.putInt(CYCLE, b.cycle) else e.remove(CYCLE)
        if (b.period != null) e.putInt(PERIOD, b.period) else e.remove(PERIOD)
        e.apply()
    }
}
