# CLAUDE.md

Cycle is a private, offline period tracker for Android (Kotlin + Jetpack Compose, single `app` module, package `app.privatecycle`). It's a personal app, sideloaded onto one Samsung phone. Read `README.md` for features and layout.

## Privacy rules (never break these)
- **Never add a network permission** (`INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`) or any library that needs one. The manifest strips them with `tools:node="remove"`, and the release workflow refuses to publish an APK that has one.
- The only permissions are `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED` and `USE_EXACT_ALARM` (plus `SCHEDULE_EXACT_ALARM` with `maxSdkVersion="32"`), all for reminders (`reminders/ReminderScheduler.kt`). Don't use WorkManager: it adds `ACCESS_NETWORK_STATE`. Reminders use one exact `AlarmManager` alarm a day (`setExactAndAllowWhileIdle`; inexact alarms were held back by Samsung battery management, and the user doesn't want to require "Unrestricted" battery), plus a catch-up check when the app opens. Notifications stay `VISIBILITY_PRIVATE` with a generic public version.
- No analytics, crash reporting, ads, accounts or cloud sync. Before adding any dependency, check that it doesn't phone home.
- Keep `allowBackup="false"` and `data_extraction_rules.xml`, which exclude everything. `FLAG_SECURE` in `MainActivity` stays on by default (setting `block_screenshots`, Settings → Privacy); turning it off must keep the confirmation dialog. Always keep `setRecentsScreenshotEnabled(false)`.
- **Never commit** `keystore.properties`, `*.jks` or APKs (all in `.gitignore`). The repo is **public**.

## Data compatibility
The user has real data on the phone, so updates must keep reading it:
- Local data: `files/cycle_data.json`, written by `Codec` in `data/Store.kt`. Only add fields, with defaults. Never rename or remove existing ones.
- Backup files (`data/BackupCrypto.kt`): format `PCBK` v1 (PBKDF2-SHA256, AES-256-GCM). Old backups must always stay importable. If the format must change, bump the format byte and keep decrypting v1.
- Settings in SharedPreferences `settings`: `theme_mode`, `pure_black`, `accent`, `last_backup`, `block_screenshots` (default true), `changelog_seen` (versionCode whose changelog was shown), `log_mode` (`LogMode` name: MANUAL, UNTIL_PREDICTION (default), UNTIL_ENDED; when missing, read from the older `auto_log_period`, which is still written) and `period_ended_on` (last day of a period marked ended, stops auto-log), and reminders: `reminder_period`, `reminder_period_days`, `reminder_fertile`, `reminder_daily_log`, `reminder_backup`, `reminder_hour`, `reminder_minute`, `reminder_last_run`, `reminder_last_backup`, `reminder_sent` (kinds sent today; each reminder at most once a day), the diagnostics shown in the test notification (`reminder_diag_scheduled`, `reminder_diag_fired`, `reminder_diag_check`), and the intro answers (`data/Baseline.kt`): `onboarding_done`, `estimate_last_start`, `estimate_cycle`, `estimate_period`. Old `accent` names (ROSE, CORAL, …) are mapped by `Accent.fromPref`.

## UI conventions (user preferences)
- Minimal text. Put explanations behind a tap (an info dialog), not on screen.
- The Calendar tab must fit on one screen without scrolling, including on 360×640 dp phones.
- Bottom bar order: History · Calendar · Settings. The app opens on **Calendar**.
- Themes: Auto/Light/Dark plus a true-black switch and accent colours (`ui/Theme.kt`). Period red (`CycleColors.period`) stays fixed whatever the accent.

## Build and test
```bash
echo "sdk.dir=$ANDROID_HOME" > local.properties   # or /opt/android-sdk
./gradlew testDebugUnitTest assembleRelease
```
- In a Claude cloud session the Android SDK isn't preinstalled. Installing it needs `dl.google.com` allowed and the user's OK to accept the Android SDK license. Then install `platforms;android-35` and `build-tools;35.0.0` with `cmdline-tools` into `/opt/android-sdk`.
- If Maven Central returns HTTP 429, retry with `--max-workers=1`.
- Without `keystore.properties`, release builds are signed with the debug key. **That APK won't install over the user's app.** Use the GitHub workflow for real releases.
- To see the UI there's no emulator (no KVM). Render screens with Paparazzi in a **scratch copy** of the project (add plugin `app.cash.paparazzi` 1.3.5 and run `recordPaparazziDebug`). Don't commit Paparazzi to this repo.

## Releasing a new version
Releases are built and signed by `.github/workflows/release.yml` on GitHub. Claude sessions can't create GitHub releases directly (that API returns 403), and `gh` commands that use GraphQL (`gh release list/view/download`) are also blocked. Use `gh api` REST calls.

1. **Bump the version** in `app/build.gradle.kts`: `versionCode` +1 (must always increase) and `versionName` (e.g. `1.1` → `1.2`). The tag is derived as `v<versionName>`.
   Add the version's entry at the top of `data/Changelog.kt` (user-facing changes only, short; set its date to the release day). It's shown in a popup after the update and in Settings → About → What's new. A unit test fails if the newest entry doesn't match `versionName`.
2. Run the tests and build locally if the SDK is available, then commit and push to `main`.
3. **Trigger the release.** Ask the user first, since it publishes publicly:
   ```bash
   gh api -X POST repos/gennaahh/period-tracker/actions/workflows/release.yml/dispatches -f ref=main
   ```
   (Or the user taps Actions → Release → Run workflow, or pushes tag `v<versionName>`.)
4. **Watch the run** until it completes and check every step succeeded:
   ```bash
   gh api "repos/gennaahh/period-tracker/actions/workflows/release.yml/runs?per_page=1" \
     --jq '.workflow_runs[0] | "\(.id) \(.status) \(.conclusion)"'
   gh api repos/gennaahh/period-tracker/actions/runs/<id>/jobs --jq '.jobs[0].steps[] | "\(.conclusion)\t\(.name)"'
   ```
   On failure, read the logs: `gh api repos/gennaahh/period-tracker/actions/jobs/<job_id>/logs`.
5. **Verify the published APK.** Download the asset with `gh api -H "Accept: application/octet-stream" repos/gennaahh/period-tracker/releases/assets/<asset_id>`, then check:
   - the signing cert SHA-256 is `498b4b4646a5ff728167c2e582ceb5f2e7a368bf726df2e0fe79dabbfa7105d2`;
   - it has no network permissions;
   - the version is right.
6. Give the user the release link. Installing over the old app keeps the data, so a backup isn't required; at most suggest backing up regularly.

### Signing key
- Repository secrets: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` (`cycle`), `KEY_PASSWORD`. These are repository secrets, not environment secrets. The user holds the original `cycle-release.jks`.
- The workflow pins `EXPECTED_CERT_SHA256` and refuses any other key. **Never generate a new key or change that value without explaining to the user first.** A different key means the update can't install over the existing app: the user would have to export a backup, uninstall (which deletes the data) and re-import.

## Website
`website/` is a static page (no build step) on Netlify: https://cycle-period-tracker.netlify.app (project `cycle-period-tracker`). Its Download button asks GitHub's API for the latest release and links straight to the `.apk` asset; without JS it opens the latest release page. Pages: `index.html` and `privacy.html` (served at `/privacy`), sharing `style.css` and `theme.js` (light/dark toggle). Keep it free of analytics, cookies and external fonts, and update `privacy.html` (and its date) if the app's or site's data handling changes. Screenshots in `website/img/` are copies of `docs/screenshots/`.
