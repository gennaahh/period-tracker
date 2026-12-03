package app.privatecycle.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.privatecycle.data.DayEntry
import app.privatecycle.data.FlowLevel
import app.privatecycle.data.MOODS
import app.privatecycle.data.SYMPTOMS
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val editorDate = DateTimeFormatter.ofPattern("EEEE d MMMM")

private enum class LogSection { FLOW, SYMPTOMS, MOOD, NOTE }

/**
 * Bottom sheet to view and log a day. It opens as a compact summary; each section has its own
 * edit button that opens just that section. Changes are saved when it's closed (Done, swipe down or back).
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun DayEditorSheet(initial: DayEntry, onDone: (DayEntry) -> Unit) {
    var flow by rememberSaveable { mutableStateOf(initial.flow) }
    var symptoms by rememberSaveable { mutableStateOf(initial.symptoms.toList()) }
    var moods by rememberSaveable { mutableStateOf(initial.moods.toList()) }
    var note by rememberSaveable { mutableStateOf(initial.note) }
    // A new day starts with Flow open; a logged day opens as a read-only summary.
    var open by rememberSaveable { mutableStateOf(if (initial.isEmpty) LogSection.FLOW else null) }
    val current = { initial.copy(flow = flow, symptoms = symptoms.toSet(), moods = moods.toSet(), note = note.trim()) }
    fun toggle(s: LogSection) { open = if (open == s) null else s }

    ModalBottomSheet(
        onDismissRequest = { onDone(current()) },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
        ) {
            Column(Modifier.padding(start = 4.dp, bottom = 12.dp)) {
                Text(
                    initial.date.format(editorDate),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                relativeDay(initial.date)?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    Section(
                        icon = AppIcons.Drop,
                        tint = CycleColors.period,
                        title = "Flow",
                        summary = flow.takeIf { it != FlowLevel.NONE }?.label,
                        expanded = open == LogSection.FLOW,
                        onToggle = { toggle(LogSection.FLOW) },
                    ) {
                        Chips(FlowLevel.entries.map { it.label }, selected = setOf(flow.label)) { label ->
                            flow = FlowLevel.entries.first { it.label == label }
                            open = null // single choice: close once picked
                        }
                    }
                    SectionDivider()
                    Section(
                        icon = AppIcons.Pulse,
                        tint = MaterialTheme.colorScheme.primary,
                        title = "Symptoms",
                        summary = symptoms.takeIf { it.isNotEmpty() }?.joinToString(", "),
                        expanded = open == LogSection.SYMPTOMS,
                        onToggle = { toggle(LogSection.SYMPTOMS) },
                    ) {
                        Chips(SYMPTOMS + symptoms.filterNot { it in SYMPTOMS }, symptoms.toSet()) { s ->
                            symptoms = if (s in symptoms) symptoms - s else symptoms + s
                        }
                    }
                    SectionDivider()
                    Section(
                        icon = AppIcons.Smile,
                        tint = MaterialTheme.colorScheme.primary,
                        title = "Mood",
                        summary = moods.takeIf { it.isNotEmpty() }?.joinToString(", "),
                        expanded = open == LogSection.MOOD,
                        onToggle = { toggle(LogSection.MOOD) },
                    ) {
                        Chips(MOODS + moods.filterNot { it in MOODS }, moods.toSet()) { m ->
                            moods = if (m in moods) moods - m else moods + m
                        }
                    }
                    SectionDivider()
                    Section(
                        icon = AppIcons.Note,
                        tint = MaterialTheme.colorScheme.primary,
                        title = "Note",
                        summary = note.trim().takeIf { it.isNotEmpty() },
                        expanded = open == LogSection.NOTE,
                        onToggle = { toggle(LogSection.NOTE) },
                    ) {
                        val focus = remember { FocusRequester() }
                        OutlinedTextField(
                            value = note,
                            onValueChange = { note = it },
                            modifier = Modifier.fillMaxWidth().focusRequester(focus),
                            minLines = 2,
                        )
                        LaunchedEffect(Unit) { focus.requestFocus() }
                    }
                }
            }

            // Bottom bar: "Clear this day" on the left (logged days only), Done on the right.
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!initial.isEmpty) {
                    TextButton(onClick = { onDone(DayEntry(initial.date)) }) {
                        Icon(AppIcons.Trash, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Clear this day", color = MaterialTheme.colorScheme.error)
                    }
                }
                Spacer(Modifier.weight(1f))
                Button(onClick = { onDone(current()) }) { Text("Done") }
            }
        }
    }
}

private fun relativeDay(date: LocalDate): String? {
    val today = LocalDate.now()
    return when (date) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> null
    }
}

/** One row of the log: icon, title and current value, with an edit button that opens [content] below. */
@Composable
private fun Section(
    icon: ImageVector,
    tint: Color,
    title: String,
    summary: String?,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxWidth().animateContentSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(36.dp).clip(CircleShape).background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                if (expanded) {
                    Text(title, style = MaterialTheme.typography.titleSmall)
                } else {
                    Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        summary ?: "Not logged",
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (summary == null) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        else MaterialTheme.colorScheme.onSurface,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(onClick = onToggle) {
                Icon(
                    if (expanded) AppIcons.Check else AppIcons.Pencil,
                    contentDescription = if (expanded) "Done editing ${title.lowercase()}" else "Edit ${title.lowercase()}",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        if (expanded) {
            Box(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp)) { content() }
        }
    }
}

@Composable
private fun SectionDivider() {
    HorizontalDivider(Modifier.padding(start = 64.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Chips(options: List<String>, selected: Set<String>, onToggle: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { o ->
            FilterChip(selected = o in selected, onClick = { onToggle(o) }, label = { Text(o) })
        }
    }
}
