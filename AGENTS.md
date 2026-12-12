# Jappo project conventions

- Canonical project and Git root: `\\array\NAS_ANGEL\Proyectos\Jappo`, accessed locally at `/mnt/raid5/Proyectos/Jappo`. The old Windows checkout has been relocated here.
- Work in this checkout. Do not create a second independent repository in the assistant workspace.
- Primary validation device: AYN Thor, Android 13. Capture is app-independent: test video players, games and readers. No emulator-specific compatibility requirement.
- Keep capture, screen overlays, language analysis, dictionary data, translation and UI responsibilities separate.
- No paid services, Android root, hidden APIs, global input interception or public publication without a new explicit request.
- Run dictionary tests and Gradle unit tests/lint/build before delivering an APK. Report device-only checks as unverified until performed on Thor.
- Do not commit local SDK paths, signing keys, caches, APKs or generated dictionaries. Maintain source hashes and license notices for dictionary releases.
- The first alpha does not imply full completion of the phase-one roadmap. Track remaining requirements in README and docs.

- Keep native OCR inputs/models alive until the underlying SDK task actually completes; coroutine cancellation alone is not completion.
- Resource release must serialize with active use. Keep automatic frame requests bounded, and do not recreate full-size Bitmaps just to check for visual changes.
- Keep LeakCanary in the separate leakCheck build. Do not claim leak freedom or thermal safety from host tests, lint, or fake-resource cycle tests.
- Format Kotlin with ktfmt Kotlin language style. Preserve clear ownership across main/decoder threads and dispose callbacks only if still owned by the current UI.

- Keep live detection separate from committed consultation: only explicit capture or selection replaces the reader. Bind overlay input to its snapshot.
- Main is protected. Publish changes through branches and PRs; do not bypass protections.
