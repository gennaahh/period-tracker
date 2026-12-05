package app.privatecycle.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.privatecycle.data.BackupCrypto
import app.privatecycle.data.Baseline
import app.privatecycle.data.BaselinePrefs
import app.privatecycle.data.BackupException
import app.privatecycle.BuildConfig
import app.privatecycle.data.Changelog
import app.privatecycle.data.Codec
import app.privatecycle.data.CycleMath
import app.privatecycle.data.DayEntry
import app.privatecycle.data.FlowLevel
import app.privatecycle.data.LogMode
import app.privatecycle.data.ReminderSettings
import app.privatecycle.data.Reminders
import app.privatecycle.reminders.ReminderPrefs
import app.privatecycle.reminders.ReminderScheduler
import app.privatecycle.data.Store
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.temporal.ChronoUnit

class CycleViewModel(app: Application) : AndroidViewModel(app) {
    private val store = Store(app)
    private val prefs = app.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var entries by mutableStateOf<Map<LocalDate, DayEntry>>(emptyMap())
        private set
    var loaded by mutableStateOf(false)
        private set
    var loadError by mutableStateOf<String?>(null)
        private set
    var saveError by mutableStateOf<String?>(null)
        private set
    var lastBackup by mutableStateOf(
        prefs.getString(KEY_LAST_BACKUP, null)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    )
        private set

    var appearance by mutableStateOf(
        Appearance(
            mode = enumPref(KEY_THEME, ThemeMode.SYSTEM),
            pureBlack = prefs.getBoolean(KEY_PURE_BLACK, false),
            accent = Accent.fromPref(prefs.getString(KEY_ACCENT, null)),
        )
    )
        private set

    var reminders by mutableStateOf(ReminderPrefs.load(prefs))
        private set

    /** The user's answers to the intro questions, used for predictions until there's logged data. */
    var baseline by mutableStateOf(BaselinePrefs.load(prefs))
        private set

    private var onboardingDone by mutableStateOf(prefs.getBoolean(BaselinePrefs.ONBOARDING_DONE, false))

    /** The intro is shown once, on a fresh install (or after deleting all data). */
    val showOnboarding: Boolean
        get() = loaded && !onboardingDone && entries.isEmpty()

    /** Saves the intro answers; null when the intro was skipped. */
    fun finishOnboarding(answers: Baseline?) {
        answers?.let(::updateBaseline)
        onboardingDone = true
        prefs.edit().putBoolean(BaselinePrefs.ONBOARDING_DONE, true).apply()
    }

    /** Shown once after the app was updated, until dismissed. */
    var showChangelog by mutableStateOf(false)
        private set

    fun dismissChangelog() {
        showChangelog = false
        Changelog.markSeen(prefs, BuildConfig.VERSION_CODE)
    }

    fun updateBaseline(b: Baseline) {
        baseline = b
        BaselinePrefs.save(prefs, b)
    }

    /** True when there is data but no backup in the last 30 days. */
    val backupOverdue: Boolean
        get() = entries.isNotEmpty() &&
            (lastBackup?.let { ChronoUnit.DAYS.between(it, LocalDate.now()) >= Reminders.BACKUP_OVERDUE_DAYS } ?: true)

    fun updateReminders(r: ReminderSettings) {
        reminders = r
        ReminderPrefs.save(prefs, r)
        ReminderScheduler.schedule(getApplication())
    }

    /** Blocks screenshots, screen recording and screen sharing (FLAG_SECURE). On unless the user turns it off. */
    var blockScreenshots by mutableStateOf(prefs.getBoolean(KEY_BLOCK_SCREENSHOTS, true))
        private set

    fun updateBlockScreenshots(block: Boolean) {
        blockScreenshots = block
        prefs.edit().putBoolean(KEY_BLOCK_SCREENSHOTS, block).apply()
    }

    /**
     * How period days are logged (see [LogMode]). Auto until the predicted end is the default.
     * Older versions stored only `auto_log_period`, which maps to Manual or that default.
     */
    var logMode by mutableStateOf(
        LogMode.fromPref(prefs.getString(KEY_LOG_MODE, null), prefs.getBoolean(KEY_AUTO_LOG_PERIOD, true))
    )
        private set

    /** The last day of a period the user marked as ended (see [CycleMath.autoLogDays]). */
    var periodEndedOn by mutableStateOf(
        prefs.getString(KEY_PERIOD_ENDED_ON, null)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    )
        private set

    fun updateLogMode(mode: LogMode) {
        logMode = mode
        prefs.edit().putString(KEY_LOG_MODE, mode.name).putBoolean(KEY_AUTO_LOG_PERIOD, mode.isAuto).apply()
        autoLog()
    }

    private fun markPeriodEnded(date: LocalDate?) {
        periodEndedOn = date
        prefs.edit().apply { if (date != null) putString(KEY_PERIOD_ENDED_ON, date.toString()) else remove(KEY_PERIOD_ENDED_ON) }.apply()
    }

    /** Logs the days of a period under way up to today. Runs on open, on resume and after every change. */
    fun autoLog(today: LocalDate = LocalDate.now()) {
        if (!loaded || !logMode.isAuto) return
        val days = CycleMath.autoLogDays(
            entries.values, today, baseline, periodEndedOn, untilEnded = logMode == LogMode.UNTIL_ENDED,
        )
        if (days.isEmpty()) return
        // Carry on with the flow of the last logged day; the user can change it.
        val flow = entries[days.first().minusDays(1)]?.flow?.takeIf { it.isPeriod } ?: FlowLevel.MEDIUM
        entries = entries + days.associateWith { d -> (entries[d] ?: DayEntry(d)).copy(flow = flow) }
        persist()
    }

