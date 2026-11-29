# Form & Strength for iOS

Native Swift/UIKit application hosting the same bundled, offline WebKit interface as Android. This is an iOS app target, not a PWA or an APK converter. iOS 16+, iPhone and iPad. Bundle ID `com.logan.formstrength`, iOS version 1.9.0 build 2 (independent of Android version codes).

## Included

- Compact nine-tool Home, Movement/Food/You sections, offline Indian food estimates, food diary and saved foods, water and seven habits, measurements, progress and guided workouts.
- App-private records in one protected, atomically replaced JSON file under Application Support, excluded from automatic backup. The WebView uses a nonpersistent website store. A failed save leaves both disk and in-memory records unchanged.
- Files/share-sheet export and bounded, validated JSON import compatible with Android format 3 exports. Import adds missing records, keeps existing IDs and a completed profile, and commits all-or-nothing. No Health readings or secrets in exports. There is no automatic phone-to-phone sync.
- Optional scheduled morning/evening/night check-ins and 15-minute snooze, plus local notification reminders, with permission requested when saving choices. Water 10/13/16/19h, movement 17h, wind-down 21h, local time. Delivery follows iOS notification settings and Focus.
- Foreground read-only Apple Health: steps, walking/running distance, active energy, resting energy (combined with active only when both are present), and sleep. Calendar-day energy/movement; sleep clipped to previous noon–selected noon. Overlapping asleep intervals are unioned across sources/stages. No background queries, writes, or health uploads. No retained Health cache across app reloads.
- Native alerts, confirmation, file pickers, external browser navigation and safe-area layout. Only the bundled main-frame index receives storage/native bridge access. External pages cannot access it.

## Deliberate first-build limitations

Gemini key storage, Gemini requests and meal-photo estimates are disabled in the iOS interface. Offline and manual food entry work. Android Health Connect is replaced by Apple Health, whose source apps may share different data. Apple does not reveal read-permission denials: authorization completion is labelled “Access requested,” and empty results can mean no data or declined access. No external accounts, ads, analytics, or server.

## Build on a Mac

Install Xcode and its iOS platform, then:

```sh
brew install xcodegen
python3 scripts/prepare-ios.py
cd ios
xcodegen generate
open FormStrength.xcodeproj
```

Select the FormStrength scheme and an iPhone simulator, then Run. For a physical iPhone, set your Apple development team in Signing & Capabilities. Enable the HealthKit capability in the matching Apple App ID/provisioning profile. No credentials are committed.

Unsigned simulator command:

```sh
xcodebuild -project ios/FormStrength.xcodeproj -scheme FormStrength -sdk iphonesimulator -configuration Debug -derivedDataPath ios/build CODE_SIGNING_ALLOWED=NO build
```

Run from repository root. The GitHub workflow runs this build on macOS, then attempts a bounded simulator launch/bridge check and uploads the simulator `.app`. A compile success alone does not establish launch success; inspect the separate simulator step. That artifact cannot install on a physical iPhone. Xcode's Archive → Distribute App with your Apple Developer team is needed for TestFlight/App Store; an Android AAB cannot supply this signing.

## Release gates

Before TestFlight: complete a successful macOS build, launch in Simulator, then test a physical iPhone. Check:

1. Offline cold launch; notch/home indicator/keyboard; Home and user tabs; rotation and iPad popovers.
2. Meal, water, habits, profile, measurements, workout timer and app restart persistence. Backgrounding pauses guided workouts; killed WebKit reloads from native records.
3. Android export → iPhone import, duplicate import, invalid/oversized import, full storage failure, iPhone export → Android restore. Verify no health values in export.
4. Apple Health all/partial/declined access, zero/missing samples, multiple sources, sleep overlaps, DST/time-zone changes and permission revocation. Verify labels do not imply confirmed read permission.
5. Notification allowed/denied/changed in Settings, device reboot, Focus and timezone changes.
6. External links open in Safari; no native access from remote/subframe content.
7. Update public privacy policy for iOS, supply support contact, App Store privacy answers, age rating, screenshots, and validate app icon/archive before submission.

Linux-side JS tests verify storage behavior and shared logic. They do not prove UIKit, WebKit, HealthKit, notification delivery, signing or device behavior. No signed IPA or App Store submission is produced by the source changes alone.
