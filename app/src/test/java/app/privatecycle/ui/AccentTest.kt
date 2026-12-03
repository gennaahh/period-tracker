package app.privatecycle.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class AccentTest {
    @Test fun currentNamesRoundTrip() {
        Accent.entries.forEach { assertEquals(it, Accent.fromPref(it.name)) }
    }

    @Test fun accentsFromEarlierVersionsMapToClosestColour() {
        assertEquals(Accent.PINK, Accent.fromPref("ROSE"))
        assertEquals(Accent.PINK, Accent.fromPref("WALLPAPER"))
        assertEquals(Accent.ORANGE, Accent.fromPref("CORAL"))
        assertEquals(Accent.YELLOW, Accent.fromPref("AMBER"))
        assertEquals(Accent.GREEN, Accent.fromPref("TEAL"))
        assertEquals(Accent.BLUE, Accent.fromPref("OCEAN"))
        assertEquals(Accent.PURPLE, Accent.fromPref("LAVENDER"))
    }

    @Test fun missingOrUnknownFallsBackToDefault() {
        assertEquals(Accent.DEFAULT, Accent.fromPref(null))
        assertEquals(Accent.DEFAULT, Accent.fromPref("nonsense"))
    }
}
