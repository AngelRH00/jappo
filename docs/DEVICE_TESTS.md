# Screen capture acceptance checklist

Target: Android 13 on Thor; record device build and source app/version. Cover video playback, games and static readers independently.

- [ ] Record display IDs, sizes, orientation and which display is default.
- [ ] Open Jappo below and source app above; neither replaces the other.
- [ ] Accept capture; screenshot contains source app, not Jappo or a black frame.
- [ ] Deny capture; app remains usable. Stop and restart capture with fresh consent.
- [ ] Tap detected upper block; correct text opens below. Outside touches still reach the game as permitted by Android.
- [ ] Verify no overlays enter OCR; verify expiration and no imported-image overlays.
- [ ] Test R1, A/B, D-pad, left stick, right Z/RZ axes with Jappo focused.
- [ ] Test source app-focused input separately; no global shortcut guarantee.
- [ ] Capture text; original copying and correction trigger the expected analysis.
- [ ] Download Japanese/English model; disable network and verify OCR, readings, dictionary and translation.
- [ ] Cancel download confirmation; verify no download starts. Delete models; dictionary remains.
- [ ] Enable automatic mode over stable dialogue; animated background does not interrupt current consultation.
- [ ] Rotate, switch applications, revoke projection and close app; no orphan overlay or capture session.
- [ ] Compare six visual references with independently reviewed transcriptions. Record character errors, segmentation errors and box alignment.
- [ ] Measure capture-to-result p50/p95, peak memory and battery/thermal effects alongside source app.

All device checks are initially UNVERIFIED. Compilation and host tests do not satisfy these checks.

## 0.1.4 live detection and orientation
- [ ] Video changes text while lower consultation remains unchanged.
- [ ] R1 during OCR queues one manual registration; selecting another phrase cancels an older replacement.
- [ ] Touch a highlight while new OCR finishes: the touched snapshot opens, not another indexed block.
- [ ] Text removal clears boxes after two empty samples; no text is translated until explicitly consulted.
- [ ] L1 hide/show during acquisition recovers visible overlays without suspending automatic detection.
- [ ] Start pauses/resumes the system-selected media player; holding Start does not toggle repeatedly.
- [ ] A non-media app does not receive a promised universal pause.
- [ ] Portrait/landscape reader settings preserve consultation; source display can rotate independently.
- [ ] Rotate source during capture/OCR: old results are discarded and next frame uses new dimensions.
- [ ] Measure energy with moving video: OCR on periodic frames is more expensive than previous signature-only checks.
- [ ] Stop/restart leaves no overlays, pending frame callbacks or display listeners.


## 0.1.5-alpha additions (physical Thor still required)

- With reader below and a source above, choose Follow upper display. Rotate both ways and invert the device.
- Test Full sensor independently, plus all four fixed orientations. After rotation capture again and check every overlay edge.
- Existing explicit Portrait preference remains fixed: change to Follow upper display to enable following.
- Select a phrase: Kana should appear below words; switch to Romaji and Hidden. Punctuation/newlines must remain.
- Check unknown names: do not infer that a displayed dictionary reading is contextually certain.
- Open/close Actions repeatedly while scrolled: its top toggle must remain visible and reopening must expose controls.
- Capture a manga page, select one bubble by dragging on the upper screen, enable Vertical order and press R1.
- Compare both text and order against the original. Wrong glyphs remain possible even with correctly aligned boxes.
- Change source orientation: custom region should clear, previous consultation should remain, and the next capture should use new geometry.
- Cancel region selection, toggle automatic, stop capture, and deny overlay permission: no lingering selection window.
- Import a screenshot after selecting a live region: the image must not use that unrelated region.
- Confirm R1 and touching highlights still commit the consultation, while live OCR alone does not.


## 0.1.7 controls and header

Verify Settings left / Actions right remain accessible independently.
Test D-pad buttons and left stick in each of four rotations; test right-stick tabs/phrase changes.
One D-pad press must produce one move even if the device emits both key and HAT.
Diagnostics include dpad_key_events, last_dpad_key, hat_events and last_hat_x/y.
The firmware may already rotate input; physical Thor behavior must be checked before declaring mapping correct.
Kanji reading notice is a small secondary footer. Reader-screen names avoid internal display IDs.
Automatic highlight flicker remains unresolved; see OVERLAY_CAPTURE_LIMITS.md.


## 0.1.8 calibration and manga ordering

Follow docs/CONTROL_CALIBRATION.md in normal and portrait positions.
Without calibration, original input is restored; no absolute display rotation is applied.
Calibrate all six movements, verify four directions on each control, rotate and calibrate again.
Return to the first position and confirm its mapping was retained.
Cancel a partial recalibration and confirm the old saved profile remains.
Enable Manga page reading order, select the page area excluding system/browser bars and press R1.
Verify ordered blocks begin in the upper row and proceed right-to-left. Complex panel layouts
and text that OCR omitted are not solved by ordering.
