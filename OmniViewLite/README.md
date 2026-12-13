# OmniView Lite — 0.1 baseline (M0/M1)

A dependency-free native Java/Android prototype for the Android 11 / 3 GB RAM / 32 GB storage target. This is a real Android project, **not a web app**. It is the first experimental build, not the final universal viewer.

## Build the APK without Android Studio (GitHub Actions)

1. Extract this ZIP on your computer. Create an empty GitHub repository named `OmniViewLite` (private is fine).
2. Upload the **contents** of the `OmniViewLite` folder into the repository root, including the hidden `.github/workflows/build-apk.yml` file. The repository root must show `app`, `tests`, `build.gradle`, and `settings.gradle`. On Windows, show hidden items if necessary. If using the GitHub web uploader, verify that `.github/workflows/build-apk.yml` really appears; if not, use Add file > Create new file and paste the included workflow into that exact path.
3. Open the repository's Actions tab. Select **Build OmniView Lite APK**, click **Run workflow**, select the main branch, and confirm. A push to main/master also triggers a build.
4. Open the successful run and download the artifact **OmniView-Lite-APK**. Extract the artifact ZIP, then transfer `app-release.apk` to your Android phone. Allow installation from the app you use to open the APK if Android prompts. This is a debug-key-signed prototype release; do not use it for public distribution. CI runners may use different debug keys on different runs, so an update may require uninstalling the previous prototype (which deletes app history). Do not uninstall until you have copied any diagnostics you need.
5. If the workflow fails, open the failed step and copy the error log. Do not change dependencies randomly.

Optional local build: install JDK 17, Android SDK platform 35 and build-tools 35.0.0, and Gradle 8.9. Run `gradle :app:assembleRelease :app:lintRelease` from the project root. There is no Gradle wrapper JAR in this archive because the authoring environment cannot download it. The CI installs Gradle explicitly. Android Studio can import the root project with a local Gradle installation.

## What is implemented

- Native Views, no external runtime libraries, no INTERNET or storage-wide permission, no background service, no WebView instantiation.
- System file picker (SAF), small recent-file history with permission pruning, PDF page position restoration.
- File signature detection for several common types, honest unsupported-format errors.
- Platform `PdfRenderer` baseline: one page at a time, previous/next, jump to page, pinch and double-tap zoom, pan, bounded sharper render, light/dark/sepia display filters. Direct seekable descriptor, capped scratch copy for non-seekable providers.
- ImageDecoder static preview (JPEG/PNG/WebP/BMP/GIF and other device-supported formats); fit-to-screen sampling; gesture zoom. Animated files show a still frame; zoom does not yet decode new image regions. HEIC support depends on device. AVIF/SVG/TIFF/RAW not supported.
- Text and source files: UTF-8 and BOM-marked UTF-16, selectable 16,384 UTF-16 code-unit chunks, next/restart, themes. HTML/Markdown are displayed as source text, not rendered. CSV is text, not a spreadsheet yet.
- One serial worker for parsing/rendering, session generation checks, release when switching files, document-size-independent page bitmap limits, storage caps, device and memory diagnostics. Some provider/native calls cannot be interrupted until they return.
- Platform-independent unit tests and GitHub Actions APK build/lint workflow.

## First phone test

1. Launch, tap **Device diagnostics & test report**, then **Copy**. Send that report to the developer.
2. Open a normal local PDF (trusted only). Read several pages, use Go to, pinch/zoom and try Sharper. Tap **Info > Copy** after the operation finishes.
3. Repeat with a 500–1,000 page trusted PDF, a large scanned PDF, a Hindi/Urdu/English PDF, a large JPEG and a large TXT. For each, note if the phone hangs, heats, or stutters. Test opening/closing several documents and reopening from recents.
4. Send the reports and any observed failures. See `docs/BENCHMARK.md` for the controlled protocol.

## Important boundaries

- **Use trusted local files only.** The baseline uses the system PDF and image parsers inside the app process, not a restricted process sandbox. Do not open unknown or malicious files. No public file-open intent is registered. A public-release threat model and parser isolation still need to be implemented.
- No PDF selection/search/annotations/password support on API 30, continuous PDF scrolling, tiled high-resolution zoom, EPUB, Office, archive exploration, media, OCR, or system-wide file associations in this version. They are planned, not claimed as implemented.
- In-app timings measure operation initiation to a UI-ready callback, not time to actual frame presentation. PSS/native/Java memory are point samples, not peaks. This build has not been profiled on a physical device.
- Source-level and pure Java tests were executed in the authoring environment. The Android SDK/Gradle were unavailable there, and network downloads were blocked; the actual APK build and Android tests have not been run. CI compilation is the first integration gate.

## Build choices

JDK 17, Gradle 8.9, AGP 8.7.3, compileSdk 35, targetSdk 35 (sideload experiment, not a claim of current Play eligibility), minSdk 30. Java avoids additional runtime dependencies in the control prototype. Kotlin remains an option for later engines, but its adoption requires measurement rather than assumption. No `largeHeap` flag. R8 and resource shrinking are enabled in the prototype release build. The source currently has no bundled native libraries, so ABI splitting is unnecessary for this baseline.

References: [AGP 8.7 compatibility](https://developer.android.com/build/releases/agp-8-7-0-release-notes), [PdfRenderer](https://developer.android.com/reference/android/graphics/pdf/PdfRenderer), [SAF](https://developer.android.com/training/data-storage/shared/documents-files), [AndroidX PDF releases](https://developer.android.com/jetpack/androidx/releases/pdf).
