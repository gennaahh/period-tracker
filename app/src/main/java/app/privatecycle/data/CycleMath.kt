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
    /** Safety limit for [LogMode.UNTIL_ENDED], in case "Period ended" is forgotten. */
    const val MAX_AUTO_PERIOD = 14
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

    fun averageCycleLength(periods: List<Period>, fallback: Int = DEFAULT_CYCLE): Int =
        recentCycleLengths(periods).takeIf { it.isNotEmpty() }?.average()?.roundToInt() ?: fallback

    fun averagePeriodLength(periods: List<Period>, fallback: Int = DEFAULT_PERIOD): Int =
        periods.map { it.length }.filter { it in 1..14 }.takeLast(HISTORY)
            .takeIf { it.isNotEmpty() }?.average()?.roundToInt() ?: fallback

    /**
     * [baseline] holds the user's answers from the intro questions. They fill in for missing data:
     * the typical cycle and period lengths until logged ones exist, and the last period start when
     * it is later than anything logged.
     *
     * [endedOn] is the last day of a period the user marked as ended. When it is the last logged
     * day, the period is over that day (no grace day for an unlogged last day).
     */
    fun predict(
        periods: List<Period>,
        today: LocalDate,
        baseline: Baseline = Baseline(),
        endedOn: LocalDate? = null,
    ): Prediction? {
        // A period still under way isn't finished, so it doesn't count towards the average length yet.
        val ongoing = periods.lastOrNull()?.let { it.end != endedOn && !today.isAfter(it.end.plusDays(1)) } == true
        val avgPeriod = averagePeriodLength(
            if (ongoing) periods.dropLast(1) else periods,
            baseline.period ?: DEFAULT_PERIOD,
        )
        val estimated = baseline.lastStart
            ?.takeIf { s -> !s.isAfter(today) && periods.lastOrNull()?.let { DAYS.between(it.end, s) > MAX_GAP } != false }
            ?.let { Period(it, it.plusDays(avgPeriod - 1L)) }
        val all = if (estimated != null) periods + estimated else periods
        val last = all.lastOrNull() ?: return null
        val avgCycle = averageCycleLength(all, baseline.cycle ?: DEFAULT_CYCLE)
        val next = last.start.plusDays(avgCycle.toLong())
        val ovulation = next.minusDays(LUTEAL_PHASE.toLong())
        // Logged periods get a day's grace for an unlogged last day; an estimated one ends when estimated.
        val lastDay = if (last === estimated || last.end == endedOn) last.end else last.end.plusDays(1)
        val onPeriod = !today.isBefore(last.start) && !today.isAfter(lastDay) &&
            DAYS.between(last.start, today) < 14
        return Prediction(
            lastPeriod = last,
            cycleDay = DAYS.between(last.start, today).toInt() + 1,
            avgCycle = avgCycle,
            avgPeriod = avgPeriod,
            cyclesUsed = recentCycleLengths(all).size,
            nextStart = next,
            daysUntilNext = DAYS.between(today, next).toInt(),
            ovulation = ovulation,
            fertileStart = ovulation.minusDays(5),
            fertileEnd = ovulation.plusDays(1),
            onPeriod = onPeriod,
        )
    }

    /**
     * Days to log automatically as period days: the days after the last logged period day, up to
     * [today], while the period is predicted to last (its start + the average period length).
     * Nothing is added once the user has marked that period as ended ([endedOn]), and days up to
     * [doneThrough] were already handled, so days the user removed are not added again.
     * With [untilEnded], days are added until the user ends the period, not just to its predicted
     * end (at most [MAX_AUTO_PERIOD] days in all).
     */
    fun autoLogDays(
        entries: Collection<DayEntry>,
        today: LocalDate,
        baseline: Baseline = Baseline(),
        endedOn: LocalDate? = null,
        doneThrough: LocalDate? = null,
        untilEnded: Boolean = false,
    ): List<LocalDate> {
        val periods = periods(entries)
        val last = periods.lastOrNull() ?: return emptyList()
        if (last.end == endedOn || !last.end.isBefore(today)) return emptyList()
        val first = last.end.plusDays(1)
        if (doneThrough != null && !first.isAfter(doneThrough)) return emptyList()
        // The period being filled in isn't finished, so it doesn't count towards the average.
        val avgPeriod = averagePeriodLength(periods.dropLast(1), baseline.period ?: DEFAULT_PERIOD)
        val length = if (untilEnded) MAX_AUTO_PERIOD else avgPeriod
        val lastDay = minOf(today, last.start.plusDays(length - 1L))
        return generateSequence(first) { it.plusDays(1) }.takeWhile { !it.isAfter(lastDay) }.toList()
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
