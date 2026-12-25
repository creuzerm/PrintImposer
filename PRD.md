# Product Requirements Document (PRD) — Print Imposer

## 1. Overview & Problem Statement

Standard mobile PDF viewers and OS print dialogs handle simple 1-up printing and occasionally single-signature booklet printing, but fall short for bookbinding, craft printing, and large-format tiling:

- **Single-signature limitation:** Built-in printer booklet drivers treat an entire document as one signature. Printing a 48- or 100-page PDF in driver booklet mode creates an unmanageably thick fold with severe spine creep.
- **No mobile multi-mode imposition:** Android users lack an offline, privacy-preserving tool that takes an existing PDF or set of images and outputs a print-ready imposed PDF across Poster, Multi-Signature Booklet, Half-Page / N-Up (including Cut & Stack), and Folded Zine layouts—with live visual verification before printing.

**Print Imposer** solves this on Android by pairing a pure-Kotlin imposition math engine with vector PDF Form XObject rendering (`pdfbox-android`) and Android's native `PrintManager`, Storage Access Framework (SAF), and Share sheet.

---

## 2. Target Users & Core Journeys

### Target Users
- **Bookbinders & Zine Makers:** Sewing multi-signature booklets, folding 8-page pocket zines, or printing 4-up quarto signatures.
- **Crafters, Teachers & Makers:** Tiling large patterns, charts, and signage into multi-page posters with overlap bands and trim marks.
- **Office & Planner Users:** Printing half-page planners, flashcards, or handouts using 2-Up, N-Up, or Cut & Stack imposition.

### Primary User Journey
1. **Open Source Document:** Pick a PDF or multiple images via SAF, open via Android `ACTION_VIEW` ("Open With") or `ACTION_SEND` / `ACTION_SEND_MULTIPLE` ("Share"), or load a built-in numbered sample document.
2. **Choose Imposition Mode:** Switch between **Poster**, **Booklet**, **N-Up**, and **Zine** tabs.
3. **Configure & Inspect Blueprint:** Adjust paper size, signature size, overlap, margins, creep, or ordering while watching the live **Blueprint** sheet diagram update immediately (showing page numbers, `180°` rotations, fold creases, cut lines, and slit marks).
4. **Generate & Preview PDF:** Render the vector output PDF and toggle to the **PDF** preview pane to inspect actual rasterized pages before committing ink or paper.
5. **Print, Save, or Share:** Spool directly to Android's system **Print** dialog (`PrintManager`), export via **Save** (`CreateDocument`), or **Share** via `FileProvider`.

---

## 3. Functional Requirements

### FR-1: Source Document Ingestion & Sample Generation
- **FR-1.1 PDF Ingestion:** Load single or multi-page PDFs (`application/pdf`), reading `CropBox` (falling back to `MediaBox`) and normalizing `/Rotate` (`90°`/`270°`) into visual page dimensions.
- **FR-1.2 Image Ingestion:** Load single or multiple images (`image/*`) via picker or Share sheet, inspecting visual dimensions via `inJustDecodeBounds` + `ExifInterface` orientation without altering original aspect ratios.
- **FR-1.3 Headless Share Target:** Receive `ACTION_SEND` and `ACTION_SEND_MULTIPLE` through a dedicated translucent `ShareReceiverActivity` (`singleInstance`, `excludeFromRecents`, `noHistory`, `taskAffinity=""`) that stages `content://` streams off the main thread before forwarding to `MainActivity` (`singleTask`). Only `content://` links served by other apps are accepted (no `file://`, no own `FileProvider` links), and `MainActivity` opens only staged files inside the share cache folder (`IncomingFilePolicy`).
- **FR-1.4 Built-In Test Samples:** Generate crisp on-device vector sample PDFs (16-page numbered booklet, 8-page numbered zine, and 4-quadrant poster alignment graphic) so every mode can be tested immediately without external files.

### FR-2: Poster Mode (Multi-Page Tiling)
- **FR-2.1 Sizing Modes:** Support **Grid (`Columns × Rows`, 1–12)** (fitting artwork into the combined printable grid) and **Scale % (`100%–600%`)** (automatically calculating required columns and rows).
- **FR-2.2 Overlap & Margins:** Configurable printer margin (`0–20 mm`) and glue/tape overlap (`0–25 mm`) with exact step arithmetic (`step = printableDimension - overlap`) so adjacent tiles share identical overlapping artwork bands.
- **FR-2.3 Guides & Tile Labels:** Optional outer corner crop marks, dashed interior overlap seam guides, bottom-margin `R{row}·C{col}` tile identifiers, and optional grid centering.

