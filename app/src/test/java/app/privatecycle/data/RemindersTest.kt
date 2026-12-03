package app.privatecycle.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class RemindersTest {
    private val today = LocalDate.of(2026, 12, 3)

    /** Two 28-day cycles; the last period started 14 days ago, so the next is due in 14 days. */
    private val entries = listOf(today.minusDays(42), today.minusDays(14))
        .flatMap { s -> (0L..4L).map { DayEntry(s.plusDays(it), FlowLevel.MEDIUM) } }

    private val all = ReminderSettings(period = true, fertile = true, dailyLog = true, backup = true)

    private fun kinds(s: ReminderSettings, day: LocalDate, list: List<DayEntry> = entries, lastBackup: LocalDate? = day, nag: LocalDate? = null) =
        Reminders.due(s, list, day, lastBackup, nag).map { it.kind }.toSet()

    @Test fun nothingWhenAllOff() {
        assertTrue(Reminders.due(ReminderSettings(), entries, today, null, null).isEmpty())
    }

    @Test fun periodReminderOnTheChosenDayBefore() {
        val p = CycleMath.predict(CycleMath.periods(entries), today)!!
        for (before in Reminders.PERIOD_DAY_CHOICES) {
            val s = ReminderSettings(period = true, periodDaysBefore = before)
            val day = p.nextStart.minusDays(before.toLong())
            assertEquals(setOf(ReminderKind.PERIOD), kinds(s, day))
            assertEquals(emptySet<ReminderKind>(), kinds(s, day.minusDays(1)))
        }
    }

    @Test fun fertileReminderOnFirstFertileDay() {
        val p = CycleMath.predict(CycleMath.periods(entries), today)!!
        val s = ReminderSettings(fertile = true)
        assertEquals(setOf(ReminderKind.FERTILE), kinds(s, p.fertileStart))
        assertEquals(emptySet<ReminderKind>(), kinds(s, p.fertileStart.plusDays(1)))
    }

    @Test fun dailyLogOnlyWhenDayNotLogged() {
        val s = ReminderSettings(dailyLog = true)
        assertEquals(setOf(ReminderKind.DAILY_LOG), kinds(s, today))
        assertEquals(emptySet<ReminderKind>(), kinds(s, today, entries + DayEntry(today, note = "x")))
    }

    @Test fun backupWhenOverdueAndNotRemindedThisWeek() {
        val s = ReminderSettings(backup = true)
        assertEquals(emptySet<ReminderKind>(), kinds(s, today, lastBackup = today.minusDays(29)))
        assertEquals(setOf(ReminderKind.BACKUP), kinds(s, today, lastBackup = today.minusDays(30)))
        assertEquals(setOf(ReminderKind.BACKUP), kinds(s, today, lastBackup = null))
        assertEquals(emptySet<ReminderKind>(), kinds(s, today, lastBackup = null, nag = today.minusDays(6)))
        assertEquals(setOf(ReminderKind.BACKUP), kinds(s, today, lastBackup = null, nag = today.minusDays(7)))
        assertEquals(emptySet<ReminderKind>(), kinds(s, today, list = emptyList(), lastBackup = null))
    }

    @Test fun noPeriodOrFertileRemindersWithoutData() {
        assertEquals(setOf(ReminderKind.DAILY_LOG), kinds(all, today, list = emptyList(), lastBackup = null))
    }

    @Test fun sentTodayOnlyCountsToday() {
        val day = LocalDate.of(2026, 12, 3)
        val rec = Reminders.sentRecord(setOf(ReminderKind.BACKUP, ReminderKind.DAILY_LOG), day)
        assertEquals("2026-12-03|DAILY_LOG,BACKUP", rec)
        assertEquals(setOf(ReminderKind.DAILY_LOG, ReminderKind.BACKUP), Reminders.sentToday(rec, day))
        assertEquals(emptySet<ReminderKind>(), Reminders.sentToday(rec, day.plusDays(1)))
        assertEquals(emptySet<ReminderKind>(), Reminders.sentToday(null, day))
        assertEquals(emptySet<ReminderKind>(), Reminders.sentToday("garbage", day))
        assertEquals(emptySet<ReminderKind>(), Reminders.sentToday(Reminders.sentRecord(emptySet(), day), day))
    }

    @Test fun nextCheckIsTodayIfAheadElseTomorrow() {
        val s = ReminderSettings(hour = 9, minute = 30)
        assertEquals(LocalDateTime.of(2026, 12, 3, 9, 30), Reminders.nextCheck(s, LocalDateTime.of(2026, 12, 3, 8, 0)))
        assertEquals(LocalDateTime.of(2026, 12, 4, 9, 30), Reminders.nextCheck(s, LocalDateTime.of(2026, 12, 3, 9, 30)))
        assertEquals(LocalDateTime.of(2026, 12, 4, 9, 30), Reminders.nextCheck(s, LocalDateTime.of(2026, 12, 3, 22, 0)))
    }
}
