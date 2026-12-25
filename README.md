# PowerLog

Private, 100% offline Android app built with Kotlin, Jetpack Compose (Material 3), and native SQLite (`PowerLogDb`) to monitor a **4G GSM ECO 1PC** starter controller via SMS and maintain a water-billing ledger (`Hisab` & `Person Khata`).

## Features
- **Home:** Live Motor ON / OFF status, voltage, current, trip state, and recent intervals from the configured controller SMS number.
- **Graph:** Per-day Motor ON runtime bar chart with date filtering.
- **Log:** Day / Week / Month / Life history, exact minute-aligned totals, date range filter, CSV export, and Google Keep share.
- **Hisab & Person Khata:**
  - 1-tap person assignment for each `MOTOR : ON` session (`Apna Khet` counts as ₹0/hr).
  - Date-based rate history (past sessions always keep their locked historical rate).
  - Khatabook-style payment ledger (`Cash` / `UPI` / `Other`), `Baaki / Settled / Advance` balance tracking, mixed timeline with edit/delete, and shareable summary.
- **Settings:** Dynamic SMS sender number, parse field toggles, start-date filter, water billing rate & rate history, saved names, CSV exports (`Sessions` & `Payments`), and Xiaomi permission checks.

## Privacy & Offline Guarantee
- No `INTERNET` or `ACCESS_NETWORK_STATE` permissions (`tools:node="remove"` in `AndroidManifest.xml`).
- No foreground service or background polling.
- Only `READ_SMS` and `RECEIVE_SMS` are used to read messages from the user-configured controller number.

## Build Setup
1. Open the project in Android Studio.
2. Note: `app/google-services.json` is excluded from Git for privacy. If you build locally with the `google-services` plugin enabled, place your own `google-services.json` inside `app/` (or remove the unused template plugin/files).
3. Build and run tests:
   ```bash
   ./gradlew :app:testDebugUnitTest :app:assembleDebug
   ```
