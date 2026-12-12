# Jappo

Android Japanese reading companion for capturable screen content: video, games and reading apps. The primary validation device is AYN Thor (Android 13); there is no emulator-specific dependency. This is an **experimental alpha**, not a verified device compatibility claim.

## Current alpha

Build-verified APK (not device-validated): `dist/jappo-0.1.8-alpha.apk`. Separate diagnostic APK: `dist/jappo-0.1.1-alpha-leakcheck.apk`. See `docs/RESOURCE_AUDIT.md` and `docs/PRIMERA_PRUEBA.md`; `docs/VALIDATION.md` preserves the original 0.1.0 report. Public remote: https://github.com/AngelRH00/jappo.

## Build

Requirements: JDK 17, Android SDK platform 35 / build tools 35, Python 3, network access for dependencies and official dictionary distributions.

1. Set `ANDROID_HOME` or create untracked `local.properties` with `sdk.dir=...`.
2. Run `python3 tools/build_dictionary.py` (downloads EDRDG data and creates the bundled SQLite dictionary).
3. Run `python3 tools/test_dictionary.py`.
4. Run `./gradlew assembleDebug testDebugUnitTest lintDebug`.
5. Install `app/build/outputs/apk/debug/app-debug.apk`.

The generated dictionary is not committed. `dictionary-provenance.json` records source URLs, source hashes and counts. Archive the source distributions if exact rebuilding of a release is needed: upstream dictionaries change daily. JDK/SDK and signing keys are not stored in Git.

## First run on Thor

1. Open Settings and review detected display IDs. Move the reader to the lower display using the provided buttons or Thor launcher.
2. Grant overlay access if upper-screen selection is desired.
3. Start capture and accept Android's system dialog. Android 13 captures the default display; verify it is the upper display.
4. Open your video player, game or reader on the upper screen. Return input focus to Jappo without stopping capture.
5. Use Capture / R1, or import a screenshot using Open image to test OCR independently.
6. Select a text block. Dictionary and readings are available offline immediately.
7. Download the selected translation models explicitly from Settings. First-time models require a network connection; subsequent translation is local.
8. Stop capture from the app or notification when done.

## Controller defaults

- D-pad / left stick: text blocks, or words inside a consultation.
- A: open selection / word information. B: back.
- R1: capture when this app receives the event.
- Right stick horizontal: tabs. Vertical: previous/next phrase during consultation, scroll otherwise.
- L1: toggle upper-screen highlights (when Jappo receives input).
- Start: send media play/pause to the player selected by Android. It is not a universal game pause.

Buttons are **not global shortcuts**. Joystick Z/RZ axis mapping must be verified on Thor. Rebinding is a follow-up; this alpha has fixed A/B bindings.

## Implemented

- MediaProjection foreground service with explicit permission and stop control.
- Bundled ML Kit Japanese OCR; full screen, lower half, or a dragged upper-display region. Optional right-to-left column ordering for a single vertical text bubble.
- Separate display launch controls and display diagnostics.
- Experimental default-display per-line touch overlays, persistent until replaced, hidden or capture stops.
- Screenshot import without overlay placement.
- Original text copy/edit, correction re-analysis, Kuromoji word readings/lemmas.
- Offline JMdict English definitions and KANJIDIC2 lookups.
- Optional local ML Kit translation models, confirmation/skip preference, Wi-Fi preference, deletion confirmation.
- English, Spanish, French, German, Italian and Portuguese translation destinations in the alpha UI.
- Periodic live OCR with a separate committed consultation. Only R1 or explicit text selection replaces the consultation.
- Controller navigation and responsive, scrollable portrait/landscape UI.
- Follow-source orientation, full sensor rotation and four explicit fixed directions.
- Word-aligned kana or romaji below the Japanese phrase, or hidden readings. Unknown readings stay blank.
- A top-positioned Actions / Settings toggle that stays available when controls expand.

## Not yet implemented / not verified

- **Device behavior requires validation per device/app**: capture surface, default-display identity, overlay positioning, focus and controller routing require physical tests.
- No real game pause, input interception/blocking, global controller hook, accessibility service or root.
- Custom OCR regions reset when the source display rotates or capture stops. Imported images ignore screen-coordinate regions.
- No manual preprocessing controls, perspective correction or OCR engine comparison. A limited real-ML-Kit evaluation of one supplied manga page is documented in docs/MANGA_EVALUATION.md; character errors remain, and it is not a general accuracy benchmark.
- Automatic mode samples capture at a bounded interval, skips OCR on unchanged area samples and refreshes at least every ten seconds. It continues during consultation, pauses when the reader is hidden/screen off or at severe reported thermal pressure. This costs more than signature-only checks and requires physical energy measurements. Highlights describe the last capture and may become stale when the game changes; use R1 to refresh or L1 to hide.
- No configurable button bindings or per-game profiles yet.
- No saved capture/history, Discord, AI, or Anki integration.
- No guarantee that a kanji's individual reading can be inferred from the word reading.
- Definitions are dictionary senses, not frequency-ranked contextual explanations. Names and segmentation can be wrong.
- Translation model sizes shown by the UI are estimates, not exact SDK download measurements.
- Alphas are debug-signed and distributed as GitHub prereleases; production signing is not configured.

