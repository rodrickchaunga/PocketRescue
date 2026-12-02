# Pocket Rescue — Project Skeleton

This is the scaffolded starting point from the v1 spec (`pocket-rescue-v1-spec.md`).
It covers **build order step 1**: USB connection, permission flow, and the
Drive Info screen — the part that proves OTG actually works on your phone
before any of the diagnostic modules get built.

## What's already here
- `UsbDriveManager.kt` — handles the USB permission dialog + mounts the
  drive via `libaums`. This is the foundation every other module reads from.
- `HomeScreen.kt` — "Connect Drive" button, status messages, error states
  (no drive found / permission denied / unreadable filesystem).
- `DriveInfoScreen.kt` — shows vendor/product ID, filesystem type, capacity,
  free/used space once a drive is connected. This also covers the "Info"
  half of the Speed Test module.
- `Theme.kt` — Material 3, follows the phone's light/dark + accent color.

## What's NOT built yet (next steps, in spec build order)
1. **Speed test** — write/read a 200MB file, measure MB/s. Add to
   `DriveInfoScreen` or as its own screen.
2. **Bad sector scan** — read-only block scan with a visual map.
3. **Fake capacity test** — fill free space with verified test files.
4. **Shortcut virus cleaner** — scan for `.lnk` + hidden-file patterns.
5. **History screen** — Room database, keyed by vendor/product ID.

## Before you build

**⚠️ One file is missing on purpose:** `gradle/wrapper/gradle-wrapper.jar`.
This is a binary file I can't generate here without network access. Without
it, `./gradlew` will fail both locally and in GitHub Actions. Fix it once:

1. Open this folder in Android Studio (File → Open) — Android Studio
   auto-downloads the real `gradle-wrapper.jar` on first sync.
2. Let Gradle sync — it'll also pull `libaums` from JitPack automatically.
3. Plug in your OTG adapter + a flash drive, run the app on your real
   device (not an emulator — OTG won't work there), and tap **Connect Drive**.
4. If the permission dialog shows and `DriveInfoScreen` displays real
   numbers, step 1 is proven and you're clear to build the next module.
5. Push to GitHub (same Termux flow as SMS App) — once `gradle-wrapper.jar`
   is committed, `.github/workflows/build.yml` will build the debug APK
   on every push to `main` and upload it as a workflow artifact.

If you don't have Android Studio handy, running `gradle wrapper` with any
system-installed Gradle also regenerates the jar — either path works.

## Known rough edges to expect
- `libaums` reads exFAT/NTFS inconsistently — FAT32 is the most reliable
  filesystem to test against first.
- If a drive doesn't trigger the permission dialog, it's usually either
  not mass-storage class (e.g., some "smart" drives present as MTP) or
  your phone's OTG support is limited — test on the actual target device
  early, as the spec flags.
