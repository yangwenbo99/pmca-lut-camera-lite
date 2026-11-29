# Creative Style approximation: mathematical reference

- [Read the PDF](../dist/StylePreviewModel.pdf)
- [Typst source](STYLE_PREVIEW_MODEL.typ)

The reference follows the implemented pipeline from checker JPEGs through patch
measurement, review, single-axis response tables, ridge interactions and nested
cross-validation to per-LUT control search and native preview application. It
includes a numerical example from the bundled model, error definitions, limits,
capability/cache reuse and a source-code map.

Implementation snapshot: **0.1.52-live5**, with the RUN0003 13-style candidate.
The per-style results table is read directly from `config/A7II-FIT.json` during
compilation. The document distinguishes calibration error, LUT approximation
error and unmeasured live-view error.

## Build

From the repository root, with Typst installed:

```sh
mkdir -p dist
typst compile --root . docs/STYLE_PREVIEW_MODEL.typ dist/StylePreviewModel.pdf
```

Verified with Typst 0.15.1. No external Typst packages or network access are used.
Generated PDFs live in the ignored `dist/` directory; the Typst source is the
maintained document. For operation rather than derivation, see
[calibration fitting](CALIBRATION_FITTING.md), [live preview](LIVE_PREVIEW.md) and
[PC cache generation](PC_CACHE.md).
