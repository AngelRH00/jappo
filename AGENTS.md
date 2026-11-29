# Sangurasu project conventions

- Canonical project and Git root: `F:\NASCODEX\sangurasu`, accessed from this Linux host through `/mnt/nascodex/sangurasu` (NASCODEX share).
- Work in this checkout. Do not create a second independent repository in the assistant workspace.
- Target validation device: AYN Thor, Android 13; initial emulator: Eden 0.2.1.
- Keep capture, screen overlays, language analysis, dictionary data, translation and UI responsibilities separate.
- No paid services, root, hidden APIs, global input interception or public publication without a new explicit request.
- Run dictionary tests and Gradle unit tests/lint/build before delivering an APK. Report device-only checks as unverified until performed on Thor.
- Do not commit local SDK paths, signing keys, caches, APKs or generated dictionaries. Maintain source hashes and license notices for dictionary releases.
- The first alpha does not imply full completion of the phase-one roadmap. Track remaining requirements in README and docs.
