package app.privatecycle.data

import java.time.LocalDate
import java.time.temporal.ChronoUnit.DAYS
import kotlin.math.roundToInt

data class Period(val start: LocalDate, val end: LocalDate) {
    val length: Int get() = DAYS.between(start, end).toInt() + 1
}

/** A cycle runs from one period start to the day before the next. [length] is null for the current cycle. */
data class Cycle(val start: LocalDate, val periodLength: Int, val length: Int?)

data class Prediction(
    val lastPeriod: Period,
    val cycleDay: Int,
    val avgCycle: Int,
    val avgPeriod: Int,
    val cyclesUsed: Int,
    val nextStart: LocalDate,
    /** Negative when the period is late. */
    val daysUntilNext: Int,
    val ovulation: LocalDate,
    val fertileStart: LocalDate,
    val fertileEnd: LocalDate,
    val onPeriod: Boolean,
)

data class Marks(
    val predictedPeriod: Set<LocalDate> = emptySet(),
    val fertile: Set<LocalDate> = emptySet(),
    val ovulation: Set<LocalDate> = emptySet(),
)

object CycleMath {
    const val DEFAULT_CYCLE = 28
    const val DEFAULT_PERIOD = 5
    private const val LUTEAL_PHASE = 14
    /** Period days separated by at most one unlogged day still count as the same period. */
    private const val MAX_GAP = 2
    private const val HISTORY = 6

    fun periods(entries: Collection<DayEntry>): List<Period> {
        val days = entries.filter { it.flow.isPeriod }.map { it.date }.sorted()
        val result = mutableListOf<Period>()
        var start: LocalDate? = null
        var end: LocalDate? = null
        for (d in days) {
            if (start == null || end == null) {
                start = d; end = d
            } else if (DAYS.between(end, d) <= MAX_GAP) {
                end = d
            } else {
                result += Period(start, end)
                start = d; end = d
            }
        }
        if (start != null && end != null) result += Period(start, end)
        return result
    }

    fun cycles(periods: List<Period>): List<Cycle> = periods.mapIndexed { i, p ->
        Cycle(p.start, p.length, periods.getOrNull(i + 1)?.let { DAYS.between(p.start, it.start).toInt() })
    }

    /** Recent plausible cycle lengths (ignores gaps from forgotten logging). */
    private fun recentCycleLengths(periods: List<Period>): List<Int> =
        cycles(periods).mapNotNull { it.length }.filter { it in 15..60 }.takeLast(HISTORY)

    fun averageCycleLength(periods: List<Period>): Int =
        recentCycleLengths(periods).takeIf { it.isNotEmpty() }?.average()?.roundToInt() ?: DEFAULT_CYCLE

    fun averagePeriodLength(periods: List<Period>): Int =
        periods.map { it.length }.filter { it in 1..14 }.takeLast(HISTORY)
            .takeIf { it.isNotEmpty() }?.average()?.roundToInt() ?: DEFAULT_PERIOD

    fun predict(periods: List<Period>, today: LocalDate): Prediction? {
        val last = periods.lastOrNull() ?: return null
        val avgCycle = averageCycleLength(periods)
        val avgPeriod = averagePeriodLength(periods)
        val next = last.start.plusDays(avgCycle.toLong())
        val ovulation = next.minusDays(LUTEAL_PHASE.toLong())
        val onPeriod = !today.isBefore(last.start) && !today.isAfter(last.end.plusDays(1)) &&
            DAYS.between(last.start, today) < 14
        return Prediction(
            lastPeriod = last,
            cycleDay = DAYS.between(last.start, today).toInt() + 1,
            avgCycle = avgCycle,
            avgPeriod = avgPeriod,
            cyclesUsed = recentCycleLengths(periods).size,
            nextStart = next,
            daysUntilNext = DAYS.between(today, next).toInt(),
            ovulation = ovulation,
            fertileStart = ovulation.minusDays(5),
            fertileEnd = ovulation.plusDays(1),
            onPeriod = onPeriod,
        )
    }

    /** Calendar highlights for today and the future (past days show only what was logged). */
    fun marks(p: Prediction?, today: LocalDate, cyclesAhead: Int = 6): Marks {
        if (p == null) return Marks()
        val period = HashSet<LocalDate>()
        val fertile = HashSet<LocalDate>()
        val ovulation = HashSet<LocalDate>()
        // While a period is under way, keep showing its predicted remaining days so the expected end stays visible.
        if (p.onPeriod) {
            for (i in 0 until p.avgPeriod) {
                p.lastPeriod.start.plusDays(i.toLong()).takeIf { !it.isBefore(today) }?.let(period::add)
            }
        }
        for (k in 0 until cyclesAhead) {
            val start = p.nextStart.plusDays(k.toLong() * p.avgCycle)
            for (i in 0 until p.avgPeriod) start.plusDays(i.toLong()).takeIf { !it.isBefore(today) }?.let(period::add)
            val ov = start.minusDays(LUTEAL_PHASE.toLong())
            for (i in -5..1) ov.plusDays(i.toLong()).takeIf { !it.isBefore(today) }?.let(fertile::add)
            if (!ov.isBefore(today)) ovulation += ov
        }
        return Marks(period, fertile, ovulation)
    }
}
