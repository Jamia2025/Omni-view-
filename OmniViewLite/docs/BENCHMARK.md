# Phase 0: benchmark protocol and engine selection

## Gate 0 — build and target-device facts

Build the release variant in CI, install on the Android 11 phone, record APK bytes and installed app size (Settings > Apps > OmniView Lite > Storage), copy in-app diagnostics. Record ABI, heap class, security patch, SDK extension, WebView version, display and available storage. Do not assume ARM64 userspace.

## Gate 1 — baseline functionality

Use local, trusted and preferably non-confidential files. Keep copies of exact files for all candidates. Recommended: short native-text PDF, 1000-page PDF, scanned 500-page PDF, Hindi/Urdu/English mixed-script PDF, landscape/rotated/cropped pages, encrypted PDF (expected unsupported in baseline), 12–48 MP JPEG, UTF-8/UTF-16 text and large log. Record size and hash. No need to create huge files if storage is constrained. Use the same brightness, display refresh rate, free storage and battery mode. Stop other foreground apps. Let device cool between trials.

- Run one warm-up, then at least 10 repetitions for preliminary comparison and 30 for final gate. Record all trials, not just fastest.
- Cold process launch: force stop app, launch with ADB if available. Note OS cache is not cleared by force stop. Record median/p95.
- Open local PDF: select same file each run; in-app UI-ready latency is a proxy; final benchmark should instrument actual first presented frame with Android tracing/frame timing.
- Navigate 10 pages, jump near end, render sharp, pinch/zoom/pan. Record observed stalls and point PSS. Repeat same page sequence for candidates.
- Sample PSS at regular intervals using ADB; measure peak observed, steady state, and after returning home. Include separate service/renderer processes for future candidates. Java heap alone is not total RAM.
- Scroll/jank gate applies when continuous scrolling/tiling exists; this prototype uses single-page navigation and must not be represented as a full continuous reader.
- Test 20 open/close cycles, background/foreground, rotation, revoked file access, low-memory behavior. Check scratch cleanup and recent list.
- Do not feed adversarial or corrupted PDFs to this unsandboxed prototype. Security tests require a controlled isolated test environment.

Example ADB commands (optional; phone USB debugging and Android platform-tools required):

```sh
adb shell getprop ro.product.cpu.abilist
adb shell am force-stop com.omniview.lite
adb shell am start -W -n com.omniview.lite/.MainActivity
adb shell dumpsys meminfo com.omniview.lite
adb shell dumpsys gfxinfo com.omniview.lite reset
# perform documented navigation sequence
adb shell dumpsys gfxinfo com.omniview.lite framestats
```

For a report without ADB, use Info > Copy in each viewer and paste with file type/size and your observations. Do not include sensitive file contents or filenames.

## Gate 2 — compare alternative PDF engines (not implemented yet)

Create separate minimal APKs or mutually exclusive build flavors to compare platform PdfRenderer, maintained PDFium wrapper, MuPDF (AGPL/commercial constraints), and AndroidX PDF (verify Android 11 backported API feature coverage). Do not bundle all four into the final app. Standardize viewer dimensions, file source, navigation scenario, and device. Measure signed release APK bytes, installed footprint, memory incl. child processes, latency, quality, cancellation, recovery, security patch path. Record correct text selection/reading order/coordinates on rotated/cropped multilingual PDFs and encrypted file support. Exclude engines with incompatible ABI/licence or failing essential functionality. A platform visual-only result is a control, not a full-feature equivalent.

Prefer the lightest engine that meets required features and security gates; treat a ~30% PSS difference as a discussion threshold, not an automatic rejection. For MuPDF, evaluate cross-format reflow and EPUB/FB2/CBZ compatibility without assuming Office support. For PDFium, verify wrapper maintenance, 32-bit/64-bit support, thread serialization, and bitmap temporary allocations. For AndroidX PDF, check actual supported features on this phone. Prototype isolation before opening untrusted files. Assess actual source and redistribution obligations before public release.

## Targets (unmeasured)

Platform baseline APK <= 5 MiB, idle PSS 30–50 MiB, ordinary PDF steady PSS preferably <=100 MiB, cold launch median <=1 s, local PDF UI-ready median <=1 s. Investigate active PSS >120–150 MiB. Target final reader jank <5% on scripted scroll test. These are provisional, not actual achievements.

## Milestones

M0: diagnostic baseline and engine experiments. M1: session/file shell. M2: production PDF, images, text with tiled/continuous navigation. M3: selection/search/annotations and reading tools. M4: EPUB/FB2/comics/ZIP. M5: streaming Office reading previews and sparse spreadsheet grid. M6: optional media/TTS. M7: isolation, parser security, fuzzing and memory profiling. M8: reproducible signed release. Security planning is required from M0, not only at M7.
