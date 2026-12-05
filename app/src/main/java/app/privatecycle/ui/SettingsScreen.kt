package app.privatecycle.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.RadioButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.privatecycle.data.DayEntry
import app.privatecycle.data.LogMode
import app.privatecycle.data.ReminderSettings
import app.privatecycle.data.Reminders
import app.privatecycle.reminders.Notifier
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit

@Composable
fun SettingsScreen(vm: CycleViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appVersion = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull()
    }

    // The file is picked first, then the passphrase is asked for. Passphrases are never stored.
    var exportUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var importUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var pendingImport by remember { mutableStateOf<List<DayEntry>?>(null) }
    var busy by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<Pair<String, String>?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var pickPeriodDays by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }
    var notificationsBlocked by remember { mutableStateOf(false) }
    var confirmAllowScreenshots by remember { mutableStateOf(false) }
    var editBaseline by remember { mutableStateOf(false) }
    var showChangelog by rememberSaveable { mutableStateOf(false) }

    // Turning a reminder on asks for the notification permission first (Android 13+).
    var pendingReminders by remember { mutableStateOf<ReminderSettings?>(null) }
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val wanted = pendingReminders
        pendingReminders = null
        if (granted && Notifier.canPost(context)) wanted?.let(vm::updateReminders) else notificationsBlocked = true
    }
    fun changeReminders(new: ReminderSettings) {
        val old = vm.reminders
        val turningOn = (new.period && !old.period) || (new.fertile && !old.fertile) ||
            (new.dailyLog && !old.dailyLog) || (new.backup && !old.backup)
        when {
            !turningOn || Notifier.canPost(context) -> vm.updateReminders(new)
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED -> {
                pendingReminders = new
                askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            else -> notificationsBlocked = true
        }
    }

    val createDoc = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { exportUri = it }
    val openDoc = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { importUri = it }

    fun discard(uri: Uri) {
        runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        ScreenTitle("Settings")

        Section("Appearance") {
            AppearanceSettings(vm.appearance, vm::updateAppearance)
        }

        Section("Logging") {
            LogModeTiles(vm.logMode, vm::updateLogMode)
        }

        Section("Reminders") {
            val r = vm.reminders
            SwitchRow(
                icon = AppIcons.Drop,
                title = "Period",
                subtitle = if (r.period) Reminders.periodLabel(r.periodDaysBefore) else "Before it's due",
                subtitleIsValue = r.period,
                checked = r.period,
                onCheckedChange = { changeReminders(r.copy(period = it)) },
                onClick = { if (r.period) pickPeriodDays = true else changeReminders(r.copy(period = true)) },
            )
            RowDivider()
            SwitchRow(AppIcons.Sprout, "Fertile window", "When it starts", checked = r.fertile) {
                changeReminders(r.copy(fertile = it))
            }
            RowDivider()
            SwitchRow(AppIcons.Pencil, "Log today", "If the day isn't logged yet", checked = r.dailyLog) {
                changeReminders(r.copy(dailyLog = it))
            }
            RowDivider()
            SwitchRow(AppIcons.Export, "Backup", "Weekly while one is overdue", checked = r.backup) {
                changeReminders(r.copy(backup = it))
            }
            if (r.anyOn) {
                RowDivider()
                SettingsRow(AppIcons.Clock, "Time", r.time.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))) {
                    pickTime = true
                }
                RowDivider()
                SettingsRow(AppIcons.Bell, "Send a test") {
                    if (!Notifier.postTest(context)) notificationsBlocked = true
                }
            }
        }

        Section("Privacy") {
            SwitchRow(
                icon = AppIcons.EyeOff,
                title = "Block screenshots",
                subtitle = if (vm.blockScreenshots) "And screen recording & sharing" else "Screenshots allowed",
                checked = vm.blockScreenshots,
            ) { block -> if (block) vm.updateBlockScreenshots(true) else confirmAllowScreenshots = true }
        }

        Section("Data") {
            val b = vm.baseline
            SettingsRow(
                icon = AppIcons.Pulse,
                title = "Your usual cycle",
                subtitle = listOfNotNull(
                    b.cycle?.let { "${days(it)} cycle" },
                    b.period?.let { "${days(it)} period" },
                ).joinToString(" · ").ifEmpty { "Used until periods are logged" },
            ) { editBaseline = true }
            RowDivider()
            val last = vm.lastBackup
            val lastText = when {
                last == null -> "Never backed up"
                last == LocalDate.now() -> "Last backup today"
                else -> "Last backup ${days(ChronoUnit.DAYS.between(last, LocalDate.now()).toInt())} ago"
            }
            SettingsRow(
                icon = AppIcons.Export,
                title = "Export backup",
                subtitle = lastText,
                subtitleColor = if (vm.backupOverdue) MaterialTheme.colorScheme.error else null,
                enabled = busy == null,
            ) { createDoc.launch("cycle-backup-${LocalDate.now()}.pcbak") }
            RowDivider()
            SettingsRow(AppIcons.Import, "Import backup", "Restore from a backup file", enabled = busy == null) {
                openDoc.launch(arrayOf("*/*"))
            }
            RowDivider()
            SettingsRow(
                icon = AppIcons.Trash,
                title = "Delete all data",
                tint = MaterialTheme.colorScheme.error,
            ) { confirmDelete = true }
        }

        Section("About") {
            SettingsRow(AppIcons.Shield, "Private by design", "Offline · no accounts · no cloud") {
                info = "Private by design" to
                    "• Data is stored only on this phone, where other apps can't read it.\n" +
                    "• The app has no internet permission, so Android blocks it from sending anything.\n" +
                    "• Google and Samsung cloud backups are off for this app.\n" +
                    "• Backups are encrypted with your passphrase (AES-256). Without it, nobody can open them, including you.\n" +
                    (if (vm.blockScreenshots) "• Screenshots are blocked and the app is hidden in recent apps.\n"
                    else "• The app is hidden in recent apps. Screenshots are allowed (Settings → Privacy).\n") +
                    "• Reminders only say \"Reminder\" on the lock screen."
            }
            RowDivider()
            SettingsRow(AppIcons.Info, "About predictions", "Estimates, not contraception") {
                info = "About predictions" to
                    "Next period = last start + your average cycle (last 6 cycles). Until you've logged enough, your answers under Data → Your usual cycle are used, or 28-day cycles and 5-day periods.\n\n" +
                    "Ovulation is estimated 14 days before the next period; the fertile window is the 5 days before it plus the day after.\n\n" +
                    "These are estimates only. Don't rely on them for contraception."
            }
            RowDivider()
            SettingsRow(AppIcons.Sparkle, "What's new", "Changes in each version") { showChangelog = true }
            RowDivider()
            // The app never goes online, so updates are downloaded from the website by the user.
            SettingsRow(AppIcons.Import, "Version ${appVersion ?: "?"}", "Get updates on the website") {
                openUrl(context, WEBSITE_URL)
            }
        }

        Footer()
    }

    // ------------------------------------------------------------ dialogs

    exportUri?.let { uri ->
        PassphraseDialog(
            title = "Protect your backup",
            body = "You'll need this passphrase to restore.",
            confirm = true,
            confirmLabel = "Encrypt & save",
            onDismiss = { discard(uri); exportUri = null },
            onConfirm = { pass ->
                exportUri = null
                busy = "Encrypting…"
                scope.launch {
                    val result = vm.exportBackup(uri, pass)
                    busy = null
                    message = result.fold(
                        onSuccess = { "Backup saved." },
                        onFailure = { discard(uri); "Backup failed: ${it.message}" },
                    )
                }
            },
        )
    }

    importUri?.let { uri ->
        PassphraseDialog(
            title = "Unlock backup",
            body = "Enter the backup's passphrase.",
            confirm = false,
            confirmLabel = "Unlock",
            onDismiss = { importUri = null },
            onConfirm = { pass ->
                importUri = null
                busy = "Decrypting…"
                scope.launch {
                    vm.readBackup(uri, pass)
                        .onSuccess { pendingImport = it }
                        .onFailure { message = it.message ?: "Import failed." }
                    busy = null
                }
            },
        )
    }

    pendingImport?.let { list ->
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text("Restore backup?") },
            text = { Text("Replaces the ${days(vm.entries.size)} in the app with ${days(list.size)} from the backup.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.replaceAll(list)
                    pendingImport = null
                    message = "Backup restored."
                }) { Text("Restore") }
            },
            dismissButton = { TextButton(onClick = { pendingImport = null }) { Text("Cancel") } },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete everything?") },
            text = { Text("All logged days and your usual cycle answers will be erased from this phone. Exported backups are not affected.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteAll()
                    confirmDelete = false
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }

    if (showChangelog) {
        ChangelogDialog(onDismiss = { showChangelog = false })
    }

    if (editBaseline) {
        OnboardingDialog(initial = vm.baseline, showIntro = false) { answers ->
            answers?.let(vm::updateBaseline)
            editBaseline = false
        }
    }

    if (confirmAllowScreenshots) {
        AlertDialog(
            onDismissRequest = { confirmAllowScreenshots = false },
            title = { Text("Allow screenshots?") },
            text = {
                Text(
                    "Blocking is safer. With it off:\n\n" +
                        "• Screenshots go to your Gallery, which often syncs them to Google Photos or Samsung Cloud automatically.\n" +
                        "• Screen recording, screen sharing and casting can show your data.\n" +
                        "• Assistants such as Circle to Search or Gemini can read what's on screen.\n\n" +
                        "Delete screenshots you no longer need, and turn blocking back on when you're done."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.updateBlockScreenshots(false)
                    confirmAllowScreenshots = false
                }) { Text("I understand, allow") }
            },
            dismissButton = { TextButton(onClick = { confirmAllowScreenshots = false }) { Text("Keep blocked") } },
        )
    }

    if (pickPeriodDays) {
        AlertDialog(
            onDismissRequest = { pickPeriodDays = false },
            title = { Text("Period reminder") },
            text = {
                Column {
                    Reminders.PERIOD_DAY_CHOICES.forEach { d ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.small)
                                .clickable {
                                    vm.updateReminders(vm.reminders.copy(periodDaysBefore = d))
                                    pickPeriodDays = false
                                },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = vm.reminders.periodDaysBefore == d, onClick = null, modifier = Modifier.padding(12.dp))
                            Text(Reminders.periodLabel(d), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickPeriodDays = false }) { Text("Cancel") } },
        )
    }

    if (pickTime) {
        ReminderTimeDialog(
            initial = vm.reminders,
            onDismiss = { pickTime = false },
            onConfirm = { h, m ->
                vm.updateReminders(vm.reminders.copy(hour = h, minute = m))
                pickTime = false
            },
        )
    }

    if (notificationsBlocked) {
        AlertDialog(
            onDismissRequest = { notificationsBlocked = false },
            title = { Text("Notifications are off") },
            text = { Text("Allow notifications for Cycle to get reminders.") },
            confirmButton = {
                TextButton(onClick = {
                    notificationsBlocked = false
                    context.startActivity(
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    )
                }) { Text("Open settings") }
            },
            dismissButton = { TextButton(onClick = { notificationsBlocked = false }) { Text("Cancel") } },
        )
    }

    info?.let { (title, body) ->
        AlertDialog(
            onDismissRequest = { info = null },
            title = { Text(title) },
            text = { Text(body) },
            confirmButton = { TextButton(onClick = { info = null }) { Text("OK") } },
            // The full policy (app + website) lives on the website; it opens in the browser.
            dismissButton = if (title == "Private by design") {
                { TextButton(onClick = { openUrl(context, PRIVACY_URL) }) { Text("Privacy policy") } }
            } else null,
        )
    }

    busy?.let { text ->
        Dialog(
            onDismissRequest = {},
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        ) {
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Row(Modifier.padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator()
                    Spacer(Modifier.width(16.dp))
                    Text(text)
                }
            }
        }
    }

    message?.let { text ->
        AlertDialog(
            onDismissRequest = { message = null },
            text = { Text(text) },
            confirmButton = { TextButton(onClick = { message = null }) { Text("OK") } },
        )
    }
}