    /** "Period ended": [lastDay] is today or yesterday. A today that isn't a period day is cleared. */
    fun endPeriod(lastDay: LocalDate, today: LocalDate = LocalDate.now()) {
        if (lastDay.isBefore(today)) {
            entries[today]?.takeIf { it.flow.isPeriod }?.let { upsert(it.copy(flow = FlowLevel.NONE)) }
        }
        markPeriodEnded(lastDay)
    }

    fun updateAppearance(a: Appearance) {
        appearance = a
        prefs.edit()
            .putString(KEY_THEME, a.mode.name)
            .putBoolean(KEY_PURE_BLACK, a.pureBlack)
            .putString(KEY_ACCENT, a.accent.name)
            .apply()
    }

    private inline fun <reified T : Enum<T>> enumPref(key: String, default: T): T =
        prefs.getString(key, null)?.let { name -> enumValues<T>().firstOrNull { it.name == name } } ?: default

    /** Latest snapshot to write; StateFlow conflates, so the newest state always wins. */
    private val pendingSave = MutableStateFlow<List<DayEntry>?>(null)

    init {
        // Re-arm on every start: alarms are dropped if the app is force-stopped.
        ReminderScheduler.schedule(app)
        ReminderScheduler.catchUp(app)
        viewModelScope.launch {
            try {
                entries = withContext(Dispatchers.IO) { store.load() }.associateBy { it.date }
                loaded = true
                showChangelog = Changelog.shouldShow(
                    prefs, BuildConfig.VERSION_CODE, freshInstall = entries.isEmpty() && !onboardingDone,
                )
                autoLog()
            } catch (e: Exception) {
                // Never continue (and overwrite) if the data file can't be read.
                loadError = e.message ?: e.javaClass.simpleName
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            pendingSave.filterNotNull().collect { snapshot ->
                saveError = try {
                    store.save(snapshot); null
                } catch (e: Exception) {
                    e.message ?: "Could not save"
                }
            }
        }
    }

    fun upsert(entry: DayEntry) {
        val wasPeriod = entries[entry.date]?.flow?.isPeriod == true
        entries = if (entry.isEmpty) entries - entry.date else entries + (entry.date to entry)
        // Clearing the day after the last logged period day means the period ended the day before,
        // so auto-log mustn't add the day back.
        if (logMode.isAuto && wasPeriod && !entry.flow.isPeriod) {
            CycleMath.periods(entries.values).lastOrNull()
                ?.takeIf { it.end.plusDays(1) == entry.date }
                ?.let { markPeriodEnded(it.end) }
        }
        persist()
        autoLog()
    }

    fun markPeriodDay(date: LocalDate) {
        val existing = entries[date] ?: DayEntry(date)
        if (!existing.flow.isPeriod) upsert(existing.copy(flow = FlowLevel.MEDIUM))
    }

    fun replaceAll(list: List<DayEntry>) {
        entries = list.filterNot { it.isEmpty }.associateBy { it.date }
        persist()
        autoLog()
    }

    fun deleteAll() {
        replaceAll(emptyList())
        // The intro answers are data about the user's cycle too. Clear them, and show the intro
        // again the next time the app opens, as on a fresh install.
        updateBaseline(Baseline())
        markPeriodEnded(null)
        prefs.edit().remove(BaselinePrefs.ONBOARDING_DONE).apply()
    }

    private fun persist() {
        if (!loaded) return
        pendingSave.value = entries.values.toList()
    }

    /** Encrypts all data with [passphrase] and writes it to [uri]. Returns number of days saved. */
    suspend fun exportBackup(uri: Uri, passphrase: String): Result<Int> = runCatching {
        val snapshot = entries.values.toList()
        val blob = withContext(Dispatchers.Default) {
            BackupCrypto.encrypt(Codec.encode(snapshot).toByteArray(Charsets.UTF_8), passphrase.toCharArray())
        }
        withContext(Dispatchers.IO) {
            val out = getApplication<Application>().contentResolver.openOutputStream(uri, "w")
                ?: throw BackupException("Couldn't open the file for writing.")
            out.use { it.write(blob) }
        }
        val today = LocalDate.now()
        prefs.edit().putString(KEY_LAST_BACKUP, today.toString()).apply()
        lastBackup = today
        snapshot.size
    }

    /** Reads and decrypts a backup. Does not change anything until [replaceAll] is called. */
    suspend fun readBackup(uri: Uri, passphrase: String): Result<List<DayEntry>> = runCatching {
        val bytes = withContext(Dispatchers.IO) {
            val input = getApplication<Application>().contentResolver.openInputStream(uri)
                ?: throw BackupException("Couldn't open the file.")
            input.use { it.readBytes() }
        }
        if (bytes.size > MAX_BACKUP_BYTES) throw BackupException("This file isn't a Cycle backup.")
        withContext(Dispatchers.Default) {
            val plain = BackupCrypto.decrypt(bytes, passphrase.toCharArray())
            try {
                Codec.decode(plain.toString(Charsets.UTF_8))
            } catch (e: Exception) {
                throw BackupException("The backup was unlocked but its contents couldn't be read.")
            }
        }
    }

    private companion object {
        const val KEY_LAST_BACKUP = "last_backup"
        const val KEY_THEME = "theme_mode"
        const val KEY_PURE_BLACK = "pure_black"
        const val KEY_ACCENT = "accent"
        const val KEY_BLOCK_SCREENSHOTS = "block_screenshots"
        const val KEY_AUTO_LOG_PERIOD = "auto_log_period"
        const val KEY_LOG_MODE = "log_mode"
        const val KEY_PERIOD_ENDED_ON = "period_ended_on"
        const val MAX_BACKUP_BYTES = 50 * 1024 * 1024
    }
}