## Resource diagnostics

`./gradlew assembleLeakCheck lintLeakCheck` builds the separate **Jappo Leak Check** app with LeakCanary. Use the normal APK, not this diagnostic variant, for battery/thermal measurements. The normal APK does not include LeakCanary. Native and graphics memory still require device profiling.

## Architecture

`capture/`: projection lifecycle and overlays. `domain/`: immutable scan/region/reading data and stability gate. `language/`: separate analyzer, dictionary and translation contracts/providers. `AppState`: screen state and request cancellation. `ui/`: Compose presentation. `MainActivity`: permissions, image import and input routing.

A consultation stays fixed when another automatic scan arrives; manual capture intentionally replaces the block list. Editing invalidates analysis; switching words cancels the previous dictionary request. Imported images never create screen-coordinate overlays. Models are downloaded only through the explicit action, even when confirmation is hidden.

## Privacy and attribution

Images/text are processed locally by ML Kit. ML Kit may contact Google for updates and send performance/usage metrics; see https://developers.google.com/ml-kit/terms. No custom server receives screenshots or text. MediaProjection stays active until stopped; its lifetime is displayed by Android's notification. Capture images are not persisted as history.

Translation: Google. JMdict and KANJIDIC2 © EDRDG / Jim Breen, CC BY-SA 4.0. The generated dictionary is a derived database under that license, separate from application code. Sources: https://www.edrdg.org/edrdg/licence.html. Kuromoji Apache 2.0 and IPADIC notices are included in `app/src/main/assets/licenses/`.

No source-code publication license has yet been chosen by the owner. Do not assume permission to publish the project publicly.

## 0.1.2-alpha feedback changes

- Optional immersive Android navigation (Settings); swipe an edge to reveal controls temporarily.
- Original sentence displayed once with inline word selection, highlighted selection and independent scrolling. Long originals have bounded height and follow controller selection.
- Translation/Word/Kanji tabs remain visible; secondary actions live in the scrolling Actions / Settings section. App title appears only in settings.
- Dismissible, expandable status messages. Dynamic display list excludes our own capture virtual display and destinations Android rejects.
- Persistent per-line overlays selecting their parent OCR block. L1 toggles visibility; right stick continues switching tabs.
- Overlay windows explicitly opt out of inset fitting and screen-edge repositioning. Geometry diagnostics include requested and actual first-window position/size. Dimension changes reject stale overlays.
- No new global controller interception, continuous OCR, root or game pause.

Physical alignment and immersive/touch behavior remain UNVERIFIED until retested on Thor. The supplied photo established a mismatch, not its exact cause. This release removes window fitting as a possible cause and provides diagnostics for remaining firmware behavior.

## 0.1.4-alpha: live detection and media

- Automatic detection updates upper highlights independently of the lower consultation. R1 explicitly registers a fresh frame; tapping a highlight commits that exact snapshot and opens the selected block.
- OCR samples at most once per 1.5 seconds normally (5 seconds under moderate thermal pressure), one operation in flight. Moving backgrounds no longer prevent detection. Very brief text may be missed.
- One empty OCR result is tolerated; two consecutive empty results remove stale highlights. Manual empty captures clear immediately.
- Overlay windows are reused. Capture temporarily hides them across two UI frame callbacks and restores them as soon as an image is acquired, before OCR completes. Some flicker may remain; zero flicker is not claimed.
- Start sends media play/pause once per press, only with Jappo focused. Android chooses the player; delivery does not prove playback changed. Key mappings and actions are separate for future rebinding; no rebinding UI yet.
- Settings → Reader orientation: System / Landscape / Portrait. This does not rotate another application's display.
- Capture observes the source display, rechecks dimensions/rotation before requests and invalidates obsolete results. Window contexts are reused instead of allocated per sample.
- Existing PR #1 remains the base of this work; branch protections are not bypassed.

Diagnostic export and physical automatic-mode test protocol: docs/AUTOMATIC_DIAGNOSTICS.md. No capture content is included in exported reports.

0.1.7 separates Settings/Actions, rotates directional controls and handles D-pad keys/HAT before UI focus. Physical Thor mapping remains to verify. Overlay flicker investigation: docs/OVERLAY_CAPTURE_LIMITS.md (not fixed).

0.1.8 removes absolute input rotation. Settings offers six-step control calibration per position (original input when uncalibrated) and Manga page reading order. See docs/CONTROL_CALIBRATION.md. Previous 0.1.7 physical input assumptions were invalid on Thor.
