package app.privatecycle.ui

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

private enum class Tab(val label: String, val selectedIcon: ImageVector, val icon: ImageVector) {
    HISTORY("History", Icons.AutoMirrored.Filled.List, Icons.AutoMirrored.Outlined.List),
    CALENDAR("Calendar", Icons.Filled.DateRange, Icons.Outlined.DateRange),
    SETTINGS("Settings", Icons.Filled.Settings, Icons.Outlined.Settings),
}

@Composable
fun CycleApp(vm: CycleViewModel) {
    // Calendar sits in the middle of the bar but is what the app opens on.
    var tab by rememberSaveable { mutableStateOf(Tab.CALENDAR) }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = {
                            BadgedBox(badge = { if (t == Tab.SETTINGS && vm.backupOverdue) Badge() }) {
                                Icon(if (tab == t) t.selectedIcon else t.icon, contentDescription = null)
                            }
                        },
                        label = { Text(t.label) },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            val loadError = vm.loadError
            when {
                loadError != null -> Column(Modifier.padding(24.dp)) {
                    Text("Couldn't read your data", style = MaterialTheme.typography.titleLarge)
                    Text("Nothing was changed. $loadError", modifier = Modifier.padding(top = 8.dp))
                }
                !vm.loaded -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                else -> Crossfade(targetState = tab, label = "tab") { t ->
                    when (t) {
                        Tab.HISTORY -> HistoryScreen(vm)
                        Tab.CALENDAR -> HomeScreen(vm)
                        Tab.SETTINGS -> SettingsScreen(vm)
                    }
                }
            }
        }
    }
}
