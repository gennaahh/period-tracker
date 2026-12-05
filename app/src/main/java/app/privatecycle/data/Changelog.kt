package app.privatecycle.data

import android.content.SharedPreferences
import java.time.LocalDate

data class Release(val version: String, val date: LocalDate, val changes: List<String>)

/**
 * What changed in each version, newest first. Shown once after an update and from
 * Settings → About → What's new. Add an entry for every release: a unit test checks that the
 * first one matches the app's versionName.
 */
object Changelog {
    val releases = listOf(
        Release(
            "1.13", LocalDate.of(2026, 12, 5), listOf(
                "Choose how period days are logged in Settings → Logging: manually, automatically up to the predicted end, or automatically until you tap \"Period ended\".",
            )
        ),
        Release(
            "1.12", LocalDate.of(2026, 12, 5), listOf(
                "Once a period day is logged, the next days are logged for you up to the predicted end. Tap \"Period ended\" to stop earlier. Prefer logging every day yourself? Turn it off in Settings → Logging.",
                "What's new: this list, shown after each update and in Settings → About.",
            )
        ),
        Release("1.11", LocalDate.of(2026, 12, 3), listOf("Each reminder arrives at most once a day.")),
        Release("1.10", LocalDate.of(2026, 12, 3), listOf("The test notification shows when the daily reminder check last ran.")),
        Release("1.9", LocalDate.of(2026, 12, 3), listOf("Reminders arrive on time without changing battery settings.")),
        Release("1.8", LocalDate.of(2026, 12, 3), listOf("Privacy policy link in Settings → About → Private by design.")),
        Release("1.7", LocalDate.of(2026, 12, 3), listOf("Version and Share open the website, where updates are downloaded.")),
        Release(
            "1.6", LocalDate.of(2026, 12, 3), listOf(
                "A short intro asks about your usual cycle, so predictions work before anything is logged.",
                "The calendar keeps showing the predicted rest of a period under way.",
            )
        ),
        Release("1.5", LocalDate.of(2026, 12, 3), listOf("App version in Settings → About.")),
        Release(
            "1.4", LocalDate.of(2026, 12, 3), listOf(
                "Screenshot blocking can be turned off in Settings → Privacy. The app always stays hidden in recent apps.",
                "Tap the period reminder to choose how many days before it comes.",
            )
        ),
        Release(
            "1.3", LocalDate.of(2026, 12, 3), listOf(
                "Reminders: period, fertile window, daily log and backup.",
                "A more compact day log with icons.",
                "Accent colours tuned for light and dark.",
                "The period button sits on the right, nearest your thumb.",
                "Fixed a crash when rotating the phone. The app now stays in portrait.",
            )
        ),
        Release("1.2", LocalDate.of(2026, 12, 3), listOf("New icons.", "Quick actions moved below the calendar.")),
        Release(
            "1.1", LocalDate.of(2026, 12, 3), listOf(
                "First release: calendar with predictions, day log, history and encrypted backups.",
            )
        ),
    )

    private const val KEY_SEEN = "changelog_seen"

    /**
     * True when the app was updated since the changelog was last seen. A fresh install
     * ([freshInstall]: no data and the intro not done) doesn't show it, it just records the version.
     */
    fun shouldShow(prefs: SharedPreferences, versionCode: Int, freshInstall: Boolean): Boolean {
        val seen = prefs.getInt(KEY_SEEN, 0)
        if (seen == 0 && freshInstall) {
            markSeen(prefs, versionCode)
            return false
        }
        return seen < versionCode
    }

    fun markSeen(prefs: SharedPreferences, versionCode: Int) {
        prefs.edit().putInt(KEY_SEEN, versionCode).apply()
    }
}
