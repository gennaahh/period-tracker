package app.privatecycle.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        for (i in 57..59) assertTrue(a.plusDays(i.toLong()) in marks.predictedPeriod)
        assertFalse(a.plusDays(60) in marks.predictedPeriod) // average period is 4 days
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
}
