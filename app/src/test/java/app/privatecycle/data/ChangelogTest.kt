package app.privatecycle.data

import app.privatecycle.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChangelogTest {
    @Test
    fun newestEntryIsThisVersion() {
        assertEquals(
            "Add a Changelog entry for version ${BuildConfig.VERSION_NAME} (data/Changelog.kt)",
            BuildConfig.VERSION_NAME, Changelog.releases.first().version,
        )
    }

    @Test
    fun newestFirstWithChanges() {
        val versions = Changelog.releases.map { r -> r.version.split('.').map { it.toInt() } }
        val cmp = Comparator<List<Int>> { a, b ->
            a.zip(b).map { (x, y) -> x.compareTo(y) }.firstOrNull { it != 0 } ?: a.size.compareTo(b.size)
        }
        assertEquals(versions.sortedWith(cmp.reversed()), versions)
        assertEquals(versions.size, versions.toSet().size)
        assertTrue(Changelog.releases.all { r -> r.changes.isNotEmpty() })
        assertTrue(Changelog.releases.zipWithNext().all { (a, b) -> !a.date.isBefore(b.date) })
    }
}