### FR-3: Booklet & Multi-Signature Mode
*(Ported from `creuzerm/PDF-Signature-Imposer`)*
- **FR-3.1 Binding Sub-Modes:** Support **Single Booklet** (all pages padded to multiple of 4) and **Multi-Signature** (sequential signatures of `4, 8, 12, 16, 20, 24, 28, 32, 36, 40` pages; never interleaving pages across signatures).
- **FR-3.2 Optimal Auto-Selection:** Automatically calculate signature sheet counts, signature totals, and blank padding counts, highlighting and pre-selecting the option in `16–32` pages that adds the fewest blank pages.
- **FR-3.3 Inside-Cover Flyleaves:** Optional toggle inserting a blank inside-front flyleaf after Page 1 and a blank inside-back flyleaf before the final page (when page count ≥ 2).
- **FR-3.4 Creep & Duplex Controls:** Progressive spine creep compensation (`0.0–5.0 mm` shifting inner sheets toward the spine), **Short-Edge** vs **Long-Edge** duplex flip (`180°` back-side rotation and slot swap), **Left-to-Right** vs **Right-to-Left** binding direction, configurable outer margin, center gutter, and fold tick marks.
- **FR-3.5 Output Styles:** Emit either **2-Up Printer Spreads** (landscape sheets ready for direct duplex printing) or **Shuffled Single Pages** (reordered portrait pages for external booklet print drivers).

### FR-4: Half-Page & N-Up Mode
- **FR-4.1 Grid Presets & Custom:** Provide **Half-Page (2-Up)**, **Quarter (4-Up)**, **6-Up**, **9-Up**, and **Custom Grid (`1–6 × 1–6`)**.
- **FR-4.2 Page Ordering Modes:**
  - **Sequential:** Left-to-right, top-to-bottom across sheets.
  - **Repeat Same Page:** Fills every slot on a sheet with the same source page (tickets, flyers, cards).
  - **Cut & Stack:** Orders pages down through the sheet stack (`slot * sheetCount + sheetIndex`) so cutting the printed stack and stacking piles yields pages `1..N` in sequence.
- **FR-4.3 Scaling & Cut Guides:** Choose **Fit inside slot** (`CONTAIN`) or **Fill slot** (`COVER`), configurable margins/gutters, and dashed cut lines between cells.

### FR-5: Folded Zine & Card Mode
- **FR-5.1 8-Page Mini-Zine:** Single-sided landscape `4×2` imposition per 8 pages (`Top @ 180°: [7, 6, 5, 4]`, `Bottom @ 0°: [8, 1, 2, 3]` in 1-based page numbers) with vertical/horizontal fold creases and a highlighted center slit cut guide across the middle two columns.
- **FR-5.2 4-Up Quarto Signature:** Head-to-head duplex `2×2` imposition per 8 pages (`Front Top @ 180°: [5, 4]`, `Front Bottom @ 0°: [8, 1]`; `Back Top @ 180°: [3, 6]`, `Back Bottom @ 0°: [2, 7]`) with center fold lines.
- **FR-5.3 French-Fold Card:** Single-sided `2×2` quarter-fold card layout (`Top @ 180°: [1, 4]`, `Bottom @ 0°: [2, 3]`) with fold guides.

### FR-6: Vector PDF Generation Engine
- **FR-6.1 Vector Preservation:** Import source PDF pages once per unique index via `LayerUtility.importPageAsForm` (`PDFormXObject`) and place via shared affine transformation matrices (`PlacementTransformMath`) with slot clipping so vector text and line art stay sharp at any zoom or tile scale.
- **FR-6.2 Image Embedding:** Decode images once with EXIF rotation applied and embed losslessly (`LosslessFactory.createFromImage`), drawing via affine transforms inside the target slot clip rectangle.
- **FR-6.3 Safe Blank Pages:** Write non-empty invisible text operators onto blank/flyleaf slots so downstream PDF viewers and print spoolers never fail on missing content streams.

