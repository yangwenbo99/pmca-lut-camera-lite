# pmca-lut-camera-lite

The goal is the original LUT Camera's functionality and settings, with a deliberately
plain, faster UI. The current M1 implementation is a single-shot subset, not full
feature parity. Prioritize readable information, physical-key operation and responsiveness.

**Status:** After 0.1.9 delivery, the owner reports that the 5R shutter now fires
and the saved image looks correctly graded, but the on-screen review is shades
of red instead of grey. A7 II is reported to work correctly. This is owner-observed
device evidence; current logs/pixel samples are not yet available locally.
0.1.9 removes Lite's Sony display-manager/framebuffer overrides from API 0/1,
following Capture Test's plain Android display approach. Modern display handling
remains in use on A7 II. The 5R review-colour issue and full lifecycle acceptance
remain open; the two removed graphics mechanisms have not been isolated as causes.
The supplied 0.1.6 logs show working AF but a pending exposure on 5R, and two
successful A7 II shutter/RAW/LUT/store-return sequences. The modern startup path
retains that version's order and options. Both cameras demonstrate SD binary-cache
hits. The owner resolved the peaking report through the native MF menu setting;
temporary AF/MF-button changes do not persist into the app. Full M1 acceptance and
earlier black-screen/crash reports remain open. UI and messages are English.
See [device evidence and test procedure](docs/M1_BUILD.md).

Binary LUTs are cached on SD at `LUTLITE/CACHE/ILDEL400.BIN` and reused when valid.
**Clear caches** erases Lite's SD and private caches on a background thread.
The loaded LUT remains usable; caches rebuild on the next launch. Photos, imported
LUT sources, settings and diagnostic logs are outside the cache directories.

```sh
python3 scripts/bootstrap_dependencies.py
bash build.sh --release
```

Output: `dist/PMCALutCameraLite-0.1.9-m1.apk` (run from the repository root).

## Documentation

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
