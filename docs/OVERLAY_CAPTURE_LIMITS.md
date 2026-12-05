# Overlay flicker investigation — Android 13

The current full-display MediaProjection captures overlays too. Before each requested frame,
Jappo hides its own rectangles and waits for compositor frames, then restores them.
This explains periodic flicker even when OCR is skipped for unchanged samples.

AOSP Android 13 SurfaceControl.Transaction.setSkipScreenshot is annotated @hide:
https://github.com/aosp-mirror/platform_frameworks_base/blob/android-13.0.0_r1/core/java/android/view/SurfaceControl.java

It is not a supported third-party SDK solution. No reflection, root or hidden APIs were added.
FLAG_SECURE protects window content but is not a guarantee of transparent exclusion revealing
the text underneath. Do not mark the overlay secure and claim the underlying OCR is preserved.

No supported transparent overlay-exclusion route has been verified for Thor Android 13.
The capture implementation is therefore unchanged in 0.1.7. Flicker is NOT declared fixed.
L1 can hide highlights while automatic detection continues, at the cost of upper-screen touch selection.
A future product choice may offer a different display/capture presentation, but should not silently
remove live highlights or replace Android's capture consent/security.

References:
https://developer.android.com/media/grow/media-projection
https://developer.android.com/about/versions/14/features/app-screen-sharing

Android 14 app sharing must not be assumed available on Android 13.
