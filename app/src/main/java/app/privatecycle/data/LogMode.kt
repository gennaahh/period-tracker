package app.privatecycle.data

/** How period days are logged once a period starts. Stored by name in the `log_mode` setting. */
enum class LogMode(val title: String, val description: String) {
    /** Every day is logged by hand. */
    MANUAL("Manual", "Log each day yourself"),

    /** The next days are logged up to the predicted end, or until "Period ended" is tapped. */
    UNTIL_PREDICTION("Auto until predicted end", "Logged up to the predicted end, or until you end it"),

    /** The next days are logged until "Period ended" is tapped (at most [CycleMath.MAX_AUTO_PERIOD] days). */
    UNTIL_ENDED("Auto until you end it", "Logged each day until you tap \"Period ended\"");

    val isAuto: Boolean get() = this != MANUAL

    companion object {
        fun fromPref(name: String?, legacyAutoLog: Boolean): LogMode =
            entries.firstOrNull { it.name == name } ?: if (legacyAutoLog) UNTIL_PREDICTION else MANUAL
    }
}
