# Cycle: a private, offline period tracker

An Android app that keeps all data on the phone. There's no server, no account and no internet.

<p>
  <img src="docs/screenshots/calendar-light.png" width="200" alt="Calendar, light">
  <img src="docs/screenshots/calendar-true-black.png" width="200" alt="Calendar, true black">
  <img src="docs/screenshots/history.png" width="200" alt="History">
  <img src="docs/screenshots/settings.png" width="200" alt="Settings">
</p>

## Privacy guarantees (and where they come from)

| Guarantee | How |
|---|---|
| Can't send data anywhere | `INTERNET` permission is **not** requested and is actively stripped from any library (`AndroidManifest.xml`, `tools:node="remove"`). Android blocks all network access for apps without it. Verify on the phone: *Settings → Apps → Cycle → Permissions* shows none. |
| Not copied to Google/Samsung cloud | `allowBackup="false"` + `data_extraction_rules.xml` excluding everything |
| Other apps can't read it | Stored in the app's private internal storage (`files/cycle_data.json`), protected by Android's file-based encryption |
| Not visible in screenshots/recents | `FLAG_SECURE` on the window (on by default; can be turned off in Settings → Privacy after a warning). Hidden in recent apps either way on Android 13+ (`setRecentsScreenshotEnabled(false)`) |
| No trackers | Only AndroidX/Compose libraries, no analytics/crash/ads SDKs |

## Features
- Calendar (swipe between months, fits on one screen) with logged periods, predicted periods, estimated fertile window and ovulation
- Per-day log: flow (spotting → heavy), symptoms, mood, note
- One-tap "Period started today" / "Still on period"
- History: every cycle with period and cycle length, averages, most frequent symptoms
- **Encrypted backup export / import** (see below)
- Optional reminders (all off by default): upcoming period, fertile window, daily log, overdue backup, at a time you choose. The lock screen only shows "Reminder".
- Themes: Auto / Light / Dark, an optional true-black (AMOLED) mode, and seven accent colours (pink, red, orange, yellow, green, blue, purple) tuned for both light and dark

## Backups
*Backup tab → Export encrypted backup* asks where to save the file (phone storage, SD card or USB drive) and then for a passphrase.

- Format: AES-256-GCM, key derived from the passphrase with PBKDF2-HMAC-SHA256 (310,000 iterations, random salt). See `data/BackupCrypto.kt`.
- A wrong passphrase or a modified file is detected and rejected. Nothing changes until she confirms the restore.
- **Import** replaces the app's current data with the backup's contents after confirmation. Use this when moving to a new phone.
- Forgetting the passphrase means that backup can't be recovered. That's the point of the encryption.
- Smart Switch and Google backup will **not** transfer this app's data (by design). To move to a new phone: export, copy the file over, install the app, then import.

## Build and install (≈15 minutes the first time)
1. Install [Android Studio](https://developer.android.com/studio) and open this `PrivateCycle` folder. Accept the SDK license prompts and let it sync.
2. **Build → Build App Bundle(s)/APK(s) → Build APK(s).** Output: `app/build/outputs/apk/debug/app-debug.apk`
   (or for a smaller, optimized build: `./gradlew assembleRelease` → `app/build/outputs/apk/release/app-release.apk`).
3. Install on her Samsung, either way:
   - **USB:** enable *Developer options → USB debugging*, plug in, press ▶ Run in Android Studio; or
   - **File:** copy the APK to the phone, open it in *My Files*, and allow "Install unknown apps" for My Files when asked. You can turn that permission off again afterwards.
4. Samsung's "Auto Blocker" (Settings → Security and privacy) blocks sideloading. Turn it off temporarily if it's on.

**Signing and updates:** release builds use the signing key named in `keystore.properties`, plus the `.jks` file it points to. Both are **deliberately not in this repository**. Without them the build falls back to the debug key, and you can create your own key with `keytool`, as described in the Android docs. Android only installs an update over the existing app, keeping its data, if the update is signed with the **same key** as the installed version. Keep the key private and backed up. Uninstalling the app deletes its data, so export a backup first.

## Releasing a new version
Releases are built and signed automatically by `.github/workflows/release.yml`.

1. In `app/build.gradle.kts`, increase `versionCode` by 1 and update `versionName` (e.g. `1.1` → `1.2`).
2. Commit and push to `main`.
3. Open **Actions → Release → Run workflow** (works from a phone), or push the matching tag: `git tag v1.2 && git push origin v1.2`.
4. When the run finishes, the APK is on the **Releases** page. On the phone: export a backup in the app, then download and install the new APK over the old one.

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
  ui/SettingsScreen.kt     privacy info, backup, delete all
```

## How predictions work
- A period = days logged with light/medium/heavy flow (one unlogged day in between is tolerated). Spotting doesn't count.
- Next period = last start + average of the last 6 cycle lengths (15–60 days; 28 by default).
- Ovulation ≈ next period − 14 days; fertile window = ovulation − 5 … ovulation + 1.
- These are estimates only. They're **not** suitable as contraception.

## Ideas for later
- PIN / fingerprint lock (`androidx.biometric`)
- Reminders (local notifications, which still need no internet)
- Custom symptoms
