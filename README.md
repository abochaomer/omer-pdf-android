# Omer PDF for Android (عمر PDF للأندرويد)

Fast, lightweight, 100% offline Android PDF Reader, Annotator, Toolkit, and **Ultra-HD Lossless Camera Document Scanner** built with **Kotlin + Jetpack Compose**.

## Key Highlights

1. **Ultra-HD Camera Document Scanner (أعلى جودة ممكنة لحفظ الصور والـ PDF):**
   - **Pro Full-Sensor Camera (`CameraX`):** Captures at `ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY` + `CAPTURE_MODE_MAXIMIZE_QUALITY` (100% native camera sensor megapixels, zero downscaling), with live MP/resolution badge, Torch toggle, and 4-Corner Perspective Homography Deskew (`Matrix.setPolyToPoly`).
   - **AI Smart Auto-Scanner (`Google ML Kit`):** 1-tap auto-edge detection, shadow removal, and multi-page batch scanning.
   - **4 Precision Document Filters:** Original Full-Res, Magic Crisp Color (shadow removal + vivid ink), Adaptive Sharp B&W (Bradley-Roth integral thresholding), and HD Grayscale.
   - **Lossless & Max-Quality Export:**
     - **Lossless PNG 100%** (`Pictures/OmerPDF Scans` via MediaStore — zero compression loss, preserves every camera pixel).
     - **Ultra JPEG 100%** (100% JPEG quality at full native resolution).
     - **Ultra-HD PDF** (`Download/OmerPDF` — embeds lossless `LosslessFactory` streams or `100%` JPEG in Fit-to-Image or A4 pages).

2. **Bilingual RTL Arabic + English & Dark/Light Themes:**
   - Instant runtime switching (`عربي` ↔ `EN`) and Dark/Light palette matching Omer PDF Desktop, while keeping the PDF canvas un-mirrored.

3. **Fast PDF Reader, Smart Dark Mode, Annotations & Signatures:**
   - Hardware-accelerated `PdfRenderer` + `PDFBox-Android` for password-protected PDFs, Arabic/English search, Outline + User Bookmarks (`bookmarks.json`), Smart Dark Mode, Sepia Eye-Care Mode, Freehand Pen, Highlighter, Shapes, Arabic/English Text Boxes, Sticky Notes, and Saved Transparent PNG Signatures.

4. **7 Offline PDF Tools:**
   - Merge PDFs, Split/Extract Pages, Visual Organize/Rotate Pages Grid, Images to PDF, PDF to High-Res Images (up to 600 DPI Lossless PNG), Compress PDF, and AES-256 Password Protect/Unlock.

## Output APK
- Ready-to-install APK: `dist/OmerPDF-Android-v1.0.0.apk`
