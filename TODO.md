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
- [ ] **Watch `pdfbox-android` 2.0.27.0:** it parses user-supplied PDFs and is still its latest release (checked on Maven Central, 2026-12-24), so there is nothing newer to move to. Upstream PDFBox fixes after 2.0.27 aren't in it. Dependabot alerts will flag any advisory once they are on.
- [ ] **Pin GitHub Actions to commit SHAs** (version in a comment). `.github/dependabot.yml` is in place and will keep the pins current.
- [x] **Monthly update pull requests (2026-12-24):** added `.github/dependabot.yml`: one grouped pull request a month for GitHub Actions, and up to two for Gradle (build tools, libraries). Gradle ones are paused (`open-pull-requests-limit: 0`) until the toolchain refresh merges; set the limit to 5 in that change.
- [ ] **Gradle wrapper checksum:** add `distributionSha256Sum` to `gradle/wrapper/gradle-wrapper.properties` from the official Gradle checksum page, ideally with the toolchain refresh.
- [x] **Cache limits (2026-12-24):** copies into `cache/inputs` and `cache/shared` stop at 256 MB, and once a new document has loaded, older copies (more than a minute old) are deleted (`SourceDocumentLoader.pruneInputCache`, `InputCacheTest`). Files a load, copy or export still uses are pinned and skipped, so two documents opened close together can't remove each other's files.
- [x] **Developer-verification note (2026-12-24):** the README now describes the advanced flow as Google's March 2026 announcement does. The old menu path and the claim that `adb` installs are unaffected came from nowhere checkable and were removed.
