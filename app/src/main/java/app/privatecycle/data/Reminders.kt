package app.privatecycle.data

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/** Which reminders are on, and the time of day they're checked. Everything is off by default. */
data class ReminderSettings(
    val period: Boolean = false,
    /** 0 = on the day, 1..3 = days before the predicted start. */
    val periodDaysBefore: Int = 1,
    val fertile: Boolean = false,
    val dailyLog: Boolean = false,
    val backup: Boolean = false,
    val hour: Int = 9,
    val minute: Int = 0,
) {
    val anyOn: Boolean get() = period || fertile || dailyLog || backup
    val time: LocalTime get() = LocalTime.of(hour, minute)
}

enum class ReminderKind(val id: Int) { PERIOD(1), FERTILE(2), DAILY_LOG(3), BACKUP(4) }

data class Reminder(val kind: ReminderKind, val title: String, val text: String)

/** Decides which reminders are due. Pure, so it's unit-tested; the Android side only schedules and posts. */
object Reminders {
    const val BACKUP_OVERDUE_DAYS = 30
    const val BACKUP_REPEAT_DAYS = 7
    val PERIOD_DAY_CHOICES = 0..3

    private val date = DateTimeFormatter.ofPattern("EEE d MMM")

    fun periodLabel(daysBefore: Int) = when (daysBefore) {
        0 -> "On the day"
        1 -> "1 day before"
        else -> "$daysBefore days before"
    }

    fun due(
        s: ReminderSettings,
        entries: Collection<DayEntry>,
        today: LocalDate,
        lastBackup: LocalDate?,
        lastBackupReminder: LocalDate?,
        baseline: Baseline = Baseline(),
    ): List<Reminder> {
        val out = mutableListOf<Reminder>()
        val p = CycleMath.predict(CycleMath.periods(entries), today, baseline)

        if (s.period && p != null && !p.onPeriod && p.daysUntilNext == s.periodDaysBefore) {
            val title = when (s.periodDaysBefore) {
                0 -> "Period expected today"
                1 -> "Period expected tomorrow"
                else -> "Period expected in ${s.periodDaysBefore} days"
            }
            out += Reminder(ReminderKind.PERIOD, title, "Around ${p.nextStart.format(date)}")
        }
        if (s.fertile && p != null && !p.onPeriod && today == p.fertileStart) {
            out += Reminder(ReminderKind.FERTILE, "Fertile window starts today", "Ovulation around ${p.ovulation.format(date)}")
        }
        if (s.dailyLog && entries.none { it.date == today }) {
            out += Reminder(ReminderKind.DAILY_LOG, "Log today", "Flow, symptoms or mood")
        }
        if (s.backup && entries.isNotEmpty()) {
            val since = lastBackup?.let { ChronoUnit.DAYS.between(it, today) }
            val overdue = since == null || since >= BACKUP_OVERDUE_DAYS
            val remindedRecently = lastBackupReminder != null &&
                ChronoUnit.DAYS.between(lastBackupReminder, today) < BACKUP_REPEAT_DAYS
            if (overdue && !remindedRecently) {
                out += Reminder(
                    ReminderKind.BACKUP,
                    "Time for a backup",
                    if (since == null) "No backup yet" else "Last backup $since days ago",
                )
            }
        }
        return out
    }

    /**
     * Which reminders were already sent today, from the stored record "yyyy-MM-dd|KIND,KIND".
     * Each kind is sent at most once a day, so moving the time later the same day still works.
     */
    fun sentToday(record: String?, today: LocalDate): Set<ReminderKind> {
        val parts = record?.split('|') ?: return emptySet()
        if (parts.size != 2 || parts[0] != today.toString()) return emptySet()
        return parts[1].split(',').mapNotNull { n -> ReminderKind.entries.firstOrNull { it.name == n } }.toSet()
    }

    fun sentRecord(kinds: Set<ReminderKind>, today: LocalDate): String =
        "$today|" + kinds.sortedBy { it.id }.joinToString(",") { it.name }

    /** Next time the daily check should run: today at the set time if that's still ahead, else tomorrow. */
    fun nextCheck(s: ReminderSettings, now: LocalDateTime): LocalDateTime {
        val todayAt = now.toLocalDate().atTime(s.time)
        return if (todayAt.isAfter(now)) todayAt else todayAt.plusDays(1)
    }
}
