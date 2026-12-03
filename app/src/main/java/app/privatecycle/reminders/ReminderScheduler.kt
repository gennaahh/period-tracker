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
            return
        }
        val at = Reminders.nextCheck(settings, LocalDateTime.now())
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        }
    }

    /** If today's check time has passed but the check didn't run (alarm held back), run it now. */
    fun catchUp(context: Context) {
        val settings = ReminderPrefs.load(ReminderPrefs.prefs(context))
        if (!settings.anyOn || LocalDateTime.now().toLocalTime() < settings.time) return
        thread {
            try {
                ReminderReceiver.check(context.applicationContext)
            } catch (_: Exception) {
            }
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
        val result = goAsync()
        thread {
            try {
                check(context.applicationContext)
            } catch (_: Exception) {
                // Never crash in the background; the next day's check will try again.
            } finally {
                ReminderScheduler.schedule(context)
                result.finish()
            }
        }
    }

    companion object {
        /** Synchronized: the alarm and the catch-up on app start could otherwise both run it. */
        @Synchronized
        fun check(context: Context) {
            val prefs = ReminderPrefs.prefs(context)
            val today = LocalDate.now()
            // Once a day at most, even if the time is changed after today's check already ran.
            if (ReminderPrefs.date(prefs, ReminderPrefs.LAST_RUN) == today) return
            val due = Reminders.due(
                ReminderPrefs.load(prefs),
                Store(context).load(),
                today,
                ReminderPrefs.date(prefs, ReminderPrefs.LAST_BACKUP),
                ReminderPrefs.date(prefs, ReminderPrefs.LAST_BACKUP_REMINDER),
                BaselinePrefs.load(prefs),
            )
            val edit = prefs.edit().putString(ReminderPrefs.LAST_RUN, today.toString())
            if (due.any { it.kind == ReminderKind.BACKUP }) edit.putString(ReminderPrefs.LAST_BACKUP_REMINDER, today.toString())
            edit.apply()
            due.forEach { Notifier.post(context, it) }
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
        post(context, Reminder(ReminderKind.DAILY_LOG, "Test", "Reminders are working"))
        return true
    }

    fun post(context: Context, r: Reminder) {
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
            .build()
        context.getSystemService(NotificationManager::class.java)?.notify(r.kind.id, notification)
    }
}
