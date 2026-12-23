# Print Imposer — Backlog & Future Enhancements

Items intentionally deferred outside the v1 core scope:

- [x] **Signed Release CI & Obtainium Distribution:** Added `.github/workflows/release.yml` with PII-free release signing secrets, `SHA256SUMS.txt`, SLSA build provenance (`actions/attest-build-provenance`), and an importable Obtainium JSON profile in `README.md`.
- [ ] **Instrumented Compose UI Tests:** Add Android 14 emulator Compose UI tests (`connectedDebugAndroidTest`) covering sample loading, tab switching, Blueprint/PDF toggle, and SAF export triggers.
- [ ] **Custom Page Ranges & Reordering:** Allow filtering specific page ranges (e.g., `1-4, 7, 10-20`), inserting blank spacer pages, or reversing page order before imposition.
- [ ] **Custom Paper Sizes:** Allow entering arbitrary width/height in mm or inches beyond the built-in paper presets (`Letter`, `Legal`, `Tabloid`, `A4`, `A3`, `A5`, `Half Letter`).
- [ ] **Booklet Creep Preview Overlay:** Visualize creep shift guidelines directly in the Blueprint canvas when creep > 0 mm.
- [ ] **Saved Presets:** Persist named user imposition profiles (e.g., "A5 Journal 16pp Sig", "3×3 Craft Poster").

## Security & maintenance (from the December 2026 code review)

- [x] **Files from other apps:** Open with and Share accept only `content://` links from other apps, `MainActivity` opens only staged files inside the share cache folder, and cache file extensions are sanitised (`IncomingFilePolicy`). Workflows use read-only tokens by default and pass tag names through `env`.
- [ ] **Turn on Dependabot alerts (owner):** Settings → Code security. They are off, so nothing warns about known problems in `pdfbox-android` or the AndroidX libraries.
- [ ] **Toolchain refresh:** AGP 8.5.2, Gradle 8.7, Kotlin 2.0.21, `compileSdk`/`targetSdk` 34, Compose BOM 2024.09 and the AndroidX libraries are a year or more old. Update together with ThermalBannerPrinter, ThermalBannerIcons and ezsign, which share the same setup.
- [ ] **Check `pdfbox-android` 2.0.27.0:** it parses user-supplied PDFs. Look for newer releases and advisories (upstream PDFBox 2.0.x has had denial-of-service fixes for crafted PDFs) once Dependabot is on.
- [ ] **Pin GitHub Actions to commit SHAs** (version in a comment) and add `.github/dependabot.yml` for `github-actions` and `gradle` so pins stay current.
- [ ] **Gradle wrapper checksum:** add `distributionSha256Sum` to `gradle/wrapper/gradle-wrapper.properties` from the official Gradle checksum page, ideally with the toolchain refresh.
- [ ] **Cache limits:** files copied into `cache/inputs` and `cache/shared` have no size cap and are never pruned (only `cache/exports` is). Cap single copies and prune old inputs.
- [ ] **Developer-verification note:** confirm the README's sideloading note (menu path, `adb` behaviour) against Google's current guidance before the 2027 rollout.
