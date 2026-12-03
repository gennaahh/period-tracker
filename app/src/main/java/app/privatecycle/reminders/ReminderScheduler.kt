package app.privatecycle.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import app.privatecycle.MainActivity
import app.privatecycle.R
import app.privatecycle.data.Reminder
import app.privatecycle.data.ReminderKind
import app.privatecycle.data.ReminderSettings
import app.privatecycle.data.Reminders
import app.privatecycle.data.Store
import app.privatecycle.data.BaselinePrefs
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.concurrent.thread

/** Reminder settings, kept in the same `settings` SharedPreferences as the rest. */
object ReminderPrefs {
    const val FILE = "settings"
    private const val PERIOD = "reminder_period"
    private const val PERIOD_DAYS = "reminder_period_days"
    private const val FERTILE = "reminder_fertile"
    private const val DAILY_LOG = "reminder_daily_log"
    private const val BACKUP = "reminder_backup"
    private const val HOUR = "reminder_hour"
    private const val MINUTE = "reminder_minute"
    const val LAST_RUN = "reminder_last_run"
    const val SENT = "reminder_sent"
    const val LAST_BACKUP_REMINDER = "reminder_last_backup"
    const val LAST_BACKUP = "last_backup"

    fun prefs(context: Context): SharedPreferences = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun load(p: SharedPreferences): ReminderSettings {
        val d = ReminderSettings()
        return ReminderSettings(
            period = p.getBoolean(PERIOD, d.period),
            periodDaysBefore = p.getInt(PERIOD_DAYS, d.periodDaysBefore).coerceIn(Reminders.PERIOD_DAY_CHOICES),
            fertile = p.getBoolean(FERTILE, d.fertile),
            dailyLog = p.getBoolean(DAILY_LOG, d.dailyLog),
            backup = p.getBoolean(BACKUP, d.backup),
            hour = p.getInt(HOUR, d.hour).coerceIn(0, 23),
            minute = p.getInt(MINUTE, d.minute).coerceIn(0, 59),
        )
    }

    fun save(p: SharedPreferences, s: ReminderSettings) {
        p.edit()
            .putBoolean(PERIOD, s.period)
            .putInt(PERIOD_DAYS, s.periodDaysBefore)
            .putBoolean(FERTILE, s.fertile)
            .putBoolean(DAILY_LOG, s.dailyLog)
            .putBoolean(BACKUP, s.backup)
            .putInt(HOUR, s.hour)
            .putInt(MINUTE, s.minute)
            .apply()
    }

    /** Diagnostics, shown in the test notification: what the alarm last did. */
    const val DIAG_SCHEDULED = "reminder_diag_scheduled"
    const val DIAG_FIRED = "reminder_diag_fired"
    const val DIAG_CHECK = "reminder_diag_check"

    private val stamp = java.time.format.DateTimeFormatter.ofPattern("EEE d MMM HH:mm")
    fun stamp(t: LocalDateTime): String = t.format(stamp)
    fun note(context: Context, key: String, value: String) {
        prefs(context).edit().putString(key, value).apply()
    }

    fun date(p: SharedPreferences, key: String): LocalDate? =
        p.getString(key, null)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
}

/**
 * One exact alarm a day at the chosen time. When it fires, [ReminderReceiver] works out what's due
 * and arms the next one. Exact (USE_EXACT_ALARM) because Samsung and Doze can hold back inexact alarms
 * of a battery-optimized app for hours or skip them entirely; an exact one fires even while idle.
 */
object ReminderScheduler {
    const val ACTION_CHECK = "app.privatecycle.action.REMINDER_CHECK"

