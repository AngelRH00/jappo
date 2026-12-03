# Limited manga evaluation — 0.1.5-alpha

## Method

Android 13 x86_64 emulator, bundled Japanese ML Kit through Jappo's actual OcrEngine.
One privately supplied 1080 x 1920 screenshot; the image and crops are not redistributed.
Two manually identified bubbles at (260,784)-(400,970) and (563,1150)-(700,1335).
Nine reported variants: original plus each crop at 1x, 2x, 4x and optional vertical ordering.
This is a diagnostic sample, not a statistically meaningful accuracy benchmark or a comparison of OCR engines.
Emulator timing is not Thor latency, battery, thermal or leak evidence.

## Observations

Full-page OCR broke phrases into short fragments and also recognized browser chrome/page numbers.
Cropping the lower-left bubble recovered most of the intended dialogue but still confused small glyphs.
Scaling 2x and 4x did not consistently improve recognition; no always-on enlargement was added.
For the lower-right bubble the crop returned the two columns in reverse order.
Ordering detected lines right to left yielded the intended column sequence, while punctuation still differed.
Vertical ordering changes sequence only: it neither repairs characters nor reconstructs missing text.

## Implementation and limits

Select an upper-screen OCR region by dragging. Keep one bubble in the region when enabling vertical order.
The crop reduces unrelated text and maps returned boxes back to the original capture coordinates.
Vertical ordering sorts detected line centers right to left and then top to bottom. It is an explicit heuristic,
not a panel-layout analyzer; fragmented columns, furigana and multiple bubbles may still produce wrong order.
Do not rotate Japanese glyphs by 90 degrees to simulate vertical OCR.
Do not silently replace plausible-looking misread kanjis. Correction remains available in the reader.
Regions reset when display geometry changes. Screenshot imports ignore live screen regions.
No new model or heavy image-processing dependency was introduced.

## Reproduce privately

Build and install debug and debugAndroidTest APKs on an Android 13 test device/emulator.
Provide files under the debug application's private files directory using adb shell run-as dev.jappo:
- ocr-evaluation.png
- ocr-evaluation-regions.json: array of objects with name, left, top, right, bottom integer fields.

Run:
adb shell am instrument -w -e class dev.jappo.OcrEvaluationTest dev.jappo.test/androidx.test.runner.AndroidJUnitRunner

Read files/ocr-evaluation-result.json using run-as. The test skips if local fixtures are absent.
It also checks that OCR on normalized regions returns boxes inside the original selected bounds.
Keep fixtures and screenshots private; never commit them to the public repository.
