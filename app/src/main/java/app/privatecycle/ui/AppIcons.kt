package app.privatecycle.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * The app's own icon set: 24×24 SVG paths with rounded 1.8 strokes, drawn to match each other.
 * Colours come from the `Icon` tint, so every path is drawn in plain black here.
 */
object AppIcons {
    // Bottom bar. Selected variants fill in the "knobs" so the active tab reads heavier.
    val History = icon("History") {
        for ((i, y) in listOf(6f, 12f, 18f).withIndex()) {
            stroke(circle(5f, y, 1.6f))
            stroke("M9.5 ${y}H${if (i == 1) 16f else 20f}")
        }
    }
    val HistorySelected = icon("HistorySelected") {
        for ((i, y) in listOf(6f, 12f, 18f).withIndex()) {
            fill(circle(5f, y, 2.2f))
            stroke("M9.5 ${y}H${if (i == 1) 16f else 20f}", width = 2.2f)
        }
    }

    private const val CAL_BODY = "M6 4.5h12a3 3 0 0 1 3 3V18a3 3 0 0 1-3 3H6a3 3 0 0 1-3-3V7.5a3 3 0 0 1 3-3Z"
    private const val CAL_DROP = "M12 12.1c1.5 1.6 2.5 2.9 2.5 4.1a2.5 2.5 0 0 1-5 0c0-1.2 1-2.5 2.5-4.1Z"
    val Calendar = icon("Calendar") {
        stroke(CAL_BODY)
        stroke("M3 9.5h18")
        stroke("M8 2.75v3.5")
        stroke("M16 2.75v3.5")
        fill(CAL_DROP)
    }
    val CalendarSelected = icon("CalendarSelected") {
        stroke(CAL_BODY)
        fill("M3 10V7.5a3 3 0 0 1 3-3h12a3 3 0 0 1 3 3V10Z")
        stroke("M8 2.75v3.5")
        stroke("M16 2.75v3.5")
        fill(CAL_DROP)
    }

    // Sliders: three tracks with a knob each.
    private val sliders = listOf(6f to 8f, 12f to 16f, 18f to 10f)
    val Settings = icon("Settings") {
        for ((y, x) in sliders) {
            stroke("M4 ${y}H${x - 2.3f}")
            stroke("M${x + 2.3f} ${y}H20")
            stroke(circle(x, y, 2.3f))
        }
    }
    val SettingsSelected = icon("SettingsSelected") {
        for ((y, x) in sliders) {
            stroke("M4 ${y}H20")
            fill(circle(x, y, 3f))
        }
    }

    // Calendar header and quick actions.
    val ChevronLeft = icon("ChevronLeft") { stroke("M14.5 6l-6 6 6 6", width = 2f) }
    val ChevronRight = icon("ChevronRight") { stroke("M9.5 6l6 6-6 6", width = 2f) }
    val Drop = icon("Drop") { fill("M12 3c3.4 3.8 6.3 7.3 6.3 10.7a6.3 6.3 0 0 1-12.6 0C5.7 10.3 8.6 6.8 12 3Z") }
    val Pencil = icon("Pencil") {
        stroke("M4.5 19.5l.9-4.2L15.6 5.1a2 2 0 0 1 2.8 0l.5.5a2 2 0 0 1 0 2.8L8.7 18.6Z")
        stroke("M13.8 6.9l3.3 3.3")
    }

    // Day log sections.
    val Pulse = icon("Pulse") { stroke("M3 12.5h3.5l2.25-5.5 4 11 2.5-6.5 1.25 1H21") }
    val Smile = icon("Smile") {
        stroke(circle(12f, 12f, 9f))
        stroke("M8.5 14.25c.9 1.25 2.1 1.9 3.5 1.9s2.6-.65 3.5-1.9")
        fill(circle(9f, 10f, 1.15f))
        fill(circle(15f, 10f, 1.15f))
    }
    val Note = icon("Note") {
        stroke("M6.5 3.5h11a2 2 0 0 1 2 2v13a2 2 0 0 1-2 2h-11a2 2 0 0 1-2-2v-13a2 2 0 0 1 2-2Z")
        stroke("M8.5 8.5h7")
        stroke("M8.5 12h7")
        stroke("M8.5 15.5h4")
    }

    // Reminders.
    val Clock = icon("Clock") {
        stroke(circle(12f, 12f, 9f))
        stroke("M12 7.5V12l3 2")
    }
    val Bell = icon("Bell") {
        stroke("M6 16.5V11a6 6 0 0 1 12 0v5.5l1.5 1.5h-15Z")
        stroke("M10 20.5a2.1 2.1 0 0 0 4 0")
    }
    val Sprout = icon("Sprout") {
        stroke("M12 20.5V12")
        stroke("M12 12c0-4.1 2.6-6.6 7-6.6 0 4.3-2.6 6.6-7 6.6Z")
        stroke("M12 14.6c0-3.4-2.1-5.4-6.5-5.4 0 3.5 2.1 5.4 6.5 5.4Z")
    }

