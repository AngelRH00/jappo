# Optional offline manga refinement
Standard builds without model assets continue to use ML Kit. For the refinement build,
pass -PmangaOcrAssets=/path/to/assets. Under manga-ocr/ include:
- encoder_model_q4.onnx: 76090259d3e3eefa4cde6390f054ba48339725f2ecbdd3cfb7a2e4be0ad8d1d7
- decoder_model_int8.onnx: 2e7177d2b0a59f1c612b694ed70c13971bee765cc2b2bc7bc9376e4753652f27
- vocab.txt: 344fbb6b8bf18c57839e924e2c9365434697e0227fac00b88bb4899b78aa594d

Models: onnx-community/manga-ocr-base-ONNX at f9023406bb2f6b17df67bc4a327c56ecd20611f0,
derived from kha-white/manga-ocr-base (Apache-2.0); vocabulary from revision
aa6573bd10b0d446cbf622e29c3e084914df9741. Runtime: Microsoft ONNX Runtime 1.23.2 (MIT).
Verify redistribution notices before publishing a model-bearing release.

The reader shows ML Kit text immediately, refines the active eligible region, then
warms the next one. Native inference uses one serial queue; stale selections cannot
apply results. The snapshot cache retains bounded grayscale thumbnails in memory.
A private, locally supplied fixture is required for MangaRefinementTest.
