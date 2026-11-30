# Initial engineering decisions

- Android 13 / Eden 0.2.1 provided by requester; do not require root.
- Kotlin native with Compose; avoid a cross-platform bridge for capture/window/input lifecycle.
- ML Kit bundled Japanese OCR; optional ML Kit translation. No paid APIs or private endpoints.
- Kuromoji IPADIC selected for first integrated alpha, not claimed superior to Sudachi without a benchmark.
- Official EDRDG English data bundled for reliable offline lookup; derived SQLite license and source hashes included.
- Manual pause only: cross-app pause unsupported until a compatible mechanism is proven.
- Git local, no remote/public publication without owner choice.
- Upper overlay only for a matching default-display capture; fixed short expiry until scene tracking is validated.
- First release explicitly alpha: arbitrary ROI, configurable input and richer OCR preprocessing remain follow-ups.
- Overlay gravity uses physical LEFT intentionally, irrespective of UI locale: OCR boxes are physical screenshot coordinates. Only this specific RTL lint warning is suppressed.
- Controller events use Compose preview handling with public Activity key fallbacks, not restricted ComponentActivity dispatch APIs.
