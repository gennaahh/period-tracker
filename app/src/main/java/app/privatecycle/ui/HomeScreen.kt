package app.privatecycle.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.privatecycle.data.CycleMath
import app.privatecycle.data.DayEntry
import app.privatecycle.data.FlowLevel
import app.privatecycle.data.Marks
import app.privatecycle.data.Prediction
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

private val monthTitle: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM yyyy")
private const val PAGER_CENTER = 600
private val LEGEND_HEIGHT = 32.dp
private val MONTH_HEADER_HEIGHT = 48.dp
private val WEEKDAYS_HEIGHT = 24.dp

@Composable
private fun isDarkBackground() = MaterialTheme.colorScheme.background.luminance() < 0.5f

@Composable
fun HomeScreen(vm: CycleViewModel) {
    val today = LocalDate.now()
    val entries = vm.entries
    val periods = remember(entries) { CycleMath.periods(entries.values) }
    val baseline = vm.baseline
    val endedOn = vm.periodEndedOn
    val prediction = remember(periods, today, baseline, endedOn) { CycleMath.predict(periods, today, baseline, endedOn) }
    val marks = remember(prediction, today) { CycleMath.marks(prediction, today) }
    var editing by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    var askEnd by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp).padding(top = 12.dp, bottom = 8.dp)) {
        StatusCard(p = prediction, today = today)
        vm.saveError?.let {
            Text("Couldn't save: $it", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(8.dp))
        MonthPager(
            modifier = Modifier.weight(1f),
            entries = entries,
            marks = marks,
            today = today,
            onDayClick = { editing = it },
        )
        QuickActions(
            p = prediction,
            todayEntry = entries[today],
            canEnd = vm.logMode.isAuto && endedOn != today,
            onPeriodStarted = { vm.markPeriodDay(today) },
            onPeriodEnded = {
                // Only ask which day was the last when yesterday was a period day too.
                if (entries[today.minusDays(1)]?.flow?.isPeriod == true) askEnd = true else vm.endPeriod(today)
            },
            onLogToday = { editing = today },
        )
    }

    if (askEnd) {
        AlertDialog(
            onDismissRequest = { askEnd = false },
            title = { Text("Last day of your period?") },
            confirmButton = {
                TextButton(onClick = { vm.endPeriod(today); askEnd = false }) { Text("Today") }
            },
            dismissButton = {
                TextButton(onClick = { vm.endPeriod(today.minusDays(1)); askEnd = false }) { Text("Yesterday") }
            },
        )
    }

    editing?.let { date ->
        DayEditorSheet(
            initial = entries[date] ?: DayEntry(date),
            onDone = { vm.upsert(it); editing = null },
        )
    }
}

// ---------------------------------------------------------------- status card

