package app.privatecycle.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CycleMathTest {
    private fun period(start: LocalDate, days: Int) =
        (0 until days).map { DayEntry(start.plusDays(it.toLong()), FlowLevel.MEDIUM) }

    @Test
    fun groupsConsecutiveDaysIntoPeriods() {
        val a = LocalDate.of(2026, 1, 1)
        val entries = period(a, 5) + period(a.plusDays(29), 4) +
            DayEntry(a.plusDays(14), FlowLevel.SPOTTING)
        val periods = CycleMath.periods(entries)
        assertEquals(2, periods.size)
        assertEquals(5, periods[0].length)
        assertEquals(4, periods[1].length)
    }

    @Test
    fun oneMissedDayDoesNotSplitAPeriod() {
        val a = LocalDate.of(2026, 1, 1)
        val entries = listOf(DayEntry(a, FlowLevel.HEAVY), DayEntry(a.plusDays(2), FlowLevel.LIGHT))
        assertEquals(1, CycleMath.periods(entries).size)
    }

    @Test
    fun predictsFromAverageCycle() {
        val a = LocalDate.of(2026, 1, 1)
        val entries = period(a, 5) + period(a.plusDays(28), 5) + period(a.plusDays(58), 5) // cycles 28, 30
        val periods = CycleMath.periods(entries)
        assertEquals(29, CycleMath.averageCycleLength(periods))
        val today = a.plusDays(70)
        val p = CycleMath.predict(periods, today)!!
        assertEquals(a.plusDays(58 + 29), p.nextStart)
        assertEquals(17, p.daysUntilNext)
        assertEquals(p.nextStart.minusDays(14), p.ovulation)
        assertFalse(p.onPeriod)
        assertEquals(13, p.cycleDay)
    }

    @Test
    fun defaultsWhenOnlyOnePeriod() {
        val a = LocalDate.of(2026, 3, 1)
        val periods = CycleMath.periods(period(a, 3))
        val p = CycleMath.predict(periods, a.plusDays(1))!!
        assertEquals(28, p.avgCycle)
        assertEquals(0, p.cyclesUsed)
        assertTrue(p.onPeriod)
    }

    @Test
    fun marksOnlyFutureDays() {
        val a = LocalDate.of(2026, 1, 1)
        val periods = CycleMath.periods(period(a, 5))
        val today = a.plusDays(10)
        val marks = CycleMath.marks(CycleMath.predict(periods, today), today)
        assertTrue(marks.predictedPeriod.all { !it.isBefore(today) })
        assertTrue(a.plusDays(28) in marks.predictedPeriod)
        assertTrue(a.plusDays(14) in marks.ovulation)
    }

    @Test
    fun keepsPredictedDaysOfCurrentPeriod() {
        val a = LocalDate.of(2026, 1, 1)
        val entries = period(a, 5) + period(a.plusDays(28), 5) + period(a.plusDays(56), 2) // started 2 days ago
        val periods = CycleMath.periods(entries)
        val today = a.plusDays(57)
        val p = CycleMath.predict(periods, today)!!
        assertTrue(p.onPeriod)
        val marks = CycleMath.marks(p, today)
        assertEquals(5, p.avgPeriod) // the ongoing 2-day period doesn't count yet
        for (i in 57..60) assertTrue(a.plusDays(i.toLong()) in marks.predictedPeriod)
        assertFalse(a.plusDays(61) in marks.predictedPeriod)
        assertFalse(a.plusDays(56) in marks.predictedPeriod)
    }

    @Test
    fun noLeftoverPredictionAfterPeriodEnds() {
        val a = LocalDate.of(2026, 1, 1)
        val periods = CycleMath.periods(period(a, 2))
        val today = a.plusDays(3) // logging stopped two days ago
        val marks = CycleMath.marks(CycleMath.predict(periods, today), today)
        assertFalse(today in marks.predictedPeriod)
    }

    @Test
    fun noPredictionWithoutDataOrAnswers() {
        assertNull(CycleMath.predict(emptyList(), LocalDate.of(2026, 3, 1)))
        assertNull(CycleMath.predict(emptyList(), LocalDate.of(2026, 3, 1), Baseline(cycle = 30)))
    }

    @Test
    fun predictsFromAnswersWhenNothingIsLogged() {
        val start = LocalDate.of(2026, 3, 1)
        val today = start.plusDays(10)
        val p = CycleMath.predict(emptyList(), today, Baseline(lastStart = start, cycle = 32, period = 6))!!
        assertEquals(start, p.lastPeriod.start)
        assertEquals(6, p.lastPeriod.length)
        assertEquals(32, p.avgCycle)
        assertEquals(6, p.avgPeriod)
        assertEquals(start.plusDays(32), p.nextStart)
        assertEquals(11, p.cycleDay)
        assertFalse(p.onPeriod)
    }

    @Test
    fun answeredStartWithinItsPeriodCountsAsOnPeriod() {
        val start = LocalDate.of(2026, 3, 1)
        val b = Baseline(lastStart = start, period = 4)
        assertTrue(CycleMath.predict(emptyList(), start.plusDays(3), b)!!.onPeriod)
        assertFalse(CycleMath.predict(emptyList(), start.plusDays(4), b)!!.onPeriod) // no grace day for an estimate
    }

    @Test
    fun unsureAnswersUseDefaults() {
        val start = LocalDate.of(2026, 3, 1)
        val p = CycleMath.predict(emptyList(), start.plusDays(1), Baseline(lastStart = start))!!
        assertEquals(CycleMath.DEFAULT_CYCLE, p.avgCycle)
        assertEquals(CycleMath.DEFAULT_PERIOD, p.avgPeriod)
    }

    @Test
    fun answersFillInUntilEnoughIsLogged() {
        val a = LocalDate.of(2026, 1, 1)
        val b = Baseline(lastStart = a.minusDays(60), cycle = 33, period = 3)
        // One finished period logged: its length is used, but there's no full cycle yet.
        val one = CycleMath.periods(period(a, 6))
        val p1 = CycleMath.predict(one, a.plusDays(10), b)!!
        assertEquals(a, p1.lastPeriod.start) // the answered start is older than logged data
        assertEquals(6, p1.avgPeriod)
        assertEquals(33, p1.avgCycle)
        // A full cycle logged: the real length replaces the answer.
        val two = CycleMath.periods(period(a, 6) + period(a.plusDays(27), 6))
        assertEquals(27, CycleMath.predict(two, a.plusDays(40), b)!!.avgCycle)
    }

    @Test
    fun answeredStartAfterLoggedPeriodsIsUsed() {
        val a = LocalDate.of(2026, 1, 1)
        val periods = CycleMath.periods(period(a, 5)) // an older period logged from memory
        val p = CycleMath.predict(periods, a.plusDays(35), Baseline(lastStart = a.plusDays(30)))!!
        assertEquals(a.plusDays(30), p.lastPeriod.start)
        assertEquals(30, p.avgCycle) // the gap between them is a cycle
        assertEquals(a.plusDays(60), p.nextStart)
    }

    @Test
    fun ongoingFirstPeriodUsesAnsweredLength() {
        val a = LocalDate.of(2026, 1, 1)
        val periods = CycleMath.periods(period(a, 1))
        val p = CycleMath.predict(periods, a, Baseline(period = 6))!!
        assertTrue(p.onPeriod)
        assertEquals(6, p.avgPeriod)
        val marks = CycleMath.marks(p, a)
        assertTrue(a.plusDays(5) in marks.predictedPeriod)
        assertFalse(a.plusDays(6) in marks.predictedPeriod)
    }

    @Test
    fun autoLogFillsDaysUpToTodayWithinPredictedPeriod() {
        val a = LocalDate.of(2026, 5, 1)
        val entries = period(a, 2) // days 1-2 logged, default 5-day period
        assertEquals(listOf(a.plusDays(2)), CycleMath.autoLogDays(entries, a.plusDays(2)))
        // Not opened for a few days: the missed days are filled, but not past the predicted end.
        assertEquals((2..4).map { a.plusDays(it.toLong()) }, CycleMath.autoLogDays(entries, a.plusDays(8)))
        assertTrue(CycleMath.autoLogDays(period(a, 5), a.plusDays(5)).isEmpty())
    }

    @Test
    fun autoLogUsesUsualPeriodLength() {
        val a = LocalDate.of(2026, 5, 1)
        val entries = period(a, 1)
        assertEquals(listOf(a.plusDays(1)), CycleMath.autoLogDays(entries, a.plusDays(5), Baseline(period = 2)))
    }

    @Test
    fun autoLogStopsWhenPeriodEnded() {
        val a = LocalDate.of(2026, 5, 1)
        val entries = period(a, 3)
        assertTrue(CycleMath.autoLogDays(entries, a.plusDays(3), endedOn = a.plusDays(2)).isEmpty())
        // An old "ended" mark doesn't stop a newer period.
        assertEquals(listOf(a.plusDays(3)), CycleMath.autoLogDays(entries, a.plusDays(3), endedOn = a.minusDays(20)))
    }

    @Test
    fun autoLogUntilEndedGoesPastPredictedEndUpToTheLimit() {
        val a = LocalDate.of(2026, 5, 1)
        val entries = period(a, 5) // the predicted end (default 5 days) is reached
        assertEquals(listOf(a.plusDays(5)), CycleMath.autoLogDays(entries, a.plusDays(5), untilEnded = true))
        val days = CycleMath.autoLogDays(entries, a.plusDays(30), untilEnded = true)
        assertEquals(a.plusDays(CycleMath.MAX_AUTO_PERIOD - 1L), days.last())
        assertTrue(CycleMath.autoLogDays(entries, a.plusDays(5), endedOn = a.plusDays(4), untilEnded = true).isEmpty())
    }

    @Test
    fun logModeReadsOldAutoLogSetting() {
        assertEquals(LogMode.UNTIL_PREDICTION, LogMode.fromPref(null, legacyAutoLog = true))
        assertEquals(LogMode.MANUAL, LogMode.fromPref(null, legacyAutoLog = false))
        assertEquals(LogMode.UNTIL_ENDED, LogMode.fromPref("UNTIL_ENDED", legacyAutoLog = false))
        assertEquals(LogMode.UNTIL_PREDICTION, LogMode.fromPref("BOGUS", legacyAutoLog = true))
    }

    @Test
    fun autoLogNeverAddsTodayWhenAlreadyLoggedOrNothingLogged() {
        val a = LocalDate.of(2026, 5, 1)
        assertTrue(CycleMath.autoLogDays(period(a, 1), a).isEmpty())
        assertTrue(CycleMath.autoLogDays(emptyList(), a).isEmpty())
    }

    @Test
    fun endedPeriodHasNoGraceDay() {
        val a = LocalDate.of(2026, 5, 1)
        val periods = CycleMath.periods(period(a, 3))
        assertTrue(CycleMath.predict(periods, a.plusDays(3))!!.onPeriod)
        assertFalse(CycleMath.predict(periods, a.plusDays(3), endedOn = a.plusDays(2))!!.onPeriod)
    }
}
