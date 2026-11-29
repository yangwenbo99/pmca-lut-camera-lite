# A7 II real-photo trial — 2026-11-28

The [second trial and reassessment](CALIBRATION_TRIAL_V2.md) subsequently confirmed
improved repeatability and clear Creative Style control effects. All six frames
are accepted under the corrected near-endpoint policy; the exposure-bracket request
is withdrawn. The first-trial results below describe the earlier analyzer policy.

## Decision

**Registration works on this seven-frame trial. Defer the main capture:** all
seven frames fail the current colour-quality gates. No native response profile
was fitted or accepted. A short sRGB/Creative Style follow-up is needed first.

Inputs are the original 6000×4000 `_DSC8091.JPG` through `_DSC8097.JPG` in
`external/calibration-trial/`. ARW companions are present but were not measured.
Lens EXIF is absent and is not required.

## Attribution and software fixes

The owner's labels take precedence over ambiguous maker-note PictureProfile tags:

| Frames | Picture Profile | Adjustment |
| --- | --- | --- |
| 1–3, 7 | Off | Unchanged baselines |
| 4 | On | Colour phase +2; saturation 0 |
| 5 | On | Colour phase 0; saturation +2 |
| 6 | On | Both zero; comparison baseline for 4 and 5 |

Colour phase is not Creative Style contrast. EXIF reports ISO 400, 1/30 s,
Fluorescent WB, Standard Creative Style and Adobe RGB (InteropIndex R03) in all
seven. DRO is Auto in 1–3/7 and Off in 4–6. Thus a cross-group difference cannot
be attributed solely to Picture Profile. No manual-lens aperture value is inferred.

The first attempt found a genuine loader defect: Pillow identifies these Sony
JPEGs as MPO, containing a primary image and another image. The analyzer now
accepts JPEG/MPO and explicitly selects image zero. A regression includes a
differently sized/coloured secondary image and trailing padding.

The analyzer also now exports `source_spread` alongside working-sRGB spread.
Adobe RGB conversion near/outside the sRGB boundary amplifies small variations;
the rejection text now describes that possibility instead of implying bad lighting.
Quality thresholds and rejected-frame exclusion are unchanged. **13 host tests pass.**

## Geometry

One reference annotation was used; no per-frame manual overrides. Every overlay
was inspected: all 24 sampling polygons remain within their intended patches.

| Frame | Edge correlation | Maximum corner movement from frame 1, source pixels |
| --- | ---: | ---: |
| 1 | Reference | 0.0 |
| 2 | 0.99854 | 7.1 |
| 3 | 0.99763 | 3.7 |
| 4 | 0.99783 | 22.2 |
| 5 | 0.99793 | 26.7 |
| 6 | 0.99781 | 14.3 |
| 7 | 0.99772 | 16.4 |

The largest movement is about 0.45% of image width, well inside the small-motion
limit. Edge-concentration ratios are 0.93–0.96 relative to frame 1, above the 0.55
rejection threshold. This is evidence for this trial, not a guarantee for every lens
or larger movement. No further deliberate framing shift is needed in the follow-up.

## Photometry — diagnostic only, including rejected frames

The following differences use all 24 trimmed patch means × three channels, in
8-bit **source Adobe RGB** code units. They are not Delta E or accepted calibration
results. The separate JSON also retains unclipped working-sRGB comparisons.

| Comparison | Mean absolute difference | 95th-percentile difference |
| --- | ---: | ---: |
| Frame 1 versus 2 | 0.62 | 2.61 |
| Frame 1 versus 3 | 0.75 | 3.30 |
| Frame 1 versus 7 | 2.42 | 5.58 |
| Colour phase +2: frame 4 versus 6 | 1.74 | 5.00 |
| Saturation +2: frame 5 versus 6 | 1.35 | 4.67 |

Immediate repeats are close. The later baseline changed more, on the same scale
as the adjusted-setting differences. These frames alone cannot separate setting
effects from temporal drift, DRO behaviour or other capture variability.

Specific quality findings:

- Seven patches in frame 1 have over 1% of sampled pixels outside sRGB after
  conversion; several patches are almost entirely outside. Values were preserved,
  not clipped to make them fit the model.
- In the blue patch (13), 23–33% of baseline samples have source red at code 0/1;
  this is genuine JPEG channel clipping, separate from sRGB conversion. Profile-on
  frames also have clipping there (9–75%). This does not establish sensor clipping.
- Frame 1's white patch averages about (170, 169, 175) in source Adobe RGB;
  its black patch about (10, 9, 9). Exposure has limited dark-colour headroom.
  Increase exposure cautiously while checking the brightest coloured patches too.
- Maximum source-space 90th–10th percentile spread is only 9–10 codes in each
  frame. Larger working-sRGB spreads (up to about 30 codes) therefore do not by
  themselves prove glare or uneven illumination. Whole-chart lighting uniformity
  is not established by these local measurements.

## Follow-up: six native-camera JPEGs

Use steady diffuse lighting, fixed WB matched to that lighting, manual exposure,
fixed ISO/aperture/focus, **sRGB**, and **Picture Profile, Picture Effect, DRO and
HDR off**. Adjust exposure before the sequence to give dark patches more headroom
without clipping highlights; keep it fixed throughout. Retain the present framing.

1. Standard Creative Style, contrast 0 and saturation 0: three repeats.
2. Contrast +2, saturation 0: one frame.
3. Contrast 0, saturation +2: one frame.
4. Both zero again: one final baseline.

On the A7 II, use **MENU → Camera Settings → Creative Style**, select a Standard
style box, then left/right on the control wheel to select Contrast or Saturation
and up/down to adjust. These controls are separate from Picture Profile's colour
phase. See [Sony's A7 II Creative Style guide](https://helpguide.sony.net/ilc/1450/v1/en/contents/TP0000301878.html).

Use a new photo directory and identify the filenames. These six frames will check
whether the colour gates and stability improve; switching to sRGB alone does not
guarantee that channel clipping disappears. The main automated capture remains
pending that check and later verification of the app's own development path.

## Local artifacts and reproduction

- Annotation: `results/calibration-trial-annotation/chart.json` (reference hash included).
- Latest report: `results/calibration-trial-analysis-v2/report.html`.
- Measurements/CSV/overlays/profile: the same output directory.
- Additional explicitly rejected-data diagnostics and owner labels:
  `results/calibration-trial-analysis-v2/trial-diagnostics.json`.

```sh
python3 tools/calibrate.py analyze \
  --chart results/calibration-trial-annotation/chart.json \
  --photos external/calibration-trial --input-space adobe-rgb \
  --output results/calibration-trial-analysis-new
```

These local photo/result directories are git-ignored. Overlays are for verifying
geometry; the numeric colour-space-aware measurements determine photometric results.
