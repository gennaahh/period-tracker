# Cycle: a private, offline period tracker

An Android app that keeps all data on the phone. There's no server, no account and no internet.

## Download

**[⬇ Download from the website](https://cycle-period-tracker.netlify.app)**: open it on your Android phone and tap *Download APK* to get the latest version directly.

Or get it from GitHub: [latest release](https://github.com/gennaahh/period-tracker/releases/latest).

Cycle is **Android only** (Android 8.0 or newer). There's no iPhone version, and it isn't on the Play Store.

To install:
1. On your Android phone, tap *Download APK* on the [website](https://cycle-period-tracker.netlify.app), or download `Cycle-<version>.apk` under *Assets* on the [latest release](https://github.com/gennaahh/period-tracker/releases/latest).
2. Open the downloaded file. When Android asks, allow your browser or file manager to "Install unknown apps". You can turn that off again afterwards.

Install blocked on a Samsung phone? *Auto Blocker* may be on (it's off by default). Turn it off in *Settings → Security and privacy → Auto Blocker* while installing.

**Updates:** the app never goes online, so it can't update itself or tell you about new versions. To check, tap *Settings → About → Version* (it opens the [website](https://cycle-period-tracker.netlify.app)), then download and install the new APK over the old one. Your data stays.

Optional: [Obtainium](https://github.com/ImranR98/Obtainium) can check GitHub for new versions and notify you. Add `https://github.com/gennaahh/period-tracker` in Obtainium. Cycle itself stays offline, but Obtainium contacts GitHub regularly to check.

<a href="https://cycle-period-tracker.netlify.app/#install"><img src="https://raw.githubusercontent.com/ImranR98/Obtainium/main/assets/graphics/badge_obtainium.png" height="60" alt="Get it on Obtainium"></a>

<p>
  <img src="docs/screenshots/calendar-light.png" width="180" alt="Calendar, light">
  <img src="docs/screenshots/calendar-true-black.png" width="180" alt="Calendar, true black">
  <img src="docs/screenshots/log-day.png" width="180" alt="Logging a day">
  <img src="docs/screenshots/history.png" width="180" alt="History">
  <img src="docs/screenshots/settings.png" width="180" alt="Settings">
</p>

## Privacy guarantees (and where they come from)

Privacy policy: https://cycle-period-tracker.netlify.app/privacy

| Guarantee | How |
|---|---|
| Can't send data anywhere | `INTERNET` permission is **not** requested and is actively stripped from any library (`AndroidManifest.xml`, `tools:node="remove"`). Android blocks all network access for apps without it. Verify on the phone: *Settings → Apps → Cycle → Permissions* lists only Notifications (and, under special access, Alarms & reminders). The GitHub links in Settings open in your browser; the app itself never connects. |
| Not copied to Google/Samsung cloud | `allowBackup="false"` + `data_extraction_rules.xml` excluding everything |
| Other apps can't read it | Stored in the app's private internal storage (`files/cycle_data.json`), protected by Android's file-based encryption |
| Not visible in screenshots/recents | `FLAG_SECURE` on the window (on by default; can be turned off in Settings → Privacy after a warning). Hidden in recent apps either way on Android 13+ (`setRecentsScreenshotEnabled(false)`) |
| No trackers | Only AndroidX/Compose libraries, no analytics/crash/ads SDKs |

## Features
- Calendar (swipe between months, fits on one screen) with logged periods, predicted periods, estimated fertile window and ovulation
- A short intro on first open asks when your last period started and your usual cycle and period length, so predictions work before anything is logged (change the answers in *Settings → Data → Your usual cycle*)
- Per-day log: flow (spotting → heavy), symptoms, mood, note
- One tap to mark "Period started" or edit today
- Logging modes (*Settings → Logging*): **Manual** (log every day by hand), **Auto until predicted end** (default: after a period day is logged, the following days are logged for you up to the predicted end, or until you tap "Period ended") and **Auto until you end it** (days are logged until you tap "Period ended", at most 14)
- History: every cycle with period and cycle length, averages, most frequent symptoms
- **Encrypted backup export / import** (see below)
- Optional reminders (all off by default): upcoming period (on the day or up to 3 days before; tap the row to change), fertile window, daily log, overdue backup, at a time you choose, on time without changing battery settings. "Send a test" checks that notifications get through. The lock screen only shows "Reminder".
- Themes: Auto / Light / Dark, an optional true-black (AMOLED) mode, and seven accent colours (pink, red, orange, yellow, green, blue, purple) tuned for both light and dark
- *What's new* after each update (also in *Settings → About*), with every version's changes
- Screenshot blocking on by default (*Settings → Privacy*); turning it off asks you to confirm first

## Backups
*Settings → Data → Export backup* asks where to save the file (phone storage, SD card or USB drive) and then for a passphrase.

- Format: AES-256-GCM, key derived from the passphrase with PBKDF2-HMAC-SHA256 (310,000 iterations, random salt). See `data/BackupCrypto.kt`.
- A wrong passphrase or a modified file is detected and rejected. Nothing changes until you confirm the restore.
- **Import** replaces the app's current data with the backup's contents after confirmation. Use this when moving to a new phone.
- Forgetting the passphrase means that backup can't be recovered. That's the point of the encryption.
- Smart Switch and Google backup will **not** transfer this app's data (by design). To move to a new phone: export, copy the file over, install the app, then import.

## Build from source (≈15 minutes the first time)
Most people should use the [download](#download) above. To build it yourself:

1. Install [Android Studio](https://developer.android.com/studio) and open this `PrivateCycle` folder. Accept the SDK license prompts and let it sync.
2. **Build → Build App Bundle(s)/APK(s) → Build APK(s).** Output: `app/build/outputs/apk/debug/app-debug.apk`
   (or for a smaller, optimized build: `./gradlew assembleRelease` → `app/build/outputs/apk/release/app-release.apk`).
3. Install on your phone, either way:
   - **USB:** enable *Developer options → USB debugging*, plug in, press ▶ Run in Android Studio; or
   - **File:** copy the APK to the phone, open it in *My Files*, and allow "Install unknown apps" for My Files when asked. You can turn that permission off again afterwards.
4. Samsung's "Auto Blocker" (Settings → Security and privacy) blocks sideloading. Turn it off temporarily if it's on.

**Signing and updates:** release builds use the signing key named in `keystore.properties`, plus the `.jks` file it points to. Both are **deliberately not in this repository**. Without them the build falls back to the debug key, and you can create your own key with `keytool`, as described in the Android docs. Android only installs an update over the existing app, keeping its data, if the update is signed with the **same key** as the installed version. Keep the key private and backed up. Uninstalling the app deletes its data, so export a backup first.

## Releasing a new version
Releases are built and signed automatically by `.github/workflows/release.yml`.

1. In `app/build.gradle.kts`, increase `versionCode` by 1 and update `versionName` (e.g. `1.1` → `1.2`).
2. Commit and push to `main`.
3. Open **Actions → Release → Run workflow** (works from a phone), or push the matching tag: `git tag v1.2 && git push origin v1.2`.
4. When the run finishes, the APK is on the **Releases** page. On the phone, download and install the new APK over the old one. Your data stays.

The workflow needs four repository secrets (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`). It refuses to publish if:
- the APK is signed with a different key, because it wouldn't install over the existing app;
- it requests a network permission;
- the tag doesn't match `versionName`.

Detailed notes for AI coding assistants are in `CLAUDE.md`.

Run the unit tests (cycle math + backup encryption): `./gradlew test`

## Project layout
```
app/src/main/java/app/privatecycle/
  MainActivity.kt          FLAG_SECURE / recents hiding + Compose entry
  data/Models.kt           DayEntry, flow levels, symptom/mood lists
  data/Store.kt            JSON codec + atomic local file storage
  data/BackupCrypto.kt     passphrase encryption for backups
  data/CycleMath.kt        period detection, averages, predictions
  ui/CycleViewModel.kt     state, saving, export/import
  ui/HomeScreen.kt         summary card + calendar
  ui/DayEditorDialog.kt    log a day
  ui/HistoryScreen.kt      cycle history + stats
  ui/SettingsScreen.kt     appearance, reminders, privacy, backup, about
  reminders/               daily alarm + private notifications
```

## How predictions work
- A period = days logged with light/medium/heavy flow (one unlogged day in between is tolerated). Spotting doesn't count.
- Next period = last start + average of the last 6 cycle lengths (15–60 days; 28 by default).
- Ovulation ≈ next period − 14 days; fertile window = ovulation − 5 … ovulation + 1.
- These are estimates only. They're **not** suitable as contraception.

## License
Copyright © 2026 gennaahh. Cycle is free software under the [GNU General Public License v3.0](LICENSE): you can use, study, change and share it. If you publish a modified version, it must also be released under GPL-3.0 with its source code.
