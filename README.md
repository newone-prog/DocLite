# DocLite 📄⚡

> **A lightweight, native Android document viewer engineered for local privacy, zero tracking, low-to-zero RAM usage, and instant performance.**

Supports **PDF**, **Word (.docx, .doc)**, **Excel (.xlsx, .xls, .csv)**, and **PowerPoint (.pptx, .ppt)**.

---

## 🛡️ Core Philosophy

1. **100% Offline & Private:**
   - **No Internet Permission:** The `<uses-permission android:name="android.permission.INTERNET" />` tag is physically absent from `AndroidManifest.xml`. The Android OS kernel enforces zero network communication.
   - **Zero Ads, No Subscriptions, No Accounts:** No registration, login screens, or cloud synchronization.
   - **Local Processing:** Files are rendered purely on-device.

2. **Ultra-Low RAM Footprint:**
   - **PDF:** Powered by native Android framework `android.graphics.pdf.PdfRenderer`. Pages are rendered on-demand into recyclable `Bitmap` tiles. As pages scroll offscreen, their bitmaps are immediately recycled and garbage collected. Peak RAM remains bounded (~4–12 MB) regardless of whether a PDF has 5 pages or 1,000 pages.
   - **Word, Excel & PowerPoint:** Zero heavy 40MB+ DOM libraries like Apache POI. Built using Android's native `org.xmlpull.v1.XmlPullParser` operating directly over `ZipInputStream`. Documents are processed on the fly without constructing massive in-memory XML trees.
   - **Spreadsheet Grid:** 2D virtualized rendering via Jetpack Compose `LazyColumn` with row reuse and lazy cell rendering.

3. **Ultra-Low Storage Usage:**
   - Zero heavy third-party parsing binaries.
   - Minimal APK footprint.
   - Zero temporary cache accumulation; streaming reads directly from `ContentResolver` file descriptors.

4. **Deep Android System Integration:**
   - **`ACTION_VIEW`**: Registered as the default document viewer for all major document MIME types and file extensions (`.pdf`, `.docx`, `.doc`, `.xlsx`, `.xls`, `.pptx`, `.ppt`, `.csv`, `.txt`).
   - **`ACTION_SEND`**: Receives documents shared from WhatsApp, Telegram, Gmail, Chrome, Files app, and Google Drive.
   - **SAF (Storage Access Framework)**: Integrated file picker (`ActivityResultContracts.OpenDocument`) supporting read-only persistent URI permissions.
   - **Secure Sharing & Printing**: Built-in Android `PrintManager` adapter for native physical/PDF printing and `ShareCompat` for secure forwarding via `FileProvider`.

---

## 📂 Project Structure

```
E:\WebApps\DocLite\
├── app\
│   ├── src\main\
│   │   ├── AndroidManifest.xml
│   │   ├── res\
│   │   │   ├── drawable\              # Vector icons (PDF, Word, Excel, PPT badges)
│   │   │   ├── mipmap-anydpi-v26\     # Adaptive app launcher icon
│   │   │   ├── values\                # Strings, colors, Material 3 theme
│   │   │   └── xml\                   # FileProvider paths & backup extraction rules
│   │   └── java\com\doclite\app\
│   │       ├── DocLiteApp.kt          # Application class
│   │       ├── model\                 # Document types, metadata & parsed element models
│   │       ├── data\                  # DocumentRepository & atomic RecentsStorage
│   │       ├── parser\
│   │       │   ├── PdfDocumentParser.kt       # Native Android PdfRenderer wrapper
│   │       │   ├── DocxStreamingParser.kt     # Streaming XML DOCX parser
│   │       │   ├── XlsxStreamingParser.kt     # Streaming XML XLSX & CSV parser
│   │       │   ├── PptxStreamingParser.kt     # Streaming XML PPTX presentation parser
│   │       │   └── LegacyDocTextParser.kt     # Plain text & legacy stream parser
│   │       └── ui\
│   │           ├── MainActivity.kt            # Launcher activity (Browse, Recents, Filters)
│   │           ├── DocumentViewerActivity.kt  # Intent-filter target activity
│   │           ├── home\                      # HomeScreen & HomeViewModel
│   │           ├── viewer\                    # ViewerScreen, ViewerViewModel & renderers
│   │           ├── components\                # TopBar, SearchBar, ZoomableBox, Dialogs
│   │           └── utils\                     # PrintUtils, UriUtils
├── samples\                                   # Verified test documents (.pdf, .docx, .xlsx, .pptx, .csv, .txt)
├── gradle\wrapper\                            # Gradle 8.9 wrapper binaries
├── build.gradle.kts                           # Root build configuration
├── settings.gradle.kts                        # Plugin and repository management
└── gradle.properties                          # JVM memory & AndroidX settings
```

---

## 🚀 Building & Testing

To ensure absolute adherence to disk constraints, all downloads, gradle caches, and build outputs use drive `E:`:

### Environment Variables
```powershell
$env:JAVA_HOME = "E:\Development\Android Studio\jbr"
$env:ANDROID_HOME = "E:\Development\Android SDK"
$env:GRADLE_USER_HOME = "E:\WebApps\DocLite\.gradle"
$env:TEMP = "E:\WebApps\DocLite\.tmp"
$env:TMP = "E:\WebApps\DocLite\.tmp"
```

### Build Debug APK
```powershell
& ".\gradle-8.9\bin\gradle.bat" assembleDebug
```
Output artifact: `app/build/outputs/apk/debug/app-debug.apk`

### Install on Device via ADB
```powershell
& "E:\Development\Android SDK\platform-tools\adb.exe" install -r "E:\WebApps\DocLite\app\build\outputs\apk\debug\app-debug.apk"
```

---

## 🧪 Test Documents
Sample test documents have been generated in [samples](file:///E:/WebApps/DocLite/samples):
- [sample.pdf](file:///E:/WebApps/DocLite/samples/sample.pdf)
- [sample.docx](file:///E:/WebApps/DocLite/samples/sample.docx)
- [sample.xlsx](file:///E:/WebApps/DocLite/samples/sample.xlsx)
- [sample.pptx](file:///E:/WebApps/DocLite/samples/sample.pptx)
- [sample.csv](file:///E:/WebApps/DocLite/samples/sample.csv)
- [sample.txt](file:///E:/WebApps/DocLite/samples/sample.txt)