### FR-7: Preview, Print, Save & Share
- **FR-7.1 Dual Preview:** Toggle between instant **Blueprint** diagrams (drawn directly from `ImpositionPlan` on Jetpack Compose `Canvas`) and **PDF** rasterized output pages (`android.graphics.pdf.PdfRenderer`), with `<` / `>` sheet navigation and automatic stale-output tracking whenever settings change.
- **FR-7.2 PrintManager Integration:** Stream the generated PDF via `PdfPrintAdapter` directly to Android's system print dialog, mapping `PaperSize` (`US Letter`, `US Legal`, `Tabloid`, `A4`, `A3`, `A5`, `Half Letter`) and sheet orientation to `PrintAttributes.MediaSize`.
- **FR-7.3 Export & Share:** Save output PDFs via SAF `CreateDocument("application/pdf")` or share via `FileProvider` (`${applicationId}.fileprovider`).

### FR-8: Self-Documenting Help & Progressive Disclosure
- **FR-8.1 Inline Help & Tap-to-Expand Callouts:** Centralize vendor-neutral explanations (`summary`, `whenToUse`, `example`) in `ImpositionHelpCatalog`, pair controls with concise hints and `?` detail popovers, and place secondary sliders/toggles inside collapsible **Advanced Options** cards.
- **FR-8.2 Navigation Guide & Persisted Hint Toggle:** Provide an **App Navigation & Help Guide** bottom sheet with direct mode jump buttons and a persisted **Show Inline Help Hints** toggle (`SharedPreferences`, updating UI immediately without invalidating generated PDFs).

---

## 4. Non-Functional Requirements

- **100% Offline & Zero Telemetry:** The app declares **no `INTERNET` permission**; all PDF parsing, imposition, rendering, and sample generation run locally on-device.
- **Pure-Kotlin Domain Isolation:** `com.creuzerm.printimposer.imposition` contains zero Android framework imports, enabling fast deterministic JVM unit testing of all geometry and imposition math.
- **Zero PII & Vendor Neutrality:** All source, documentation, help text, and sample assets remain free of personal details, local filesystem paths, and third-party brand names.
- **Toolchain Compatibility:** Builds on JDK 17 or newer and Android SDK 37.2 (`compileSdk` 37.2, `minSdk = 26`, `targetSdk = 34`, AGP `9.4.1`, Kotlin `2.5.0`).

---

## 5. Technical Architecture

| Layer | Package / Components | Responsibility |
| --- | --- | --- |
| Domain Engine | `com.creuzerm.printimposer.imposition` | `PosterImposer`, `BookletImposer`, `NUpImposer`, `ZineImposer`, `PlacementTransformMath`, `ImpositionHelpCatalog` |
| PDF Pipeline | `com.creuzerm.printimposer.pdf` | `SourceDocumentLoader`, `SamplePdfGenerator`, `PdfImpositionRenderer`, `PdfPreviewRenderer` |
| Print Output | `com.creuzerm.printimposer.print` | `PdfPrintAdapter` (`PrintDocumentAdapter` + `PrintManager` launcher) |
| UI & Lifecycle | `com.creuzerm.printimposer` & `.ui` | `MainActivity`, `ShareReceiverActivity`, `MainViewModel`, `PrintImposerApp`, `SheetBlueprintCanvas`, `ModeControls`, `HelpNavigationSheet` |

---

## 6. Verification & Acceptance Criteria

- **Unit Tests (`./gradlew testDebugUnitTest`):**
  - Sequential multi-signature ordering parity with `PDF-Signature-Imposer` (16-page, 100-page, flyleaves, optimal auto-selection `16–32`, creep shifts, long-edge duplex flip, R-to-L binding, shuffled singles).
  - Poster tile overlap math, `Scale %` sheet count calculation, clip bounds, and tile labels.
  - N-Up sequential, repeat, and exact Cut & Stack pile reconstruction.
  - Zine 8-page mini-zine, 4-up quarto, and French-fold panel mapping & slit marks.
  - Affine transform accuracy across `0°`, `90°`, `180°`, and `270°`.
  - Help catalog completeness (`summary <= 180` chars, all modes covered, zero PII tokens).
- **Static & Build Checks:** `./gradlew lintDebug assembleDebug` exits `0` with zero Lint errors and produces a valid debug APK.

---

## 7. Out-of-Scope & Roadmap

Deferred enhancements and post-v1 distribution tasks are tracked in [TODO.md](TODO.md).
