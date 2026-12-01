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
