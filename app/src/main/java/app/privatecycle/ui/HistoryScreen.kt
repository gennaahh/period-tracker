package app.privatecycle.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.privatecycle.data.Cycle
import app.privatecycle.data.CycleMath
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

private val rowDate = DateTimeFormatter.ofPattern("d MMM yyyy")

@Composable
fun HistoryScreen(vm: CycleViewModel) {
    val today = LocalDate.now()
    val periods = remember(vm.entries) { CycleMath.periods(vm.entries.values) }
    val cycles = remember(periods) { CycleMath.cycles(periods).reversed() }
    val hasFullCycle = cycles.any { (it.length ?: 0) in 15..60 }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item { ScreenTitle("History") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile(if (hasFullCycle) "${CycleMath.averageCycleLength(periods)}" else "–", "Avg cycle", Modifier.weight(1f))
                StatTile(if (periods.isNotEmpty()) "${CycleMath.averagePeriodLength(periods)}" else "–", "Avg period", Modifier.weight(1f))
                StatTile("${periods.size}", "Periods", Modifier.weight(1f))
            }
        }
        if (cycles.isEmpty()) {
            item {
                Text(
                    "Logged periods will show up here.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 32.dp).fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            item {
                Text(
                    "Cycles",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 20.dp, bottom = 4.dp),
                )
            }
            val longest = cycles.maxOf { it.length ?: (ChronoUnit.DAYS.between(it.start, today).toInt() + 1) }.coerceAtLeast(30)
            items(cycles, key = { it.start.toString() }) { CycleRow(it, today, longest) }
        }
    }
}

@Composable
private fun StatTile(value: String, label: String, modifier: Modifier) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.large, modifier = modifier) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun CycleRow(cycle: Cycle, today: LocalDate, longest: Int) {
    val total = cycle.length ?: (ChronoUnit.DAYS.between(cycle.start, today).toInt() + 1)
    val rest = (total - cycle.periodLength).coerceAtLeast(0)
    Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(cycle.start.format(rowDate), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(100.dp))
        Box(Modifier.weight(1f).height(10.dp)) {
            Row(
                Modifier
                    .fillMaxWidth((total.toFloat() / longest).coerceIn(0.08f, 1f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(5.dp))
            ) {
                Box(Modifier.weight(cycle.periodLength.toFloat()).fillMaxHeight().background(CycleColors.period))
                if (rest > 0) {
                    Box(
                        Modifier.weight(rest.toFloat()).fillMaxHeight()
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                    )
                }
            }
        }
        Text(
            cycle.length?.let { "$it d" } ?: "now",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End,
            modifier = Modifier.width(52.dp),
        )
    }
}
