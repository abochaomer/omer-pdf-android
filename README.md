<div align="center">

<img src="docs/icon.png" width="96" alt="">

# Omer PDF | عمر للمستندات

A fast PDF reader and a full-quality camera scanner with seven PDF tools, all working on your phone with no internet.

<div dir="rtl">قارئ ملفات سريع وماسح ضوئي بالكاميرا بأعلى جودة، ومعاهو سبع أدوات للملفات، والكل بيشتغل في جوالك بدون إنترنت.</div>

[![Download](https://img.shields.io/badge/Download-Android-3ddc84?style=for-the-badge)](https://github.com/abochaomer/omer-pdf-android/releases/latest/download/OmerPDF-Android.apk)
[![Details](https://img.shields.io/badge/App_page-omer--osman.web.app-1d2433?style=for-the-badge)](https://omer-osman.web.app/#app=omer-pdf-android)

![Version](https://img.shields.io/badge/version-1.5.1-blue) ![License](https://img.shields.io/badge/license-MIT-green) ![Ads](https://img.shields.io/badge/ads-none-brightgreen) ![Size](https://img.shields.io/badge/size-20_MB-lightgrey)

</div>

## Screenshots

<img src="docs/screenshots/en-1.webp" width="200" alt="">
<img src="docs/screenshots/en-2.webp" width="200" alt="">
<img src="docs/screenshots/en-3.webp" width="200" alt="">

<div dir="rtl">

## صور من التطبيق

</div>

<img src="docs/screenshots/ar-1.webp" width="200" alt="">
<img src="docs/screenshots/ar-2.webp" width="200" alt="">
<img src="docs/screenshots/ar-3.webp" width="200" alt="">

---

<div dir="rtl">

## عن التطبيق

قارئ ملفات سريع وماسح ضوئي بالكاميرا بأعلى جودة، ومعاهو سبع أدوات للملفات، والكل بيشتغل في جوالك بدون إنترنت. صوّر أوراقك وحوّلها لملف نظيف، أو اقرا وعلّق ووقّع على ملفاتك، أو ادمجها وقسّمها واضغطها.

### المميزات

- ماسح بالكاميرا بكامل دقة الحساس، مع تعديل الزوايا الأربعة
- ماسح ذكي بيلقى حواف الورقة براهو ويشيل الظل
- أربعة فلاتر: أصلي، ألوان واضحة، أبيض وأسود حاد، رمادي
- قراءة سريعة مع وضع ليلي ذكي ووضع مريح للعين
- اضغط ضغطة طويلة على أي كلمة عشان تحدد النص وتنسخه، وكبّر بأصبعينك بسلاسة
- تعليقات: قلم، تظليل، أشكال، نصوص، ملاحظات، وتوقيع
- دمج وتقسيم وترتيب وتدوير الصفحات
- تحويل الصور لملف والعكس بدقة عالية
- ضغط الملفات، وقفلها بكلمة سر
- عربي وإنجليزي، فاتح وداكن

### الخصوصية

كل الملفات بتتعالج في جوالك، وما في أي حاجة بتترفع لأي مكان.

### التثبيت

نزّل ملف التثبيت وافتحو في جوالك. لو الجوال طلب السماح بالتثبيت من مصادر غير معروفة، وافق، ده طبيعي لأي تطبيق من خارج المتجر.

**يحتاج:** أندرويد ٨ أو أحدث

</div>

---

## About

A fast PDF reader and a full-quality camera scanner with seven PDF tools, all working on your phone with no internet. Scan paper into clean PDFs, read, annotate and sign your files, or merge, split and compress them.

### Features

- Full-sensor camera scanner with 4-corner perspective fix
- Smart auto-scanner that finds page edges and removes shadows
- Four filters: original, crisp color, sharp B&W, grayscale
- Fast reading with smart dark mode and eye-care sepia
- Long-press any word to select and copy text, with smooth pinch zoom
- Annotate: pen, highlighter, shapes, text, notes and signatures
- Merge, split, organize and rotate pages
- Images to PDF and PDF to high-res images
- Compress PDFs and protect them with a password
- Arabic and English, light and dark themes

### Privacy

Every file is processed on your phone; nothing is uploaded.

### Install

Download the APK and open it on your phone. If Android asks to allow installs from unknown sources, allow it; that is normal for apps outside the store.

**Requires:** Android 8 or newer

---

## For developers

Fast, lightweight, 100% offline Android PDF Reader, Annotator, Toolkit, and **Ultra-HD Lossless Camera Document Scanner** built with **Kotlin + Jetpack Compose**.

### Key Highlights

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

### Output APK
- Ready-to-install APK: `dist/OmerPDF-Android-v1.0.0.apk`

---

<div align="center">

Made by **Omer Osman** · [omer-osman.web.app](https://omer-osman.web.app) · MIT License

</div>
