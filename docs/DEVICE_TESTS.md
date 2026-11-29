# Thor / Eden acceptance checklist

Target: Android 13, Eden 0.2.1. Game and device build number to record during testing.

- [ ] Record display IDs, sizes, orientation and which display is default.
- [ ] Open Sangurasu below and Eden above; neither replaces the other.
- [ ] Accept capture; screenshot contains Eden, not Sangurasu or a black frame.
- [ ] Deny capture; app remains usable. Stop and restart capture with fresh consent.
- [ ] Tap detected upper block; correct text opens below. Outside touches still reach the game as permitted by Android.
- [ ] Verify no overlays enter OCR; verify expiration and no imported-image overlays.
- [ ] Test R1, A/B, D-pad, left stick, right Z/RZ axes with Sangurasu focused.
- [ ] Test Eden-focused input separately; no global shortcut guarantee.
- [ ] Capture text; original copying and correction trigger the expected analysis.
- [ ] Download Japanese/English model; disable network and verify OCR, readings, dictionary and translation.
- [ ] Cancel download confirmation; verify no download starts. Delete models; dictionary remains.
- [ ] Enable automatic mode over stable dialogue; animated background does not interrupt current consultation.
- [ ] Rotate, switch applications, revoke projection and close app; no orphan overlay or capture session.
- [ ] Compare six visual references with independently reviewed transcriptions. Record character errors, segmentation errors and box alignment.
- [ ] Measure capture-to-result p50/p95, peak memory and battery/thermal effects alongside Eden.

All device checks are initially UNVERIFIED. Compilation and host tests do not satisfy these checks.
