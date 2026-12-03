package app.privatecycle.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.privatecycle.data.Baseline
import app.privatecycle.data.CycleMath
import java.time.LocalDate

private const val DAY_MILLIS = 86_400_000L
private const val INTRO = 0
private const val LAST_START = 1
private const val CYCLE = 2
private const val PERIOD = 3

/**
 * A short welcome, then three questions (last period start, usual cycle length, usual period length)
 * so predictions can start before anything is logged. Every question can be answered "Not sure".
 *
 * [onDone] gets the answers, or null when skipped or cancelled. With [showIntro] false (opened
 * from Settings) it starts at the first question and the last button says "Save".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingDialog(initial: Baseline, showIntro: Boolean, onDone: (Baseline?) -> Unit) {
    val today = remember { LocalDate.now() }
    val first = if (showIntro) INTRO else LAST_START
    var step by rememberSaveable { mutableIntStateOf(first) }
    var cycle by rememberSaveable { mutableStateOf(initial.cycle) }
    var period by rememberSaveable { mutableStateOf(initial.period) }
    // Shown in the steppers; only saved when the user taps Next rather than "Not sure".
    var cycleShown by rememberSaveable { mutableIntStateOf(initial.cycle ?: CycleMath.DEFAULT_CYCLE) }
    var periodShown by rememberSaveable { mutableIntStateOf(initial.period ?: CycleMath.DEFAULT_PERIOD) }

    val dateState = rememberDatePickerState(
        initialSelectedDateMillis = initial.lastStart?.let { it.toEpochDay() * DAY_MILLIS },
        yearRange = (today.year - 1)..today.year,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= today.toEpochDay() * DAY_MILLIS
            override fun isSelectableYear(year: Int) = year <= today.year
        },
    )
    val lastStart = dateState.selectedDateMillis?.let { LocalDate.ofEpochDay(Math.floorDiv(it, DAY_MILLIS)) }

    fun finish() = onDone(Baseline(lastStart, cycle, period))
    fun next() {
        if (step == PERIOD) finish() else step += 1
    }

    Dialog(
        onDismissRequest = { onDone(null) },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false),
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.padding(16.dp).widthIn(max = 420.dp).fillMaxWidth(),
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = 24.dp)) {
                val padded = Modifier.padding(horizontal = 24.dp)
                when (step) {
                    INTRO -> Intro(padded)
                    LAST_START -> {
                        Question(padded, 1, "When did your last period start?")
                        DatePicker(
                            state = dateState,
                            title = null,
                            headline = null,
                            showModeToggle = false,
                            colors = DatePickerDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                        )
                    }
                    CYCLE -> {
                        Question(padded, 2, "How long is your cycle usually?")
                        Text(
                            "From the first day of one period to the first day of the next",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = padded.padding(top = 4.dp),
                        )
                        Stepper(cycleShown, Baseline.CYCLE_RANGE) { cycleShown = it }
                    }
                    PERIOD -> {
                        Question(padded, 3, "How many days does your period last?")
                        Stepper(periodShown, Baseline.PERIOD_RANGE) { periodShown = it }
                    }
                }

                Row(
                    padded.fillMaxWidth().padding(top = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    when {
                        step == INTRO -> TextButton(onClick = { onDone(null) }) { Text("Skip") }
                        step > first -> TextButton(onClick = { step-- }) { Text("Back") }
                        else -> TextButton(onClick = { onDone(null) }) { Text("Cancel") }
                    }
                    Spacer(Modifier.weight(1f))
                    if (step != INTRO) {
                        TextButton(onClick = {
                            when (step) {
                                LAST_START -> dateState.selectedDateMillis = null
                                CYCLE -> cycle = null
                                PERIOD -> period = null
                            }
                            next()
                        }) { Text("Not sure") }
                    }
                    Button(
                        enabled = step != LAST_START || lastStart != null,
                        onClick = {
                            when (step) {
                                CYCLE -> cycle = cycleShown
                                PERIOD -> period = periodShown
                            }
                            next()
                        },
                    ) {
                        Text(
                            when (step) {
                                INTRO -> "Start"
                                PERIOD -> if (showIntro) "Done" else "Save"
                                else -> "Next"
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Intro(modifier: Modifier) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(64.dp).clip(CircleShape).background(CycleColors.period.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(AppIcons.Drop, contentDescription = null, tint = CycleColors.period, modifier = Modifier.size(32.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text("Welcome to Cycle", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text(
            "A private period tracker. Your data never leaves this phone.",
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Answer 3 quick questions to get predictions right away.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Question(modifier: Modifier, number: Int, text: String) {
    Column(modifier) {
        Text("$number of 3", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun Stepper(value: Int, range: IntRange, onChange: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilledTonalIconButton(onClick = { onChange(value - 1) }, enabled = value > range.first) {
            Text("−", style = MaterialTheme.typography.titleLarge)
        }
        Text(
            days(value),
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 140.dp),
        )
        FilledTonalIconButton(onClick = { onChange(value + 1) }, enabled = value < range.last) {
            Text("+", style = MaterialTheme.typography.titleLarge)
        }
    }
}
