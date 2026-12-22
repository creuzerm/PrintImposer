# Print Imposer — Backlog & Future Enhancements

Items intentionally deferred outside the v1 core scope:

- [x] **Signed Release CI & Obtainium Distribution:** Added `.github/workflows/release.yml` with PII-free release signing secrets, `SHA256SUMS.txt`, SLSA build provenance (`actions/attest-build-provenance`), and an importable Obtainium JSON profile in `README.md`.
- [ ] **Instrumented Compose UI Tests:** Add Android 14 emulator Compose UI tests (`connectedDebugAndroidTest`) covering sample loading, tab switching, Blueprint/PDF toggle, and SAF export triggers.
- [ ] **Custom Page Ranges & Reordering:** Allow filtering specific page ranges (e.g., `1-4, 7, 10-20`), inserting blank spacer pages, or reversing page order before imposition.
- [ ] **Custom Paper Sizes:** Allow entering arbitrary width/height in mm or inches beyond the built-in paper presets (`Letter`, `Legal`, `Tabloid`, `A4`, `A3`, `A5`, `Half Letter`).
- [ ] **Booklet Creep Preview Overlay:** Visualize creep shift guidelines directly in the Blueprint canvas when creep > 0 mm.
- [ ] **Saved Presets:** Persist named user imposition profiles (e.g., "A5 Journal 16pp Sig", "3×3 Craft Poster").
