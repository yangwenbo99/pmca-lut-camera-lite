# pmca-lut-camera-lite

The goal is the original LUT Camera's functionality and settings, with a deliberately
plain, faster UI. The current implementation is a limited capture subset, not full
feature parity. Prioritize readable information, physical-key operation and responsiveness.

Download: [available in the Release page](https://github.com/yangwenbo99/pmca-lut-camera-lite/releases).  All releases are going to have "pre-release" status for a while.  

I think the user manual is rather informative.  Other PMCA apps can use this repo as a reference for implementing camera UI. 

**Latest owner result (0.1.11-review1):** no photo review on 5R; A7 II shows photo
review and takes only a few seconds to process a shot, including on this newest
tested version. The missing 5R review was unintended, but the owner accepts it as
a compromise. Performance investigation is deferred at the owner's request;
cache pressure remains a hypothesis, not an established cause of the speed gap.
Single-shot capture and correctly graded saved-image appearance have been reported
on both bodies. Complete lifecycle and matched timing acceptance remain open.

**Current release: 0.1.54-live7-embedded.** Hot-key preview-mode changes are now session-only; selecting a mode in Settings saves the startup preference. Missing-file capability discovery runs at startup, and mode cycling prepares only its destination without the extra post-fit 350 ms wait. [PC cache generation](docs/PC_CACHE.md) supports compiled CUB binaries and both preview methods. The [on-camera preview test build](docs/LIVE_PREVIEW_TEST.md) retains the fitted **13-style A7 II candidate**, including the estimated Neutral endpoint and documented validation limitations. Live-view hardware validation remains pending.

Technical derivation: [Creative Style approximation from checker photographs](docs/STYLE_PREVIEW_MODEL.md) (Typst/PDF).

The [embedded gallery](docs/GALLERY_TRIALS.md) remains primary: configurable **2×2–5×5 grids (default 4×4)**, EXIF-first thumbnails without numbering, a larger button-free photo area, top-line image information, a zoom-position overview and confirmed deletion. Settings → Display configures the grid and overview; gallery C1 toggles the overview. Deletion releases the camera first and removes associated RAW with the JPEG. Full-JPEG zoom reaches 32× fit. Also included: [button-padding fixes](docs/READABLE.md), [original-JPEG and RAW toggles](docs/OUTPUT_MODES.md) and [SD LUT selection](docs/LUT_LIBRARY.md), with **slay Neon** as the bundled default.
Includes [grids and AF markers with top-left 3:2 and centred 16:9 live view](docs/LIVEVIEW_BOUNDS.md),
following [focus-area alias selection and readback](docs/FOCUS2.md),
following [empty Fn layouts and six-slot presentation](docs/FN_FALLBACK.md),
following [quieter Wide AF and native-readback spot positioning](docs/FOCUS1.md)
after [native-configured Fn slots, flexible-spot position/size,
focus-hold feedback and the A7 II receipt correction](docs/FN_MENU.md), following [dial-target highlighting, effective Auto ISO
and the 5R M/ISO correction](docs/CONTROLS4.md), building on [direct rotary ISO, batched adjustments,
AF/native-grid overlays, mode rollback and resume fixes](docs/CONTROLS3.md) to
[native-bound shooting controls and repeat recovery](docs/SHOOTING_CONTROLS.md).
App preferences use `LUTLITE/CONFIG/APP.CFG`; native shooting settings come from the camera.
Includes documented wide-LCD model recognition,
icon aspect correction and a Display geometry entry in Settings. Uses a single transparent status line, transparent
exposure values with compact sizing, and an API/aspect-selected side icon rail.
Exit app is first in Settings. Includes repeat captures and read-only native
key/dial assignment inspection, native-assigned actions and setting editors.
Widgets remain the default; the Canvas
comparison is available. Fn opens the quick grid; MENU opens Settings, including Clear caches.
Current-build camera acceptance is pending.
The [offline calibration analyzer](docs/CALIBRATION_ANALYSIS.md) now supports a
Classic 24-patch trial: per-frame registration, patch statistics, quality reports
and held-out native-response validation. Validate a small real photo set before
running the main calibration capture.
See [app preferences, text size and SD config](docs/APP_CONFIG.md),
[screen profiles and icon correction](docs/SCREEN_GEOMETRY.md),
[capture layout and placement](docs/CAPTURE_LAYOUT.md),
[repeat capture and controls test](docs/CONTROL_READBACK.md),
[menu controls and comparison test](docs/MENU_PROTOTYPE.md),
[build and camera checks](docs/M1_BUILD.md),
[Review1 results](docs/SIMPLE_REVIEW.md) and the [milestones](docs/MILESTONES.md).
The working 0.1.9 baseline is `346fff1`; the clean 0.1.12 checkpoint is `d9dfa67`.

Copy `.CUB` files from the [optional slay and GTG collections](optional-luts/README.md)
or your own compatible 3D LUTs into **`LUTLITE/LUTS/`** on the SD card. Only slay Neon
is bundled. **Settings → LUT & output → LUT selection** scans the directory and
shows filenames, titles and comments. OK activates a look, reusing its valid binary
cache before generating. C1 generates without selecting; C2 previews the sample.
On 5R use **soft key B / playback** instead. **Cache all LUTs** prepares the collection.
**Clear all caches** removes derived SD/private caches while retaining the loaded
look, source LUTs, photographs, preferences and logs. See the [workflow](docs/LUT_LIBRARY.md).

```sh
python3 scripts/bootstrap_dependencies.py
bash build.sh --release
```

Output: `dist/PMCALutCameraLite-0.1.54-live7-embedded.apk` (run from the repository root).
Use `GALLERY_MODE=sony bash build.sh --release` for the separate Sony-API trial.
See [controls and comparison instructions](docs/GALLERY_TRIALS.md).

## Documentation

- [Illustrated user manual: shooting, screen indicators, controls, LUT import and PC caching](docs/USER_MANUAL.md)
  — [printable PDF (local build)](dist/PMCALutCameraLite-UserManual.pdf) · [Typst build instructions](docs/MANUAL_BUILD.md)
- [Standalone build setup](docs/BUILD.md)
- [Working 0.1.9 checkpoint](docs/CHECKPOINT.md)
- [M1 build, functionality and camera test](docs/M1_BUILD.md)
- [Source and asset provenance](docs/PROVENANCE.md)
- [Milestones and completion checklist](docs/MILESTONES.md)
- [Implementation plan and architecture](docs/PLAN.md)
- [Plain UI comparison and performance targets](docs/UI_COMPARISON.md)
- [Function/settings parity and code reuse](docs/FEATURES_AND_REUSE.md)

Start with NEX-5R and the working Capture Test 0.4 LUT path. Reuse GPL-compatible
code; do not copy code from Sony-developed applications.
