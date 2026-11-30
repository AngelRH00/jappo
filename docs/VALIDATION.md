# Jappo 0.1.0-alpha validation — 2026-11-30

Source implementation commit: `dac615a`.

- Full local Git history migrated from the Windows share to the RAID. `git fsck --full` passed.
- App renamed to Jappo; Android application ID and namespace: `dev.jappo`.
- `assembleDebug testDebugUnitTest lintDebug`: BUILD SUCCESSFUL (52 tasks).
- JVM tests: 5 passed, 0 failures/errors.
- SQLite dictionary tests: 4 passed, including integrity and Japanese lookups.
- Android lint: 0 errors, 4 warnings (three dependency update notices and one pre-Android-12 backup configuration notice).
- APK signature verified with apksigner (v2); this is a DEBUG build, not a production-signed release.
- APK label Jappo, minSdk 26, targetSdk 35.
- Source and exported APK SHA-256 match: `c59ebfce294f6fcd6b7bfbddd7c914490797e2ea557ddc82a657d56413aa317e`.
- Export: `dist/jappo-0.1.0-alpha.apk`.

## Explicitly unverified

No Android device/emulator UI execution was performed. Thor Android 13 / Eden 0.2.1 dual-display capture, overlay alignment, input routing, OCR accuracy and performance still require the physical checklist in DEVICE_TESTS.md. Compilation is not runtime proof.

## Remote backup blocker

No Git remote is configured and the agent has no connected GitHub credential. Commits on the RAID are local version control, not a remotely uploaded backup. The operator must connect GitHub under Settings → Profile → GitHub accounts and select/provide a private repository, or supply an authorized alternative Git remote. Do not report a push until remote commit verification succeeds.

## Build placement

The canonical code and .git are on `/mnt/raid5/Proyectos/Jappo`. Temporary build outputs and the Gradle project cache were kept on the Linux host for speed; the verified APK was exported back to the RAID. The legacy pre-rename build is archived under ignored `.cache/pre-rename-build`; it is not the Jappo delivery.
