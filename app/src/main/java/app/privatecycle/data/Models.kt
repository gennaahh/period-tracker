package app.privatecycle.data

import java.time.LocalDate

enum class FlowLevel(val label: String) {
    NONE("None"),
    SPOTTING("Spotting"),
    LIGHT("Light"),
    MEDIUM("Medium"),
    HEAVY("Heavy");

    /** Spotting is recorded but does not count as a period day. */
    val isPeriod: Boolean get() = ordinal >= LIGHT.ordinal
}

val SYMPTOMS = listOf(
    "Cramps", "Headache", "Bloating", "Tender breasts", "Acne",
    "Back pain", "Fatigue", "Nausea", "Cravings", "Insomnia",
)

val MOODS = listOf("Happy", "Calm", "Sensitive", "Irritable", "Anxious", "Sad")

data class DayEntry(
    val date: LocalDate,
    val flow: FlowLevel = FlowLevel.NONE,
    val symptoms: Set<String> = emptySet(),
    val moods: Set<String> = emptySet(),
    val note: String = "",
) {
    val isEmpty: Boolean
        get() = flow == FlowLevel.NONE && symptoms.isEmpty() && moods.isEmpty() && note.isBlank()

    val hasDetails: Boolean
        get() = symptoms.isNotEmpty() || moods.isNotEmpty() || note.isNotBlank()
}