    fun schedule(context: Context) {
        val settings = ReminderPrefs.load(ReminderPrefs.prefs(context))
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = PendingIntent.getBroadcast(
            context, 0,
            Intent(context, ReminderReceiver::class.java).setAction(ACTION_CHECK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        if (!settings.anyOn) {
            alarms.cancel(pending)
            ReminderPrefs.note(context, ReminderPrefs.DIAG_SCHEDULED, "none")
            return
        }
        val next = Reminders.nextCheck(settings, LocalDateTime.now())
        val at = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()
        try {
            if (exact) {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
            } else {
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
            }
            ReminderPrefs.note(
                context, ReminderPrefs.DIAG_SCHEDULED,
                ReminderPrefs.stamp(next) + if (exact) " exact" else " inexact",
            )
        } catch (e: Exception) {
            ReminderPrefs.note(context, ReminderPrefs.DIAG_SCHEDULED, "failed: ${e.javaClass.simpleName}")
        }
    }

    /** If today's check time has passed but the check didn't run (alarm held back), run it now. */
    fun catchUp(context: Context) {
        val settings = ReminderPrefs.load(ReminderPrefs.prefs(context))
        if (!settings.anyOn || LocalDateTime.now().toLocalTime() < settings.time) return
        thread {
            ReminderReceiver.checkLogged(context.applicationContext, "app")
        }
    }
}

/** Runs the daily check, and re-arms the alarm after a reboot, an app update or a clock/time zone change. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ReminderScheduler.ACTION_CHECK) {
            ReminderScheduler.schedule(context)
            return
        }
        ReminderPrefs.note(context, ReminderPrefs.DIAG_FIRED, ReminderPrefs.stamp(LocalDateTime.now()))
        val result = goAsync()
        thread {
            try {
                checkLogged(context.applicationContext, "alarm")
            } finally {
                ReminderScheduler.schedule(context)
                result.finish()
            }
        }
    }

    companion object {
        /** Runs [check] and notes the outcome for the test notification. Never throws. */
        fun checkLogged(context: Context, source: String) {
            val outcome = try {
                check(context)
            } catch (e: Exception) {
                // Never crash in the background; the next day's check will try again.
                "error ${e.javaClass.simpleName}"
            }
            // Opening the app after the alarm ran shouldn't hide what the alarm did.
            if (source == "app" && outcome.startsWith("nothing")) return
            ReminderPrefs.note(
                context, ReminderPrefs.DIAG_CHECK,
                "${ReminderPrefs.stamp(LocalDateTime.now())} ($source): $outcome",
            )
        }

        /** Synchronized: the alarm and the catch-up on app start could otherwise both run it. */
        @Synchronized
        fun check(context: Context): String {
            val prefs = ReminderPrefs.prefs(context)
            val today = LocalDate.now()
            if (!Notifier.canPost(context)) return "notifications off"
            // Each reminder at most once a day; the time can be moved later and today's still comes.
            val sent = Reminders.sentToday(prefs.getString(ReminderPrefs.SENT, null), today)
            val due = Reminders.due(
                ReminderPrefs.load(prefs),
                Store(context).load(),
                today,
                ReminderPrefs.date(prefs, ReminderPrefs.LAST_BACKUP),
                ReminderPrefs.date(prefs, ReminderPrefs.LAST_BACKUP_REMINDER),
                BaselinePrefs.load(prefs),
            ).filterNot { it.kind in sent }
            val edit = prefs.edit()
                .putString(ReminderPrefs.LAST_RUN, today.toString())
                .putString(ReminderPrefs.SENT, Reminders.sentRecord(sent + due.map { it.kind }, today))
            if (due.any { it.kind == ReminderKind.BACKUP }) edit.putString(ReminderPrefs.LAST_BACKUP_REMINDER, today.toString())
            edit.apply()
            due.forEach { Notifier.post(context, it) }
            return if (due.isEmpty()) {
                if (sent.isEmpty()) "nothing due" else "nothing new (sent today: ${sent.joinToString { it.name.lowercase() }})"
            } else due.joinToString { it.kind.name.lowercase() }
        }
    }
}

object Notifier {
    private const val CHANNEL = "reminders"

    fun canPost(context: Context): Boolean {
        val granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        return granted && context.getSystemService(NotificationManager::class.java)?.areNotificationsEnabled() == true
    }

    fun ensureChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL, "Reminders", NotificationManager.IMPORTANCE_DEFAULT).apply {
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
        }
        context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }

    /** Shown from Settings so it's easy to see that notifications get through. */
    fun postTest(context: Context): Boolean {
        if (!canPost(context)) return false
        val p = ReminderPrefs.prefs(context)
        fun get(key: String) = p.getString(key, null) ?: "never"
        val details = "Next alarm: ${get(ReminderPrefs.DIAG_SCHEDULED)}\n" +
            "Last alarm: ${get(ReminderPrefs.DIAG_FIRED)}\n" +
            "Last check: ${get(ReminderPrefs.DIAG_CHECK)}"
        post(context, Reminder(ReminderKind.DAILY_LOG, "Test", "Reminders are working"), details)
        return true
    }

    fun post(context: Context, r: Reminder, details: String? = null) {
        if (!canPost(context)) return
        ensureChannel(context)
        val open = PendingIntent.getActivity(
            context, r.kind.id,
            Intent(context, MainActivity::class.java)
                .setAction(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE,
        )
        // What the lock screen shows: nothing about cycles.
        val public = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText("Reminder")
            .build()
        val notification = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFFE0405E.toInt())
            .setContentTitle(r.title)
            .setContentText(r.text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setPublicVersion(public)
            .apply { if (details != null) style = Notification.BigTextStyle().bigText("${r.text}\n$details") }
            .build()
        context.getSystemService(NotificationManager::class.java)?.notify(r.kind.id, notification)
    }
}