@Composable
private fun StatusCard(p: Prediction?, today: LocalDate) {
    val fertileToday = p != null && !p.onPeriod && !today.isBefore(p.fertileStart) && !today.isAfter(p.fertileEnd)
    val (headline, sub) = when {
        p == null -> "Welcome" to "Log a period to see predictions"
        p.onPeriod -> {
            val estEnd = p.lastPeriod.start.plusDays(p.avgPeriod - 1L)
            "Period · day ${p.cycleDay}" to "Ends around ${(if (estEnd.isAfter(today)) estEnd else today).format(shortDate)}"
        }
        p.daysUntilNext > 0 -> days(p.daysUntilNext) to "until period · ${p.nextStart.format(shortDate)}"
        p.daysUntilNext == 0 -> "Today" to "Period expected"
        else -> "${days(-p.daysUntilNext)} late" to "Expected ${p.nextStart.format(shortDate)}"
    }
    val onContainer = MaterialTheme.colorScheme.onPrimaryContainer

    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = onContainer,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CycleRing(
                    day = p?.cycleDay,
                    progress = p?.let { (it.cycleDay.toFloat() / it.avgCycle).coerceIn(0f, 1f) } ?: 0f,
                    color = if (p?.onPeriod == true) CycleColors.period else MaterialTheme.colorScheme.primary,
                    track = onContainer.copy(alpha = 0.12f),
                )
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(headline, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                    Text(sub, style = MaterialTheme.typography.bodyMedium, color = onContainer.copy(alpha = 0.75f))
                    if (fertileToday) {
                        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(CycleColors.fertile))
                            Spacer(Modifier.width(6.dp))
                            Text("Fertile window", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

/** "Period started" / "Log today", pinned under the calendar so they're within thumb reach. */
@Composable
private fun QuickActions(
    p: Prediction?,
    todayEntry: DayEntry?,
    canEnd: Boolean,
    onPeriodStarted: () -> Unit,
    onPeriodEnded: () -> Unit,
    onLogToday: () -> Unit,
) {
    val loggedPeriodToday = todayEntry?.flow?.isPeriod == true
    val contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = onLogToday,
            modifier = Modifier.weight(1f),
            contentPadding = contentPadding,
        ) {
            Icon(AppIcons.Pencil, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (todayEntry == null) "Log today" else "Edit today")
        }
        // Period button on the right, nearest the thumb.
        if (loggedPeriodToday && canEnd) {
            // Auto-log keeps logging the period until it's marked as ended.
            OutlinedButton(
                onClick = onPeriodEnded,
                modifier = Modifier.weight(1f),
                contentPadding = contentPadding,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CycleColors.period),
            ) {
                Icon(AppIcons.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Period ended")
            }
        } else if (!loggedPeriodToday) {
            Button(
                onClick = onPeriodStarted,
                modifier = Modifier.weight(1f),
                contentPadding = contentPadding,
                colors = ButtonDefaults.buttonColors(containerColor = CycleColors.period, contentColor = Color.White),
            ) {
                Icon(AppIcons.Drop, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (p?.onPeriod == true) "Still on period" else "Period started")
            }
        }
    }
}

@Composable
private fun CycleRing(day: Int?, progress: Float, color: Color, track: Color) {
    Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 6.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
            if (progress > 0f) {
                drawArc(color, -90f, 360f * progress, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(day?.toString() ?: "–", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("day", style = MaterialTheme.typography.labelSmall)
        }
    }
}

// ---------------------------------------------------------------- calendar

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MonthPager(
    modifier: Modifier,
    entries: Map<LocalDate, DayEntry>,
    marks: Marks,
    today: LocalDate,
    onDayClick: (LocalDate) -> Unit,
) {
    val base = remember(today.year, today.month) { YearMonth.from(today) }
    val pager = rememberPagerState(initialPage = PAGER_CENTER) { PAGER_CENTER * 2 }
    val scope = rememberCoroutineScope()
    val shown = base.plusMonths((pager.currentPage - PAGER_CENTER).toLong())
    val firstDayOfWeek = remember { WeekFields.of(Locale.getDefault()).firstDayOfWeek }

    // Fixed header heights let the grid size itself up front, so the whole calendar
    // (header, grid, legend) can be centred in whatever height is left.
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        // Never negative: in a very short window (split screen, pop-up view) a negative size would crash.
        val cell = minOf(maxWidth / 7, (maxHeight - MONTH_HEADER_HEIGHT - WEEKDAYS_HEIGHT - LEGEND_HEIGHT) / 6, 64.dp)
            .coerceAtLeast(0.dp)
        Column {
            Row(Modifier.fillMaxWidth().height(MONTH_HEADER_HEIGHT), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    shown.format(monthTitle),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f).padding(start = 4.dp),
                )
                if (shown != base) {
                    TextButton(onClick = { scope.launch { pager.animateScrollToPage(PAGER_CENTER) } }) { Text("Today") }
                }
                IconButton(onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } }) {
                    Icon(AppIcons.ChevronLeft, contentDescription = "Previous month")
                }
                IconButton(onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } }) {
                    Icon(AppIcons.ChevronRight, contentDescription = "Next month")
                }
            }
            Row(Modifier.height(WEEKDAYS_HEIGHT), verticalAlignment = Alignment.CenterVertically) {
                for (i in 0 until 7) {
                    Text(
                        firstDayOfWeek.plus(i.toLong()).getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            HorizontalPager(
                state = pager,
                modifier = Modifier.fillMaxWidth().height(cell * 6 + LEGEND_HEIGHT),
                verticalAlignment = Alignment.Top,
                beyondViewportPageCount = 1,
            ) { page ->
                MonthGrid(base.plusMonths((page - PAGER_CENTER).toLong()), firstDayOfWeek.value, cell, entries, marks, today, onDayClick)
            }
        }
    }
}

