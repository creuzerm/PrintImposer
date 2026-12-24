# Print Imposer (Android)

An offline-first Kotlin + Jetpack Compose Android app for PDF and image print imposition—converting source PDFs or image sets into print-ready PDFs for **posters**, **single-signature and multi-signature booklets**, **half-page / N-up sheets**, and **folded zines**.

Inspired by and porting the multi-signature booklet imposition logic from [PDF-Signature-Imposer](https://github.com/creuzerm/PDF-Signature-Imposer) into a native mobile studio with live sheet blueprints, rendered PDF previews, direct Android `PrintManager` printing, SAF export, and Share sheet integration.

---

## Features

- **Open PDFs, Images, or Built-In Samples:** Pick PDFs or multiple images (`PNG`/`JPG`/`WebP`), open directly via Android **Open With** or **Share** sheet, or generate a 16-page numbered booklet, 8-page mini-zine, or poster alignment test PDF inside the app.
- **Poster Mode:** Tile a page or image across an `R × C` grid or exact `Scale %` (`100%–600%`) with configurable glue/tape overlap, printer margins, outer crop marks, overlap seam guides, and `R·C` tile labels.
- **Booklet & Multi-Signature Mode:**
  - Single-booklet and sequential multi-signature imposition (`4–40` pages per signature, auto-selecting the fewest-blanks option in `16–32`),
  - Automatic inside-cover blank flyleaves,
  - Progressive spine creep compensation (`0–5 mm`),
  - Short-edge or long-edge duplex flip, Left-to-Right or Right-to-Left binding direction,
  - Output as **2-Up Printer Spreads** or **Shuffled Single Pages** (for external booklet drivers).
- **Half-Page & N-Up Mode:** 2-Up (`Half-Page`), 4-Up, 6-Up, 9-Up, or custom grids (`1–6 × 1–6`) with **Sequential**, **Repeat Same Page**, and **Cut & Stack** ordering plus dashed cut lines.
- **Zine & Card Mode:** 8-Page Mini-Zine (single-sided landscape with fold creases & center cut slit), 4-Up Quarto Signature (head-to-head duplex), and French-Fold Cards.
- **Live Blueprint & PDF Preview + Direct Print:** Inspect the interactive **Blueprint** diagram or **Rendered PDF** preview page-by-page, then **Print** via Android `PrintManager`, **Save** via Storage Access Framework, or **Share** the output PDF.

## Install with Obtainium

1. In [Obtainium](https://obtainium.impersonr.dev/), tap **Add App** and enter:
   - **App Source URL:** `https://github.com/creuzerm/PrintImposer`
   - **APK Filter RegEx:** `.*-release\.apk$`
2. Or import this JSON config directly into Obtainium (**Import/Export → Obtainium Import**):

```json
{
  "id": "com.creuzerm.printimposer",
  "url": "https://github.com/creuzerm/PrintImposer",
  "author": "creuzerm",
  "name": "Print Imposer",
  "additionalSettings": "{\"apkFilterRegEx\":\".*-release\\\\.apk$\"}"
}
```

### Verifying Downloaded Releases

Every GitHub Release attaches `SHA256SUMS.txt`, a `.sha256` file, and a GitHub SLSA build provenance attestation:

```bash
sha256sum -c SHA256SUMS.txt
gh attestation verify PrintImposer-v1.0.0-release.apk --owner creuzerm
```

## Documentation

- [Product Requirements Document (PRD)](PRD.md)
- [Backlog & Future Enhancements](TODO.md)
- [Developer Setup & Build Guide](docs/DEVELOPER_SETUP.md)
- [Agent & contributor rules](AGENTS.md)

## Privacy & Unaffiliated Utility Notice

- **100% Offline:** This app declares **no `INTERNET` permission**. All PDF parsing, imposition, rendering, and sample generation run locally on your device.
- **Unaffiliated Open-Source Project:** Print Imposer is an independent open-source utility (MIT License) unaffiliated with any printer manufacturer or operating system vendor.

## Security & Sideloading Notes

- **Files from other apps:** Open with and Share accept only `content://` links served by another app. `file://` links, links to Print Imposer's own storage, and staged file paths outside its share folder are refused, so another app cannot use Print Imposer to read its private files.
- **Untrusted APK Warning:** Only install APKs you built yourself from source or downloaded from official repository releases you trust. Never sideload modified APKs from third-party mirrors.
- **Android developer verification:** Google is requiring sideloaded apps on certified Android devices to come from verified developers. Its [announcement](https://android-developers.googleblog.com/2026/03/android-developer-verification.html) describes an "advanced flow" for installing apps from unverified developers: turn on developer mode, confirm no one is pressuring you, restart, wait one day the first time, then confirm with your fingerprint, face or PIN. You can then allow such installs for 7 days or indefinitely, with a warning before each one. Check Google's current guidance if an update blocks installing or updating this app.
