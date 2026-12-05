package app.privatecycle

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import app.privatecycle.ui.CycleApp
import app.privatecycle.ui.CycleTheme
import app.privatecycle.ui.CycleViewModel
import app.privatecycle.ui.ThemeMode

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Always hide the app's content in the recent-apps switcher (Android 13+).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) setRecentsScreenshotEnabled(false)
        // Block screenshots, screen recording and screen sharing from the first frame. The
        // "Block screenshots" setting may turn this off below; it is on by default.
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        setContent {
            val vm: CycleViewModel = viewModel()
            val appearance = vm.appearance
            val blockScreenshots = vm.blockScreenshots
            DisposableEffect(blockScreenshots) {
                if (blockScreenshots) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                onDispose {}
            }
            val dark = when (appearance.mode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            // Keep status/navigation bar icons readable when the app theme differs from the system's.
            DisposableEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
                else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose {}
            }
            CycleTheme(appearance, dark) { CycleApp(vm) }
        }
    }

    override fun onResume() {
        super.onResume()
        // The app may be reopened on a later day: log the days of a period under way.
        ViewModelProvider(this)[CycleViewModel::class.java].autoLog()
    }
}
