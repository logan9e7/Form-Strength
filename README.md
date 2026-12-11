# Form & Strength — offline Android companion

**1.9.1 · version code 18**. Daily food, protein, water, habits and strength routines in an offline Android app. Bundled web UI inside an Android WebView; native SQLite stores all records. No app account, analytics or ads. Core logging works offline. Optional Gemini uses native HTTPS only after the user approves a meal; optional Health Connect reads supported device data.

## Current release and maintenance

The current release source has five tabs: Home, Movement, Food, Progress and You. Home has nine shortcuts and quick meal/activity logging. Custom gym sessions support exercises, sets, reps or duration, optional weight, rest and notes. Android's adaptive launcher uses the new logo. See [1.9.1 release notes](docs/releases/1.9.1.md).

Features are frozen for maintenance. The tester and fixer exchange reproducible findings, minimal fixes and independent retest evidence. See [maintenance handover](docs/maintenance/2026-12-11.md) for this cycle's exact baseline and unexecuted regression checks. Draft patches are not release artifacts. The 1.9.1 APK/AAB previously built remain unchanged until a tested new release is signed.

## New in 1.8 (historical)

- Home toolkit: 12 shortcuts for meals, workouts, activities, water, all seven habits, check-in, progress, saved portions, meal camera, Health Connect, reminders and user settings.
- You: Overview, Trends and Settings tabs, editable personal details and goals, direct access to connections, backups and published legal pages.
- Optional local setup no longer blocks first use. Core logging remains available without filling in measurements.
- Shared dates, existing SQLite schema and the original signing identity are retained. See `docs/RELEASE_1.8.0.md` for evidence and device-only limits.

## Install as an update

1. In the current app, use Profile → Backup & restore → Back up to a file. In older versions the backup button is directly in Profile.
2. Download and open `Form-Strength-1.8.0.apk` on your Android phone. Tap **Update**, without uninstalling.
3. Open Profile to set your own starting measurements and optional goals. All fields are optional. Existing check-ins and meals remain intact.

Application ID `com.logan.formstrength` and the original signing key are unchanged. Android 8.0+ with a current System WebView is supported by the build. Device installation and native runtime behavior remain unverified; see `ANDROID_TEST_REPORT.md`.

## New in 1.6

- 1,070 food references with Indian recipe search, explicit portion scaling and reviewed AI/manual fallback.
- Earlier energy-first Home restored; water and no-added-sugar remain in their original lower sections.
- Shared local food reference API: see `api/README.md`. No public API hosting required for the APK.

## Previous additions in 1.5

- Five Health Connect metrics: active/total burn, steps, distance and sleep-session duration. Foreground auto-sync, selected-day and seven-day refresh.
- Shared local date/timezone across all tabs; stale/cached, missing, denied, error and reported-zero states.
- Persistent local cache, clearer burn reconciliation, compact progress charts and spacing, simpler food/settings hierarchy.

## Previous additions in 1.4

- New Momentum theme and geometric/adaptive logo.
- Type `30 min walking + 45 min weights` to estimate activity burn using reviewed MET/duration/body-weight assumptions. Active and gross calories are distinct. Edit/delete records and select activity dates in Move → Activity.
- Food → Type a meal → Ask Gemini offers optional personal Google AI Studio key setup in an Android dialog. Review the AI estimate before saving. No key is included in this repository/APK. Live requests require configuring your own project/key.
- Move → Device offers read-only Android 14+ Health Connect integration. Band companion-app sharing and permissions are required. No direct legacy Google Fit or universal Bluetooth-band connection is claimed.
- Device total burn is the default, active-only is labelled as a fallback. Only manual activities explicitly marked as additional are added. Keys and cached health readings are excluded from backup exports.

See `CONNECTIONS.md` for setup, privacy and production gates; `ACTIVITY_SOURCES.md` for reference codes/calorie semantics. Live AI and band operations remain unverified without a key/device.

## Daily flow

- **Home:** calories and protein logged, +250/+500 ml water, and direct toggles for no added sugar, protein shake, gym and mobility. Water and habit actions preserve other check-in fields. Tap again to undo a habit; edit the water total to correct it.
- **Food → Diary:** type foods and portions, review editable calories/protein, and save. Examples: `150g rice + 2 eggs`, `2 rotis and 1 cup dal`. 50 reference foods with Indian-food aliases and supported gram/ml/cup portions. Unsupported ingredients block saving rather than disappear.
- **Food → My foods:** create, edit, favourite, filter, log and remove saved portions. Enter a shake's actual product-label values once. Change servings when logging it. Save any reviewed meal as a repeatable portion. Exact saved names or `1.5 servings Demo whey shake` work in typed entry. Removing a saved food does not delete diary records.
- **Progress:** 14-day habit calendar, editable dates, weight chart, weekly calorie history, seven-day habit/water summary and check-in history.
- **Profile:** editable name, height, starting weight/waist, weight goal, optional water/protein goals, backup/import and privacy guidance. No hardcoded personal measurements. The app does not prescribe calorie targets.

A shake habit checkmark does not add calories; log the shake in Food. “Sugar-free” tracks **no added sugar**, not naturally occurring sugar in fruit or plain milk. Unknown protein stays absent and daily totals show when coverage is partial. A blank day does not mean zero intake. Calories and protein vary with recipes and portions.

## Storage and backups

`form_strength.db` lives in app-private internal storage. Updates with the same signing key preserve it. Uninstalling or clearing storage deletes records. Automatic Android backup is disabled; export a JSON backup before changing phones.

