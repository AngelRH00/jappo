# Controls — observed mapping, not absolute display rotation

0.1.8 removes the automatic rotation introduced in 0.1.7. Without a saved calibration,
the original input vectors are used. No display-angle formula is applied to raw input.

For each screen position used:
1. Hold the console in that position and open Settings → Calibrate controls in this position.
2. Press D-pad UP and RIGHT relative to the visible screen.
3. Push left stick UP and RIGHT.
4. Push right stick UP and RIGHT.
Release between steps. Keep the console in the same position throughout.

Each input path has its own observed orthogonal basis. The D-pad path first seen (keys or HAT)
is selected, so a duplicate alternate path does not move twice after calibration.
Mappings are stored locally per reader display rotation and automatically selected on return.
Do not infer mappings for uncalibrated positions: firmware can transform keys and sticks differently.
Changing controllers may require recalibration; profiles are for the current controller, not per-device IDs.
Cancellation and invalid/non-perpendicular input do not overwrite existing profiles.
Changing rotation during input cancels incomplete calibration.

## Manga order
Manga page reading order is separate from Vertical text for a single bubble.
The page option orders recognized blocks into overlapping horizontal rows, top to bottom,
then right to left inside each row. This is a geometric heuristic, not panel-layout recognition.
It cannot recover omitted OCR text or guarantee reading order in irregular/interleaved panels.
Touch selection and controller navigation use the same reordered scan indices.