// ---------------------------------------------------------------- footer

private const val REPO_URL = "https://github.com/gennaahh/period-tracker"
private const val WEBSITE_URL = "https://cycle-period-tracker.netlify.app"
private const val PRIVACY_URL = "$WEBSITE_URL/privacy"

private fun openUrl(context: Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
}

/** Website, GitHub and share-link icons. Links open in the browser; the app itself stays offline. */
@Composable
private fun Footer() {
    val context = LocalContext.current
    Row(
        Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        IconButton(onClick = { openUrl(context, WEBSITE_URL) }) {
            Icon(AppIcons.Globe, contentDescription = "Open website", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = { openUrl(context, REPO_URL) }) {
            Icon(AppIcons.GitHub, contentDescription = "Open on GitHub", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = {
            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, WEBSITE_URL)
            runCatching { context.startActivity(Intent.createChooser(send, null)) }
        }) {
            Icon(AppIcons.Share, contentDescription = "Share link", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ---------------------------------------------------------------- appearance

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppearanceSettings(a: Appearance, onChange: (Appearance) -> Unit) {
    Column(Modifier.padding(16.dp)) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            ThemeMode.entries.forEachIndexed { i, mode ->
                SegmentedButton(
                    selected = a.mode == mode,
                    onClick = { onChange(a.copy(mode = mode)) },
                    shape = SegmentedButtonDefaults.itemShape(i, ThemeMode.entries.size),
                ) { Text(mode.label) }
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
                .clip(MaterialTheme.shapes.small)
                .clickable(enabled = a.mode != ThemeMode.LIGHT) { onChange(a.copy(pureBlack = !a.pureBlack)) }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("True black", style = MaterialTheme.typography.bodyLarge)
                Text(
                    if (a.mode == ThemeMode.LIGHT) "Used in dark mode" else "Pure black dark mode for AMOLED",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = a.pureBlack,
                onCheckedChange = { onChange(a.copy(pureBlack = it)) },
                enabled = a.mode != ThemeMode.LIGHT,
            )
        }
        Text(
            "Accent",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(top = 16.dp, bottom = 10.dp),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Accent.entries.forEach { accent ->
                AccentSwatch(accent, selected = a.accent == accent) { onChange(a.copy(accent = accent)) }
            }
        }
    }
}

@Composable
private fun AccentSwatch(accent: Accent, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(accent.palette.swatch)
            .then(if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(
                AppIcons.Check,
                contentDescription = accent.label,
                tint = accent.palette.onSwatch,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

// ---------------------------------------------------------------- logging

/** One tile per [LogMode]; the active one is drawn in the accent colour. */
@Composable
private fun LogModeTiles(selected: LogMode, onSelect: (LogMode) -> Unit) {
    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LogMode.entries.forEach { mode ->
            val active = mode == selected
            val colors = MaterialTheme.colorScheme
            Surface(
                selected = active,
                onClick = { onSelect(mode) },
                shape = MaterialTheme.shapes.medium,
                color = if (active) colors.primaryContainer else colors.surfaceContainerHigh,
                border = if (active) BorderStroke(2.dp, colors.primary) else null,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text(
                        mode.title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (active) colors.onPrimaryContainer else colors.onSurface,
                    )
                    Text(
                        mode.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (active) colors.onPrimaryContainer else colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------- building blocks

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 8.dp),
    )
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
    ) {
        Column { content() }
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    tint: Color? = null,
    subtitleColor: Color? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint ?: MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = tint ?: MaterialTheme.colorScheme.onSurface)
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = subtitleColor ?: MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    subtitleIsValue: Boolean = false,
    onClick: (() -> Unit)? = null,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { (onClick ?: { onCheckedChange(!checked) })() }
            .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (subtitleIsValue) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                // A tappable value (e.g. "2 days before") gets a small pencil so it reads as editable.
                if (subtitleIsValue && onClick != null) {
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        AppIcons.Pencil,
                        contentDescription = "Change",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderTimeDialog(initial: ReminderSettings, onDismiss: () -> Unit, onConfirm: (Int, Int) -> Unit) {
    val context = LocalContext.current
    val state = rememberTimePickerState(initial.hour, initial.minute, is24Hour = DateFormat.is24HourFormat(context))
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { TimePicker(state) },
        confirmButton = { TextButton(onClick = { onConfirm(state.hour, state.minute) }) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun RowDivider() {
    HorizontalDivider(Modifier.padding(start = 56.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
}

@Composable
private fun PassphraseDialog(
    title: String,
    body: String,
    confirm: Boolean,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var pass by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    val error = when {
        confirm && pass.isNotEmpty() && pass.length < 8 -> "At least 8 characters"
        confirm && repeat.isNotEmpty() && repeat != pass -> "Passphrases don't match"
        else -> null
    }
    val valid = if (confirm) pass.length >= 8 && pass == repeat else pass.isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(body)
                OutlinedTextField(
                    value = pass,
                    onValueChange = { pass = it },
                    label = { Text("Passphrase") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (confirm) {
                    OutlinedTextField(
                        value = repeat,
                        onValueChange = { repeat = it },
                        label = { Text("Repeat") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(pass) }, enabled = valid) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
