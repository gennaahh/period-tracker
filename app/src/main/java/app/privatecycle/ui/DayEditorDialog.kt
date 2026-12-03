package app.privatecycle.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.privatecycle.data.DayEntry
import app.privatecycle.data.FlowLevel
import app.privatecycle.data.MOODS
import app.privatecycle.data.SYMPTOMS
import java.time.format.DateTimeFormatter

private val editorDate = DateTimeFormatter.ofPattern("EEEE d MMMM")

/** Bottom sheet to log a day. Changes are saved when it's closed (Done, swipe down or back). */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun DayEditorSheet(initial: DayEntry, onDone: (DayEntry) -> Unit) {
    var flow by rememberSaveable { mutableStateOf(initial.flow) }
    var symptoms by rememberSaveable { mutableStateOf(initial.symptoms.toList()) }
    var moods by rememberSaveable { mutableStateOf(initial.moods.toList()) }
    var note by rememberSaveable { mutableStateOf(initial.note) }
    val current = { initial.copy(flow = flow, symptoms = symptoms.toSet(), moods = moods.toSet(), note = note.trim()) }

    ModalBottomSheet(
        onDismissRequest = { onDone(current()) },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    initial.date.format(editorDate),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Button(onClick = { onDone(current()) }) { Text("Done") }
            }

            Label("Flow")
            Chips(FlowLevel.entries.map { it.label }, selected = setOf(flow.label)) { label ->
                flow = FlowLevel.entries.first { it.label == label }
            }
            Label("Symptoms")
            Chips(SYMPTOMS + symptoms.filterNot { it in SYMPTOMS }, symptoms.toSet()) { s ->
                symptoms = if (s in symptoms) symptoms - s else symptoms + s
            }
            Label("Mood")
            Chips(MOODS + moods.filterNot { it in MOODS }, moods.toSet()) { m ->
                moods = if (m in moods) moods - m else moods + m
            }
            Label("Note")
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
            )
            if (!initial.isEmpty) {
                TextButton(
                    onClick = { onDone(DayEntry(initial.date)) },
                    modifier = Modifier.padding(top = 8.dp),
                ) { Text("Clear this day", color = MaterialTheme.colorScheme.error) }
            }
        }
    }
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

@Composable
private fun Label(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
    )
}
