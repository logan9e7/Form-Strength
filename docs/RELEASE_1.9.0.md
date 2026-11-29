# Form & Strength 1.9.0 — compact four-tab candidate

Android version code 17; iOS version 1.9.0 build 2. Package remains com.logan.formstrength.

## Interface

- Centered branding and the supplied violet logo in the header and platform icons.
- Compact daily energy/protein overview with Log meal and Log activity. Water sits immediately below it with quick additions, custom amounts, correction, personal goal and guarded Undo.
- Nine Home shortcuts: Workouts, Water, Habits, Check-in, Progress, My foods, Log meal, Health sync, Reminders. The separate Meals, Activity and You tiles were removed; Meal camera became Log meal. Optional camera remains inside the meal form on Android.
- Movement replaces Workout in navigation. Workouts, Activity and Device subtabs retain routine selection, guided sessions, manual activity estimates and Health Connect/Apple Health. Daily movement metrics moved into Activity. Mobility and guidance open separately.
- Food retains Diary/My foods and opens meal/custom-food entry in sheets. Nutrition guidance opens separately.
- You uses compact Overview/Trends/Settings; trends show one topic at a time, while settings open individual sheets.
- Habits open in a sheet, with immediate save and editing for names, ordering, archived status and custom additions (24 definitions including archived). Check-in and water remain independently editable for selected dates.
- Main navigation remains visible. Standard clean landing states fit 390x844; long records, sheets, short phones and larger text retain scrolling instead of clipping controls.

## Records and reminders

Habit definitions are optional profile JSON fields; custom daily habit states and check-in review slots are optional log fields. Existing SQLite schema is unchanged. Validation, profile/log partial-edit preservation, export and bounded merge/import include these fields. Use 1.9+ when restoring custom habit history; older apps may ignore fields they do not understand.

Optional morning/evening/night check-ins have independent local times, disabled by default. Native Android schedules are inexact and follow system notification/battery/DND settings; snooze is 15 minutes. Completed same-period Android check-ins suppress later delivery for that date. Notification destinations select today and wait for record loading before opening a check-in. Existing water/movement reminders remain independent.

iOS includes optional scheduled local check-ins and snooze. iOS repeating notifications are not suppressed by the Android completion check; physical notification testing remains open. Gemini/photo estimates remain unavailable on iOS, while the Home Log meal tile is enabled.

## Verification

- Shared Node/API suites and iOS record-service tests, including custom habit/check-in preservation.
- Native JVM validation including duplicate/invalid habit IDs, local-time scheduling, tomorrow rollover and DST boundary handling; existing host SQLite and build contracts.
- Browser acceptance for all four tabs, nine grid destinations, custom water/Undo, built-in/custom habit saving, meal typing/saving, reminder settings and widths 320/360/390/430/768.
- Android signing/bundle validation are performed during packaging. No Play upload is part of the code changes.

Browser tests use a disposable preview bridge, not Android system UI or real Health services. Native device update/data preservation, notification delivery/reboot/time changes, keyboard/large-font behavior, live Health Connect/Gemini/camera and physical iPhone behavior remain release gates. iOS distribution still requires Apple signing.

Run browser checks after installing development-only Playwright/Chromium:

```
node tests/compact-ui.browser.cjs
```

Set FS_BROWSER_EXECUTABLE for an existing compatible Chromium binary. Optional CODEX_PRIMARY_RUNTIME_NODE_MODULES selects the workspace-provided Playwright installation.
