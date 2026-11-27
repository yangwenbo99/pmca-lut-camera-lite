# pmca-lut-camera-lite

The goal is the original LUT Camera's functionality and settings, with a deliberately
plain, faster UI. The current M1 implementation is a single-shot subset, not full
feature parity. Prioritize readable information, physical-key operation and responsiveness.

**Latest owner result (0.1.11-review1):** no photo review on 5R; A7 II shows photo
review and takes only a few seconds to process a shot, including on this newest
tested version. The missing 5R review was unintended, but the owner accepts it as
a compromise. Performance investigation is deferred at the owner's request;
cache pressure remains a hypothesis, not an established cause of the speed gap.
Single-shot capture and correctly graded saved-image appearance have been reported
on both bodies. Complete lifecycle and matched timing acceptance remain open.

**Current build: 0.1.12-m1.** Retains Java-created ARGB thumbnails and fitted Canvas
drawing, removes the colour bars and review-only diagnostic probes, and restores
the full review area between the header and buttons. Camera acceptance of this
cleanup build is pending. See [build and camera checks](docs/M1_BUILD.md),
[Review1 results](docs/SIMPLE_REVIEW.md) and the [milestones](docs/MILESTONES.md).
The working 0.1.9 baseline is committed as `346fff1`.

Binary LUTs are cached on SD at `LUTLITE/CACHE/ILDEL400.BIN` and reused when valid.
**Clear caches** erases Lite's SD and private caches on a background thread.
The loaded LUT remains usable; caches rebuild on the next launch. Photos, imported
LUT sources, settings and diagnostic logs are outside the cache directories.

```sh
python3 scripts/bootstrap_dependencies.py
bash build.sh --release
```

Output: `dist/PMCALutCameraLite-0.1.12-m1.apk` (run from the repository root).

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
