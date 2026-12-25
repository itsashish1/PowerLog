# PowerLog

Local-first Android app built with Kotlin, Jetpack Compose (Material 3), and native SQLite (`PowerLogDb`) to monitor a **4G GSM ECO 1PC** starter controller via SMS, maintain a water-billing ledger (`Hisab` & `Person Khata`), and automatically back up to Google Drive every night at **12:00 AM**.

## Features
- **Home:** Live Motor ON / OFF status, voltage, current, trip state, and recent intervals from the configured controller SMS number.
- **Graph:** Per-day Motor ON runtime bar chart with date filtering.
- **Log:** Day / Week / Month / Life history, exact minute-aligned totals, date range filter, CSV export, and Google Keep share.
- **Hisab & Person Khata:**
  - 1-tap person assignment for each `MOTOR : ON` session (`Apna Khet` counts as ₹0/hr).
  - Date-based rate history (past sessions always keep their locked historical rate).
  - Khatabook-style payment ledger (`Cash` / `UPI` / `Other`), `Baaki / Settled / Advance` balance tracking, mixed timeline with edit/delete, and shareable summary.
- **Backup & Google Drive (Settings):**
  - **Zero-setup Midnight Auto-Backup (ON by default at 12:00 AM):** automatically saves a full JSON snapshot to `Documents/PowerLog/powerlog-backup-YYYY-MM-DD.json` (plus Android OS Google Drive Auto Backup for `powerlog.db` and `powerlog_prefs.xml`).
  - **Optional Google Drive folder sync:** paste a Google Apps Script Web App URL in Settings to also upload nightly backups into your Drive folder `PowerLog Backups`.
  - Manual **Backup now to Drive**, **Export local backup (.json)**, and **Restore from backup (.json)**.
- **Settings:** Dynamic SMS sender number, parse field toggles, start-date filter, water billing rate & rate history, saved names, CSV exports (`Sessions` & `Payments`), and Xiaomi permission checks.

## Permissions
- `READ_SMS`, `RECEIVE_SMS` — read messages from the user-configured controller number only.
- `INTERNET`, `ACCESS_NETWORK_STATE` — used solely for uploading your JSON backup to your own Google Apps Script Web App URL.
- `RECEIVE_BOOT_COMPLETED` — re-schedules the midnight 12:00 AM backup alarm after device reboot.

## Build Setup
1. Open the project in Android Studio.
2. Note: `app/google-services.json` is excluded from Git for privacy. If you build locally with the `google-services` plugin enabled, place your own `google-services.json` inside `app/` (or remove the unused template plugin/files).
3. Build and run tests:
   ```bash
   ./gradlew :app:testDebugUnitTest :app:assembleDebug
   ```