    // Settings rows.
    private const val TRAY = "M4.5 14v3.5a3 3 0 0 0 3 3h9a3 3 0 0 0 3-3V14"
    val Export = icon("Export") {
        stroke(TRAY)
        stroke("M12 15.5V3.75")
        stroke("M7.75 8L12 3.75 16.25 8")
    }
    val Import = icon("Import") {
        stroke(TRAY)
        stroke("M12 3.75V15.5")
        stroke("M7.75 11.25L12 15.5l4.25-4.25")
    }
    val Trash = icon("Trash") {
        stroke("M4 6.5h16")
        stroke("M9.25 6.5V5a1.5 1.5 0 0 1 1.5-1.5h2.5a1.5 1.5 0 0 1 1.5 1.5v1.5")
        stroke("M6 6.5l.85 12a2 2 0 0 0 2 1.85h6.3a2 2 0 0 0 2-1.85l.85-12")
        stroke("M10 10.5v6")
        stroke("M14 10.5v6")
    }
    val Shield = icon("Shield") {
        stroke("M12 3l7 2.75v5.5c0 4.4-2.9 8.1-7 9.5-4.1-1.4-7-5.1-7-9.5v-5.5Z")
        stroke("M9 12.2l2.1 2.1 3.9-4.1")
    }
    val EyeOff = icon("EyeOff") {
        stroke("M2.75 12S6.1 5.5 12 5.5 21.25 12 21.25 12 17.9 18.5 12 18.5 2.75 12 2.75 12Z")
        stroke(circle(12f, 12f, 3f))
        stroke("M4.5 4.5l15 15")
    }
    val Info = icon("Info") {
        stroke(circle(12f, 12f, 9f))
        stroke("M12 11v5.5")
        fill(circle(12f, 7.6f, 1.15f))
    }
    // Settings footer.
    val Globe = icon("Globe") {
        stroke(circle(12f, 12f, 9f))
        stroke("M3 12h18")
        stroke("M12 3c2.4 2.6 3.7 5.6 3.7 9s-1.3 6.4-3.7 9c-2.4-2.6-3.7-5.6-3.7-9S9.6 5.6 12 3Z")
    }
    val GitHub = icon("GitHub") {
        fill(
            "M12 .3a12 12 0 0 0-3.8 23.38c.6.12.83-.26.83-.57L9 21.07c-3.34.72-4.04-1.61-4.04-1.61-.55-1.39-1.34-1.76-1.34-1.76" +
                "-1.08-.74.09-.73.09-.73 1.2.09 1.83 1.24 1.83 1.24 1.07 1.83 2.81 1.3 3.5 1 .1-.78.42-1.31.76-1.61" +
                "-2.67-.3-5.47-1.33-5.47-5.93 0-1.31.47-2.38 1.24-3.22-.14-.3-.54-1.52.1-3.18 0 0 1-.32 3.3 1.23a11.5 11.5 0 0 1 6 0" +
                "c2.28-1.55 3.29-1.23 3.29-1.23.64 1.66.24 2.88.12 3.18a4.65 4.65 0 0 1 1.23 3.22c0 4.61-2.8 5.63-5.48 5.92" +
                ".42.36.81 1.1.81 2.22l-.01 3.29c0 .31.2.69.82.57A12 12 0 0 0 12 .3Z"
        )
    }
    val Share = icon("Share") {
        stroke(circle(17.5f, 5.5f, 2.5f))
        stroke(circle(6.5f, 12f, 2.5f))
        stroke(circle(17.5f, 18.5f, 2.5f))
        stroke("M8.7 10.7l6.6-3.9")
        stroke("M8.7 13.3l6.6 3.9")
    }
    // A four-point sparkle, for "What's new".
    val Sparkle = icon("Sparkle") {
        stroke("M11 3.5c.6 4.1 2.4 5.9 6.5 6.5-4.1.6-5.9 2.4-6.5 6.5-.6-4.1-2.4-5.9-6.5-6.5 4.1-.6 5.9-2.4 6.5-6.5Z")
        stroke("M18.5 15.5v5")
        stroke("M16 18h5")
    }
    val Check = icon("Check") { stroke("M5 12.5l4.75 4.75L19 7.25", width = 2.6f) }
}

private fun icon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply(block).build()

private val ink = SolidColor(Color.Black)

private fun ImageVector.Builder.stroke(d: String, width: Float = 1.8f) {
    addPath(
        addPathNodes(d),
        stroke = ink,
        strokeLineWidth = width,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    )
}

private fun ImageVector.Builder.fill(d: String) {
    addPath(addPathNodes(d), pathFillType = PathFillType.EvenOdd, fill = ink)
}

private fun circle(cx: Float, cy: Float, r: Float) =
    "M${cx - r} ${cy}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0Z"