Schema version 5 adds an activity-date index and enforces saved-food capacity transactionally; schema version 4 adds a local Health Connect snapshot cache; schema version 3 adds activity records alongside the schema-2 `preferences` and `saved_foods` using non-destructive `CREATE TABLE IF NOT EXISTS`; existing tables/payloads stay intact. Format-3 backups include profile, saved foods, check-ins, food entries and activities. Older exports remain accepted. Full-file validation precedes a single import transaction. Existing check-in dates, food IDs, saved-food IDs and a completed profile are retained. New saved foods merge; a missing/uncompleted profile can be restored. Exported JSON is readable, so choose a trusted destination. Older app versions may discard new fields when importing/re-exporting newer backups.

## Source layout

- `MainActivity.java`: resource allowlist, native bridge, system document picker, keyboard insets and Back handling.
- `LocalStore.java`: SQLite, profile/food validation, serialized quick updates and transactional imports.
- `app.js`: application state, navigation, check-in forms, loading and export.
- `food-diary.js`, `saved-foods.js`, `meal-estimator.js`, `food-reference.js`: food diary, library and reference parsing.
- `profile.js`, `habits.js`, `training.js`, `progress.js`, `startup.js`: focused screen controllers.
- `tracker-core.js`: pure nutrient/goal calculations used by tests.
- `activities.js`, `activity-estimator.js`: movement entry and sourced MET calculations.
- `connections.js`, `GeminiMealClient.java`, `HealthConnection.java`: optional native integrations.
- `tests/`: parser, activity/nutrition calculations, native canonicalization and backup-validation tests.

## Build and checks

Dependencies: Java 21, ECJ 3.40.0, Android API 36 platform, Build Tools 36.0.0, Python 3; no Gradle dependencies. Targets API 36, minimum API 26.

Official downloads:
- https://dl.google.com/android/repository/platform-36_r02.zip
- https://dl.google.com/android/repository/build-tools_r36_linux.zip
- https://repo.maven.apache.org/maven2/org/eclipse/jdt/ecj/3.40.0/ecj-3.40.0.jar
- Native JVM validation also uses https://repo.maven.apache.org/maven2/org/json/json/20240303/json-20240303.jar

Set `ANDROID_PLATFORM_JAR`, `ANDROID_BUILD_TOOLS`, `ECJ_JAR`. For the installable release also set `APK_KEYSTORE` and `APK_KEYSTORE_PASSWORD` securely; `APK_KEY_ALIAS` defaults to `form-strength`. `APK_KEY_PASSWORD` optionally supplies a separate private-key password and otherwise uses the store password. Run `bash scripts/build.sh`. Never commit signing keys or passwords. Increment manifest version code/name for each distributed release; output naming follows the manifest. Optional `APK_VERSION_NAME` / `APK_VERSION_CODE` guards must match it. `APK_OUTPUT_NAME` can select a safe `.apk` basename inside `outputs/`.

Run `npm test` for parser/nutrition tests. Set `JSON_JAR`, `ANDROID_PLATFORM_JAR`, `ECJ_JAR` and run `bash scripts/test-native.sh` for JVM validation tests. These do not execute the Android SQLite engine or system UI.

`npm run dev` starts a disposable browser preview. Its mock bridge stores demonstration records in browser localStorage, separately from the phone's database. It is not packaged in the APK. `/__phone?width=390` wraps the UI at a mobile width. Native import and Back/lifecycle tests require Android.

## PDF feature iterations (1.7.0)

Daily Goal links to Workout and Food; You contains local setup, review and settings. Optional local onboarding stores timeframe, measurements, equipment, cuisine and supplements without accounts. The resting-energy estimate is explained and is not a calorie allowance. Guided sessions offer movement alternatives and separately record active/break seconds; backgrounding pauses the timer.

Opt-in reminders use native channels, inexact daytime alarms, notification permission on Android13+, and system DND. Water/walk actions log locally once per delivered action; wind-up opens You. Delivery can be delayed by Android/OEM battery policy. Settings are device-local.

Photo estimates require your Gemini key in You → Settings & backup → Connections. Capture uses a temporary granted private content URI; the resized/re-encoded JPEG strips original metadata and is sent only after native consent. Review and use the estimate before saving a meal. If Android recreates the activity while the camera is open, retake is required; no automatic resend occurs. Budget comparison uses your own INR serving prices in Food → My foods. No market price is assumed.

No account, backend, Gradle, Jetpack, exact-alarm access, DND bypass or broad media/storage permission was added. The camera is delegated to an installed camera app. New permissions: POST_NOTIFICATIONS and RECEIVE_BOOT_COMPLETED.

Optional development browser smoke: `BROWSER_EXECUTABLE=/path/to/chrome-headless-shell node tests/iterations-browser.cjs` with Playwright available to the developer. The browser uses a disposable preview bridge; it is not Android verification.

## Play Store candidate 1.8.0

API 36 candidate with corrected text/photo privacy disclosures. Build the signed AAB with `bash scripts/build-bundle.sh` after setting the existing signing variables and `BUNDLETOOL_JAR`. See `docs/play-store/RELEASE_CHECKLIST.md`. A validated bundle is packaging evidence, not device QA, Play acceptance or publication.

`home-hub.js` owns Home shortcuts and user-section tabs; existing controllers still own persistence and feature logic. Optional browser acceptance: `NODE_PATH=/path/to/playwright/node_modules BROWSER_EXECUTABLE=/path/to/chrome-headless-shell node tests/home-hub-browser.cjs`. It uses synthetic localStorage records, not Android SQLite.

## iPhone / iPad app

The native iOS companion lives in [`ios/`](ios/README.md). It reuses the bundled offline interface with Swift storage, Apple Health, Files backup/import and local reminders. Generate the Xcode project on a Mac using the instructions there. iOS signing and device validation are separate from Android releases; Gemini/photo estimates are not yet enabled on iOS.