@Composable
private fun MonthGrid(
    month: YearMonth,
    firstDayOfWeek: Int,
    cell: Dp,
    entries: Map<LocalDate, DayEntry>,
    marks: Marks,
    today: LocalDate,
    onDayClick: (LocalDate) -> Unit,
) {
    val offset = (month.atDay(1).dayOfWeek.value - firstDayOfWeek + 7) % 7
    val length = month.lengthOfMonth()
    val rows = (offset + length + 6) / 7
    val dark = isDarkBackground()
    // Always sized for 6 rows (plus the legend) so nothing scrolls and the legend doesn't jump between months.
    Column {
        Column(Modifier.height(cell * 6)) {
            for (r in 0 until rows) {
                Row(Modifier.fillMaxWidth().height(cell)) {
                    for (c in 0 until 7) {
                        val day = r * 7 + c - offset + 1
                        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                            if (day in 1..length) {
                                val date = month.atDay(day)
                                DayCell(date, entries[date], marks, today, (cell - 6.dp).coerceAtLeast(0.dp), dark) { onDayClick(date) }
                            }
                        }
                    }
                }
            }
        }
        Legend(dark)
    }
}

private enum class DayKind { NONE, PERIOD, PREDICTED, FERTILE, OVULATION }

private fun DrawScope.drawDayMarker(kind: DayKind, dark: Boolean) {
    val boost = if (dark) 1.9f else 1f
    val w = 1.5.dp.toPx()
    val r = size.minDimension / 2 - w / 2
    when (kind) {
        DayKind.PERIOD -> drawCircle(CycleColors.period)
        DayKind.PREDICTED -> {
            drawCircle(CycleColors.period.copy(alpha = 0.10f * boost))
            drawCircle(
                CycleColors.period, r,
                style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 2.5.dp.toPx()))),
            )
        }
        DayKind.FERTILE -> drawCircle(CycleColors.fertile.copy(alpha = 0.16f * boost))
        DayKind.OVULATION -> {
            drawCircle(CycleColors.fertile.copy(alpha = 0.22f * boost))
            drawCircle(CycleColors.fertile, r, style = Stroke(w))
        }
        DayKind.NONE -> Unit
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    entry: DayEntry?,
    marks: Marks,
    today: LocalDate,
    diameter: Dp,
    dark: Boolean,
    onClick: () -> Unit,
) {
    val future = date.isAfter(today)
    val isToday = date == today
    val kind = when {
        entry?.flow?.isPeriod == true -> DayKind.PERIOD
        date in marks.predictedPeriod -> DayKind.PREDICTED
        date in marks.ovulation -> DayKind.OVULATION
        date in marks.fertile -> DayKind.FERTILE
        else -> DayKind.NONE
    }
    val textColor = when {
        kind == DayKind.PERIOD -> Color.White
        isToday -> MaterialTheme.colorScheme.primary
        future -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
        else -> MaterialTheme.colorScheme.onSurface
    }
    Box(
        Modifier
            .size(diameter)
            .clip(CircleShape)
            .drawBehind { drawDayMarker(kind, dark) }
            .clickable(enabled = !future, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            date.dayOfMonth.toString(),
            color = textColor,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (isToday || kind == DayKind.PERIOD) FontWeight.Bold else FontWeight.Normal,
        )
        if (isToday) {
            Box(
                Modifier.align(Alignment.BottomCenter).padding(bottom = diameter * 0.12f).size(4.dp)
                    .clip(CircleShape).background(if (kind == DayKind.PERIOD) Color.White else MaterialTheme.colorScheme.primary)
            )
        }
        val spotting = entry?.flow == FlowLevel.SPOTTING
        if (spotting || entry?.hasDetails == true) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(top = diameter * 0.14f, end = diameter * 0.14f).size(5.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            kind == DayKind.PERIOD -> Color.White
                            spotting -> CycleColors.period
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
            )
        }
    }
}

@Composable
private fun Legend(dark: Boolean) {
    Row(
        Modifier.fillMaxWidth().height(LEGEND_HEIGHT),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        LegendItem(DayKind.PERIOD, dark, "Period")
        LegendItem(DayKind.PREDICTED, dark, "Predicted")
        LegendItem(DayKind.FERTILE, dark, "Fertile")
        LegendItem(DayKind.OVULATION, dark, "Ovulation")
    }
}

@Composable
private fun LegendItem(kind: DayKind, dark: Boolean, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(12.dp).drawBehind { drawDayMarker(kind, dark) })
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
