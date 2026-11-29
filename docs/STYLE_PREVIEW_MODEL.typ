#set document(
  title: "Creative Style live-view approximation: from checker photographs to camera controls",
  author: "PMCA LUT Camera Lite",
)
#set page(
  paper: "a4",
  margin: (x: 20mm, y: 19mm),
  header: align(right, text(size: 8pt, fill: rgb("526174"))[PMCA LUT Camera Lite · Technical reference]),
  footer: context align(center, text(size: 9pt)[#counter(page).display("1")]),
)
#set text(font: "Libertinus Serif", size: 10.5pt, lang: "en")
#set par(justify: true, leading: 0.58em)
#set heading(numbering: "1.1")
#set math.equation(numbering: "(1)")
#show heading.where(level: 1): set text(fill: rgb("183f62"))
#show raw: set text(font: "DejaVu Sans Mono", size: 8pt)
#set table(inset: 5pt, stroke: 0.4pt + rgb("c5ced8"))
#show table.cell: set par(justify: false)
#let note(body) = block(width: 100%, inset: 10pt, fill: rgb("edf3f8"), radius: 3pt, body)
#let codepath(path) = text(size: 8pt, raw(path))
#let profile = json("../config/A7II-FIT.json")

#align(center)[
  #v(15mm)
  #text(size: 25pt, weight: "bold", fill: rgb("183f62"))[
    Creative Style\
    live-view approximation
  ]
  #v(5mm)
  #text(size: 16pt)[From colour-checker photographs to camera controls]
  #v(7mm)
  *Implementation reference: 0.1.52-live5*\
  A7 II RUN0003 · 13-style camera-test candidate
]
#v(9mm)

This document describes the implemented computation, from full-resolution checker
JPEGs to the native Creative Style settings used for a LUT-like live view. It
separates the camera-response model learned offline from the per-LUT optimization
performed on the camera or a PC. Equations describe the algorithm; finite-precision
details and source locations identify where implementation behaviour matters.

#note[
  *Central idea.* For 24 measured colours, predict how each supported Creative
  Style and its controls render the chart. Apply the desired LUT to the model's
  Standard/zero-offset colours. Search for camera controls whose predicted chart
  colours are closest to that LUT-transformed target. Apply those controls to live
  view, and restore the user's settings before making the saved photograph.
]

The model is a measured response of *this checker under this capture setup*. It is
not a general RGB-to-RGB description of Sony's ISP. The bundled 13-style model is
explicitly a test candidate: one endpoint is estimated, four assessed combinations
fail cross-validation limits, and two combinations remain quality-rejected.

#v(4mm)
#outline(title: [Contents], depth: 1)

#pagebreak()
= Two computations, two different errors

There are two fitting problems with different inputs and objectives:

#table(
  columns: (1.05fr, 2fr, 2fr),
  table.header([*Stage*], [*Input → output*], [*What is optimized or checked*]),
  [Camera calibration],
  [Checker JPEGs and capture settings → per-style response tables and optional interaction coefficients.],
  [Measured-versus-predicted patch colours; model selection and grouped cross-validation.],
  [Per-LUT preview fit],
  [Calibration, selected LUT and camera capabilities → one best control combination per applicable style.],
  [Predicted camera colours versus LUT-transformed Standard/zero-offset colours.],
)

The chart photographs are taken with *no application LUT*. They characterize
camera rendering. The selected artistic LUT enters only in the second stage. A
new LUT does not require a new checker capture; a materially different camera
response may require a new calibration.

There is no frame-by-frame chart detection, scene histogram analysis or fitting
against current live-view pixels. The selected settings are a fixed approximation
which the camera's native image pipeline applies as the scene changes.

== Notation and units

#table(
  columns: (1fr, 4fr),
  table.header([*Symbol*], [*Meaning*]),
  [$j$], [Photograph or measured frame.],
  [$p in {1, dots, 24}$], [Checker patch, left-to-right and top-to-bottom on a 6 × 4 grid.],
  [$k in {1, 2, 3}$], [Encoded sRGB channel: red, green, blue.],
  [$t$], [Creative Style identifier, such as `standard`, `mono`, or `red-leaves`.],
  [$u = (c, s, a, g)$], [Integer contrast, saturation, WB A–B and WB G–M offsets. Positive G–M is magenta in the capture manifest.],
  [$Y_j in RR^(24 times 3)$], [Measured patch/channel array for frame $j$. Values normally lie in $[0,1]$.],
  [$B$, $Z_t$], [Standard reference array and style-$t$ zero-offset centre array.],
  [$P_t (u)$], [Model-predicted 24 × 3 response for style $t$ and controls $u$.],
  [$L_8$], [Production LUT evaluator, accepting and returning RGB8 values.],
)

All model arithmetic is in *encoded sRGB*, not scene-linear radiance, CIE XYZ or
CIELAB. Multiplying a normalized channel difference by 255 expresses it in RGB8
code units. Fractional code values are meaningful because patch statistics average
many pixels. “MAE 2” is not 2%, two stops, or a Delta E value.

For an array $X$, clipping below is componentwise:
$ cal(C)(X) = min(1, max(0, X)). $ <clip>

== What the checker does—and does not—provide

The software uses repeatable *measured* patch colours. It does not substitute a
manufacturer's nominal reflectances, Lab values or an ideal D65 checker reference.
It does not estimate an illuminant spectrum, camera spectral sensitivity, or an
ICC camera profile. Thus a chart patch identifies a sample, not a universal RGB
coordinate under arbitrary light.

#pagebreak()
= Capture design and traceability

`CalibrationPlan` changes one native control at a time for the axis tables and
captures additional combinations for model checking. The all-style A7 II design
contains 365 JPEGs:

#table(
  columns: (3fr, 1fr, 4fr),
  table.header([*Role*], [*Count*], [*Purpose*]),
  [Style centres], [13], [Each style at zero offsets.],
  [Contrast sweeps], [78], [Six nonzero levels for each of 13 styles.],
  [Saturation sweeps], [66], [Six nonzero levels for 11 colour styles.],
  [WB sweeps], [84], [A–B and G–M nonzero levels −7…+7 for Standard, Mono and Sepia.],
  [Combination measurements], [92], [Originally held out from axis-table construction.],
  [Standard reference frames], [32], [Repeatability and run bracketing.],
)

Zero is supplied by the relevant centre/reference. Colour styles have contrast
and saturation levels −3…+3. Monochrome and Sepia have no active saturation axis;
the capture, fitting and restoration code omit saturation writes for them.

The first six styles have four contrast/saturation checks at $(c,s)=(plus.minus 2,
plus.minus 2)$. Standard additionally has four WB-pair checks and eight mixed-axis
checks, giving 16 combinations. Each of the seven additional styles has eight
combinations. The exact mixed-axis signs are defined by `CalibrationPlan.create`
and `additional`; these are designed combinations, not a full Cartesian sweep.

Three Standard references begin the sequence, another follows every 12 planned
non-reference frames, and two finish it. The app requires manual exposure, fixed
ISO, fixed WB, manual focus and a shutter time no longer than one second. It
temporarily disables the supported DRO, picture-effect, HDR, flash and custom
RGB-matrix modes for the run. It verifies control readback and fixed settings,
and associates each saved JPEG with its exposure in `SHOTS.TSV`.

The calibration capture path produces an ungraded JPEG through the camera's
development path. Live-view equivalence is a later hardware question. A successful
parameter readback alone does not prove that a rendering stage honours a control.
Measured response above reference noise is checked separately.

== RUN0003 conditions

The recorded A7 II run completed 365 exposures in 3,889 seconds. The recorded
conditions included ISO 400, 1/30 s, warm-fluorescent/fixed WB, manual focus, sRGB,
6000 × 4000 and Extra Fine JPEG quality. The same chart, framing and illumination
were intended to remain fixed throughout. No lens EXIF is required: a manual lens
is compatible with this workflow. The manifest, photo hashes and available EXIF
provide complementary checks; none proves an unobserved lighting history.

== Immutable measurement and explicit review

The analyzer saves source hashes, measured colours, sample geometry, quality
diagnostics and acceptance flags in `measurements.json`. Later review is a
separate SHA-256-bound JSON recipe. It does not silently rewrite the original
measurements or lower the rejection thresholds. Every exclusion, baseline role
change and synthetic estimate needs an explicit reason.

*Source:* #codepath("CalibrationPlan.java; CalibrationRun.java; tools/calibrate.py: load_manifest, analyze")

#pagebreak()
= From a JPEG to 24 measured RGB triplets

== Decode and colour-space interpretation

The analyzer opens the primary full-resolution JPEG image, including when the
file is presented as MPO because of an embedded preview. It applies EXIF
orientation. It does not measure the small embedded preview or infer lens data.

An embedded ICC profile is converted to sRGB. Without one, an explicit input-space
argument takes precedence; otherwise the manifest's colour-space setting or
supported EXIF sRGB tag identifies the encoding. Unknown colour space requires an
explicit choice. Adobe RGB is not silently interpreted as sRGB.

For Adobe RGB (1998), the implemented conversion first normalizes source bytes to
$v in [0,1]^3$, then evaluates
$ ell = M v^(563/256), quad
  M = mat(1.39835574, -0.39835574, 0;
          0, 1, 0;
          0, -0.04292899, 1.04292899). $ <adobe>
The power is componentwise. Each resulting linear-sRGB channel is encoded as
$ f(ell) = cases(
  12.92 ell & "if " ell <= 0.0031308,
  1.055 max(ell,0)^(1/2.4) - 0.055 & "otherwise".
) $ <srgb>
Converted out-of-gamut values are retained for rejection diagnostics instead of
being silently clipped. RUN0003 was already sRGB.

== Locate the patches

The user marks the *centres of the four corner patches*, in top-left, top-right,
bottom-right, bottom-left order. They correspond to grid points $(0,0)$, $(5,0)$,
$(5,3)$ and $(0,3)$. A planar homography $H$ maps checker coordinates to the image:
$ lambda vec(x, y, 1) = H vec(q_x, q_y, 1). $ <homography>

For other frames, registration uses reduced images with maximum dimension 1200
pixels. Edge maps, phase-correlation translation and an ECC homography compensate
small tripod motion. The repeated patch grid can produce false one-cell matches,
so motion is constrained. Per-frame manual corners can replace automatic
registration; geometric and photometric quality checks still apply.

Each patch's sample polygon is obtained by projecting corners at offsets
$(plus.minus 0.18, plus.minus 0.18)$ around its grid centre. Its width is 36% of the
centre-to-centre patch spacing—not 36% of the physical patch area. The selected
polygons are then sampled in the original-resolution image. At least 100 source
pixels must fall within each polygon. Reference orientation and neutral-scale
checks verify that the bottom row runs from white to black.

== Robust channel means

For patch $p$, channel $k$, let the $N$ normalized samples sorted *within that
channel* be $x_((1)) <= dots <= x_((N))$. With
$ h = max(1, floor(N/10)), quad
  Y_(j,p,k) = 1/(N-2h) sum_(i=h+1)^(N-h) x_((i)), $ <trim>
the analyzer computes a two-sided, approximately 10%-trimmed mean. Sorting is
channelwise: it does not remove entire RGB pixels according to one luminance
ranking. Patch spread is $Q_(0.90)-Q_(0.10)$ for each channel, computed before
trimming. Near-endpoint and out-of-gamut fractions are also recorded.

#pagebreak()
= Quality gates, references and authorized estimation

== Measurement gates

#table(
  columns: (2.1fr, 1.1fr, 3.3fr),
  table.header([*Check*], [*Limit*], [*Interpretation*]),
  [Automatic translation response], [≥ 0.15], [Reject ambiguous initial phase-correlation alignment.],
  [Small-motion allowance], [≤ 0.35 cell], [Automatic translation/corner displacement must remain small.],
  [Registered edge correlation], [≥ 0.75], [Agreement after geometric alignment.],
  [Relative edge concentration], [≥ 0.55], [Reject excessively diffuse edges compared with the reference.],
  [Patch spread, every channel], [≤ 0.08], [Equivalent to 20.4 RGB8 codes; flag texture, glare, blur or conversion-amplified variation.],
  [Out-of-sRGB-gamut samples], [≤ 1% per patch], [Avoid fitting silently clipped colour-space conversions.],
  [Repeated-reference error], [MAE ≤ 3; p95 ≤ 6], [Run-level stability, measured against the median reference.],
)

The strict baseline orientation check uses the weighted encoded-channel sum
$0.2126 R + 0.7152 G + 0.0722 B$ on the six bottom-row patches. White must be at
least 0.5 and each successive step must decrease by more than 0.02. A relaxed
neutral-scale check is used on non-baseline frames. These are diagnostic code-space
checks, not a physical luminance measurement.

Decoded values ≤ 1 or ≥ 254 are near-endpoint observations. Channels with more
than 1% such samples are reported; they are *not* automatically discarded and
are not proof of sensor clipping. Hidden pre-clipping values cannot be recovered
from these JPEGs. All accepted patch means continue to participate in the model.

== Aggregate repeated settings

Accepted photographs sharing an identical style/control setting are grouped.
Non-combination training groups are aggregated componentwise by the median:
$ overline(Y)_(t,u,p,k) = op("median")_(j in cal(G)(t,u)) Y_(j,p,k). $ <group>

The Standard reference $B$ is the componentwise median of accepted frames marked
as Standard/zero-offset baselines. That median replaces the Standard centre in
the training table. Each baseline's error against $B$ measures repeatability.
The code does not exposure-normalize or time-interpolate away drift; stability
must be checked before relying on the model.

== RUN0003 review decisions

- Shots 1–3 have different brightness/colour despite identical readback. They are
  explicitly excluded; their cause is unknown.
- Shot 4, an accepted Standard/zero-offset centre, becomes the first baseline.
  Together with the later references, 30 retained baselines have worst MAE/p95
  2.00/4.62 RGB8, within the unchanged 3/6 limits.
- Shot 74, Neutral contrast −3 with other offsets zero, is obstructed. The
  authorized replacement is an estimate:
  $ overline(Y)_("neutral",(-3,0,0,0)) = cal(C)(2 Y_70 - Y_65). $ <estimate>
  Shot 70 measures contrast −2; shot 65 measures −1. The weights 2 and −1 are
  *extrapolation*, not interpolation. No validation image supplies an estimate.
- Shots 134 and 151, Landscape/Sunset at contrast +2 and saturation +2, remain
  rejected for blue-channel patch spreads of 22 and 21 RGB8 codes. They do not
  become fitting data or successful validation results.

The recipe records donors, weights, hashes and clipped-channel counts. Indirect
checks on other measured endpoints support an interim estimate but do not
verify Neutral's missing −3 endpoint.

#pagebreak()
= Construct the single-axis response model

Every table entry is a 24 × 3 array. Let $Z_t$ be the zero-offset response for
style $t$, with $Z_("standard")=B$. Define
$ C_t (c) = overline(Y)_(t,(c,0,0,0)), quad
  S_t (s) = overline(Y)_(t,(0,s,0,0)). $ <axis>

For the 11 colour styles, the WB contribution is transferred from Standard:
$ A_t (a) = overline(Y)_("standard",(0,0,a,0)), quad
  G_t (g) = overline(Y)_("standard",(0,0,0,g)), quad R_t = B. $ <colour-wb>

For Mono and Sepia, WB was measured independently in that style:
$ A_t (a) = overline(Y)_(t,(0,0,a,0)), quad
  G_t (g) = overline(Y)_(t,(0,0,0,g)), quad R_t = Z_t. $ <tonal-wb>
Their saturation is inactive: $s=0$ and $S_t (0)=Z_t$.

== Additive prediction

The unbounded additive sum and its clipped prediction are
$ U_t (u) = C_t (c) + S_t (s) - Z_t + A_t (a) + G_t (g) - 2 R_t, $ <unbounded>
$ P_t^0 (u) = cal(C)(U_t (u)). $ <additive>

This is equivalently a centre plus independent increments:
$ U_t (u) = Z_t + (C_t (c)-Z_t) + (S_t (s)-Z_t)
             + (A_t (a)-R_t) + (G_t (g)-R_t). $ <increments>

The subtractions prevent counting the centre repeatedly. At zero offsets the
prediction is $Z_t$. A measured contrast or saturation axis is recovered because
all other increments vanish. For a non-Standard colour style's WB-only setting,
the prediction is a *transferred Standard WB increment*, not an independently
measured WB response for that style. That is an approximation built into the
capture design. Mono/Sepia avoid that transfer by using their own WB tables.

== Interpolation and domain

The offline Python predictor linearly interpolates between table levels. For
$l <= v <= h$ and $l < h$,
$ T(v) = (1-alpha) T(l) + alpha T(h), quad alpha=(v-l)/(h-l). $ <interpolation>
It refuses extrapolation outside the table domain. The explicitly reviewed
Neutral estimate fills a missing table endpoint before prediction; it is not an
automatic extrapolation policy.

The app searches only integer controls. All required integer levels are exported,
so the Java evaluator directly indexes tables rather than interpolating between
them. The model's control domain is contrast/saturation −3…+3 and WB offsets
−7…+7, further constrained by the camera's actual capabilities.

== Why additivity is not enough

Native contrast, saturation and WB can interact. An additive sum of isolated
responses need not predict simultaneous adjustments. Clipping also introduces
nonlinearity. Combination photographs quantify these errors and provide the
residual data for the optional interaction model below.

*Source:* #codepath("tools/calibrate.py: make_profile, interpolate, predict; StylePreview.java: predict, value")

#pagebreak()
= Fit optional pairwise interactions

Each style chooses between the additive model and a six-feature correction. For
$u=(c,s,a,g)$, normalize the controls:
$ z = (c/3, s/3, a/7, g/7). $ <normalize>
The ordered row feature vector is
$ phi(u) = (z_1 z_2, z_1 z_3, z_1 z_4, z_2 z_3, z_2 z_4, z_3 z_4)
          = (frac(c s, 9), frac(c a, 21), frac(c g, 21), frac(s a, 21), frac(s g, 21), frac(a g, 49)). $ <features>

There is no intercept or standalone linear term in this correction. All features
vanish for a single-axis setting, preserving its additive prediction. When
saturation is inactive, all saturation-related features vanish as well.

== Regression problem

For one style, group accepted combination photographs by the complete setting,
and take a median patch array per group. With $n$ distinct groups, let

- $X in RR^(n times 6)$ have rows $phi(u_i)$;
- $O in RR^(n times 72)$ contain flattened observed group arrays;
- $F in RR^(n times 72)$ contain flattened *clipped additive* predictions;
- $E=O-F$ be the residual matrix.

One coefficient matrix $W_t in RR^(6 times 72)$ jointly represents six coefficients
for every patch/channel. The ridge solution is
$ W_t = arg min_W (norm(X W-E)_F^2 + lambda norm(W)_F^2), quad lambda=0.1, $ <ridge-objective>
$ (X^T X + lambda I_6) W_t = X^T E. $ <ridge-solve>

The implementation solves this linear system rather than explicitly forming a
matrix inverse. There is no division by $n$ in the objective above; changing that
convention without rescaling $lambda$ changes the fit. The default 0.1 is fixed,
not selected against the outer validation scores.

For an interaction style, the delivered predictor is
$ P_t (u) = cal(C)(P_t^0 (u) + op("reshape")_(24 times 3) (phi(u) W_t)). $ <corrected>
For an additive style, $P_t (u)=P_t^0 (u)$, equivalently $W_t=0$.

#note[
  *Clipping order is part of the model.* First clip the additive prediction,
  then add the signed interaction correction, then clip again. In general,
  $cal(C)(cal(C)(U)+D) != cal(C)(U+D)$. Training residuals are computed after
  the first clip. The exporter and Java evaluator preserve this order.
]

== Identifiability

Ridge makes the linear system solvable even if $X$ is rank-deficient; it does not
make missing experimental information appear. The Standard design has rank 6.
Most original non-Standard colour styles have rank 1 because their combinations
vary contrast and saturation only. The additional colour styles have rank 3
despite six candidate features. Mono/Sepia also have rank 3 with inactive
saturation. Coefficients outside the measured subspace are a regularized
minimum-norm continuation, not six independently identified physical effects.

*Source:* #codepath("tools/fit_calibration.py: features, coefficients, corrected, predict")

#pagebreak()
= Select and assess the model without reusing its test group

The combination frames were initially held out from *axis-table construction*.
Once they are used to learn interactions, they are no longer an independent test
set for the final delivered model. The fitter uses nested leave-one-*setting*-out
cross-validation instead.

== Inner selection

For the available combination groups of a style:

1. If fewer than three groups are available, choose the additive model.
2. Otherwise, leave each group out once, estimate ridge coefficients on the other
   groups, and predict the omitted group's colours using @corrected.
3. Average absolute errors over all groups, patches and channels.
4. Select interactions only when their inner-CV MAE is strictly smaller than the
   additive MAE. A tie selects additive.

The multiplier 255 would not change this selection. The additive axis tables
remain fixed; they were built from non-combination measurements only.

== Outer assessment

For every outer group $i$, remove that entire setting, including all repeated
photographs at that setting. Run the inner selection on the remaining groups,
fit the chosen method to those groups, and predict group $i$. In compact form,
$ m_(-i) = op("Select")(cal(D) without {i}), quad
  hat(Y)_i = op("FitPredict")(m_(-i), cal(D) without {i}, u_i). $ <outer>

The held-out group's observations influence neither the inner choice nor the
interaction coefficients for that fold. Different outer folds can choose
different methods. Finally, select again and fit on *all* accepted combination
groups to produce the bundled per-style model. Its training errors are reported
separately from the outer-fold errors.

This procedure evaluates interaction fitting and method selection *conditional
on the existing axis measurements and review decisions*. It does not resample
the full photo acquisition, estimate uncertainty in the axis tables, validate
the synthetic Neutral endpoint, or establish performance under new illumination.

== Error definitions

For a predicted/observed pair, form the 72 errors
$ e_(p,k) = 255 abs(hat(Y)_(p,k)-Y_(p,k)). $ <errors>
Then
$ "MAE" = 1/72 sum_(p=1)^24 sum_(k=1)^3 e_(p,k). $ <mae>

The Python 95th percentile uses linear interpolation between sorted errors. With
one-based sorted errors $e_((1)),dots,e_((72))$,
$ "p95" = 0.55 e_((68)) + 0.45 e_((69)), $ <p95>
because the zero-based percentile index is $0.95(72-1)=67.45$. The Java style-fit
readout uses the same interpolation. p95 is neither a maximum nor a confidence
interval. A combination passes calibration assessment only if
$ "MAE" <= 4 quad "and" quad "p95" <= 10. $ <pass>

Missing or quality-rejected combinations are listed as unassessed, not counted
as passes. Tuning the design, regularization or review rules repeatedly against
these same outer scores would require a fresh independent validation capture.

#pagebreak()
= The bundled RUN0003 candidate

The current JSON is `config/A7II-FIT.json`; the app binary is
`android-assets/A7II.CAL`. No tables from RUN0002 were borrowed. The selected
interaction styles are Standard, Mono, Sepia, Deep, Light and Night. The others
retain the additive predictor.

#text(size: 9pt)[
  #table(
    columns: (1.4fr, 1fr, 0.9fr, 0.55fr, 0.9fr, 0.9fr, 0.9fr),
    table.header([*Style*], [*Method*], [*Groups / planned*], [*Rank*], [*CV mean MAE*], [*CV max MAE*], [*CV max p95*]),
    ..profile.styles.pairs().map(pair => {
      let (name, model) = pair
      let score = model.scores.validation
      (
        text(name),
        [#if model.method == "pairwise_ridge" [Pairwise] else [Additive]],
        [#model.combination_count / #model.expected_combinations],
        [#model.design_rank],
        [#calc.round(score.mean_mae_rgb8, digits: 3)],
        [#calc.round(score.max_mae_rgb8, digits: 3)],
        [#calc.round(score.max_p95_rgb8, digits: 3)],
      )
    }).flatten(),
  )
]

The table is populated directly from the bundled JSON when this document is
built. Rank is the rank of the candidate interaction design, even when the final
selected method is additive. Max MAE and max p95 in a row need not come from the
same combination.

The nested assessment passes *86 of 90 assessed combinations*, compared with
79/90 for the additive-only prediction. Mean outer MAE is 1.8334 RGB8; worst MAE
is 4.2094 and worst p95 is 16.7014. The remaining failures are Vivid shots 97/99,
Clear 277 and Autumn Leaves (`red-leaves`) 363. Landscape and Sunset each have
one quality-rejected combination, making 92 planned combinations in total.

The final-model training mean MAE is 1.4951 RGB8. Its lower value is expected
because those combinations contributed to the fitted coefficients; it is not a
replacement for the nested assessment.

== Provenance anchors

Fitted JSON SHA-256:
#raw("9428093a0285a560c5a466cb150230a8be87d0a60196b621e6d40c45e7d6bed7", block: true)
Exported calibration binary SHA-256:
#raw("bd74a632ce423c0f0e9d598df9a1b38ed0d5d0fafcf4141b04041889cc92e6e1", block: true)

The review recipe is `config/A7II-RUN0003.review.json`. The source measurement
file, review, analyzer and fitter hashes are retained in the fitted JSON's
provenance. The model status remains `candidate`; exporting it does not promote
it to fully validated status.

#pagebreak()
= A numerical prediction example

Consider patch 1 (top-left) in the bundled Standard model at
$ u=(1,2,3,-3). $
The table below expresses normalized table entries multiplied by 255. Values are
rounded here for readability; computation uses the stored values.

#table(
  columns: (2fr, 1fr, 1fr, 1fr),
  table.header([*Term*], [*R*], [*G*], [*B*]),
  [$B = Z_("standard")$], [46.569245], [24.246150], [15.153660],
  [$C_("standard") (1)$], [38.489187], [18.077623], [9.119209],
  [$S_("standard") (2)$], [50.492671], [22.339735], [11.118914],
  [$A_("standard") (3)$], [52.545249], [24.348219], [11.960063],
  [$G_("standard") (-3)$], [40.872598], [24.651935], [12.133969],
)

For Standard, @unbounded reduces to the sum of four axis responses minus
$3B$. The first clipping gives
$ 255 (P_("standard")^0 (u))_(1,:) = (42.691971, 16.679062, 0). $
Before clipping, the blue component is about −1.128827 RGB8.

The feature vector is
$ phi(u) = (2/9, 1/7, -1/7, 2/7, -2/7, -9/49). $
Multiplying the bundled Standard coefficients by this vector gives the correction
for this patch:
$ 255 (op("reshape")_(24 times 3) (phi(u) W_("standard")))_(1,:)
  = (0.778429, 1.621091, 0.329876). $
After addition and the second clipping,
$ 255 (P_("standard") (u))_(1,:) = (43.470399, 18.300152, 0.329876). $

This illustrates why the first clip cannot be moved: applying one clip only after
adding the correction would leave the blue result at zero instead of 0.329876.
It is a worked evaluation of one patch using the *final fitted model*, not a
live-view pixel, an independent validation result, or the outcome of a LUT search.
All 24 patches and all three channels participate in the real search.

The values can be reproduced with:
```python
import json
from tools.fit_calibration import predict

with open("config/A7II-FIT.json") as f:
    model = json.load(f)
rgb8 = 255 * predict(model, "standard", 1, 2, 3, -3)
print(rgb8[0])
```

#pagebreak()
= Export and evaluate the same model on the camera

The exporter writes `LTCAL002`, a compact binary with:

- source JSON SHA-256, camera identity and candidate/review label;
- the Standard baseline array;
- each style's centre, contrast and saturation tables;
- an active-saturation flag;
- each style's WB reference and A–B/G–M tables;
- an interaction flag and, when enabled, six signed 24 × 3 coefficient arrays.

Metadata lengths and numeric fields use big-endian serialization. Response
values and coefficients are IEEE-754 binary32; candidate model calculations in
Python normally use binary64. Arrays are flattened patch-major, then RGB-channel
order. The A7 II bundle is 179,730 bytes. The older `LTCAL001` reader remains
available for legacy profiles with shared WB and no interaction coefficients.

For colour styles, the exporter copies the shared Standard WB tables into the
per-style binary records. Mono/Sepia receive their own WB tables and centre as
the WB reference. Thus the Java evaluator can use the same expression for every
style without guessing the WB source.

The Java implementation precomputes the contrast/saturation part, adds WB,
clips, adds optional interactions and clips again. It checks format, ranges,
flags and finite numbers. Python/Java parity fixtures cover more than 900
settings, including axis points, corners and deterministic mixed settings. They
compare within a small float tolerance; algebraic equivalence is not a promise
of bitwise equality between Python binary64 and Java binary32 evaluation.

== Calibration loading

At startup, SD `LUTLITE/CONFIG/CAMERA.CAL` overrides the bundled `A7II.CAL`.
Invalid custom calibration reports an error instead of silently substituting
the bundled profile. For fit-cache identity, the app hashes the actual calibration
binary, not merely the JSON hash stored in its header.

The export command is:
```sh
python3 tools/export_calibration.py config/A7II-FIT.json CAMERA.CAL
```
The destination must be a new file. Copy it to the SD override path and reopen
the app when intentionally testing that calibration. The binary is a forward
patch-response model; it does not contain a preselected recipe for every LUT.

*Source:* #codepath("tools/export_calibration.py; StylePreview.java; tests/preview_fixture.py; tests/StylePreviewTest.java")

#pagebreak()
= Convert an artistic LUT into camera settings

== Fixed target baseline

Since 0.1.51, Creative Style preview fitting uses the same expected baseline for
every LUT:
$ t_0="standard", quad u_0=(0,0,0,0), quad B_0=P_(t_0) (u_0). $ <fixed-baseline>

The app first rounds each component to RGB8:
$ Q_8 (x)=floor(255 x + 1/2). $ <quantize>
For each patch, it applies the selected production LUT and converts the result
back to normalized code values:
$ T_(p,:) = frac(L_8 (Q_8 (B_(0,p,:))), 255). $ <target>

This round-trip through RGB8 is intentional: `baselineColours` constructs packed
ARGB integers, and `LutNative.applyLutArgb` evaluates the same LUT engine used for
production image grading. The engine honours CUB domain limits, uses quantized
Q12 vertices, Q14 interpolation fractions, tetrahedral interpolation and output
clipping. The fitting target is not computed by a separate floating-point LUT
interpolator.

The candidate prediction remains normalized floating point. Thus even an identity
LUT can have a small nonzero score from baseline-to-RGB8 rounding. The score does
not measure sensor noise or current live-view error.

== Exhaustive constrained search

For style $t$, let $cal(U)_t$ be the Cartesian product of allowed integer controls.
For an active axis $i$ with model limit $d_i$ and current camera value $v_i$,
$ l_i = max(-d_i, b_i^"min"), quad h_i=min(d_i,b_i^"max"), $ <bounds>
where an absent minimum or maximum independently falls back to $v_i$. A missing
active control makes the style unavailable. Tonal saturation instead has the
fixed domain ${0}$ without requiring a camera saturation parameter.

The best recipe for each applicable style is
$ u_t^star = arg min_(u in cal(U)_t) J_t (u), quad
  J_t (u)=255/72 sum_(p=1)^24 sum_(k=1)^3 abs((P_t (u))_(p,k)-T_(p,k)). $ <search>

Every supported calibrated style is fitted independently; a recipe from one
style is never used as another style's prediction. The implementation loops in
ascending contrast, saturation, A–B and G–M order. When a partial sum already
reaches the current best, that candidate's remaining channel computations can
be skipped because absolute errors are nonnegative. This does not change the
minimum. Equal scores retain the first encountered setting.

With full ranges there are $7 times 7 times 15 times 15=11025$ candidates per
colour style and $7 times 1 times 15 times 15=1575$ per tonal style: 124,425
settings across 11 colour and two tonal styles. A full, unpruned pass involves
8,958,600 patch/channel error terms. This work is done when a fit is needed, not
once per frame or once per photograph.

The app stores one winner per style, computes its MAE/p95, and sorts winners by
MAE. p95 is reported but is not a second optimization objective or tie-breaker.
There is no extra penalty for large offsets, no preference for a neutral-looking
style, and no weighting by the current scene's colour distribution.

#pagebreak()
= Apply the winner and interpret the warning

The camera worker tries the ranked candidates. It selects the candidate's style,
then writes its contrast, active saturation and WB offsets, checking readback.
If a candidate is refused and restoration succeeds, another candidate may be
tried. Selection from the model does not bypass native API checks.

The app remembers both the original baseline and the original settings of every
style it modifies. Preview-only settings are restored before autofocus/capture,
for relevant control editing and menus, and on exit. After a coloured preview,
capture waits for an original-colour preview-start notification before proceeding.
A failed restoration blocks exposure instead of knowingly double-applying the
preview treatment and LUT.

Saved photographs are graded using the *full LUT*, not the approximating Creative
Style recipe. The actual saved-image baseline remains the user's capture settings.
The app does not normalize those settings to Standard/zero automatically.

== Baseline mismatch warning

If the user's starting style is not Standard, or contrast, saturation or either
WB offset is nonzero/unreadable, Creative Style preview shows a warning icon.
The LUT settings menu displays the current and expected values. The cached fit
still targets @fixed-baseline, while the saved photograph starts from the user's
different baseline; the preview can therefore differ from the saved result.

The comparison is made before applying preview controls. The fitted preview's
own nonzero offsets do not themselves trigger the warning.

== Auto exposure and auto WB

Auto exposure and AWB may continue operating during normal preview. The fitter
does not take shutter speed, aperture, ISO, scene pixels, instantaneous AWB gains,
or the current illuminant as inputs. The native camera updates its image while
the fixed fitted recipe stays applied. The fitted A–B/G–M values are offsets
on the camera's selected WB, including AWB when enabled.

This does not establish lighting invariance: the calibration was measured at a
fixed exposure/WB/illuminant. Different scene colours, clipping, noise, WB gains
or live-view processing can change actual approximation quality. Re-running the
same fixed model for each AE/AWB update would not supply those missing measurements.

== Keep the error meanings separate

#table(
  columns: (1.4fr, 3.7fr),
  table.header([*Reported error*], [*Comparison*]),
  [Reference stability], [A repeated Standard reference against the run's median Standard reference.],
  [Calibration nested CV], [An omitted measured combination against a prediction selected/fitted without that combination.],
  [Style preview MAE/p95], [The winning model prediction against LUT-transformed Standard chart colours.],
  [Actual live-view mismatch], [Real camera preview versus the intended saved result; not measured by the fitting code.],
)

The displayed style error is a *conditional approximation score*. It does not
include an uncertainty term for model error, the synthetic endpoint, lighting
transfer, baseline mismatch or ISP preview/capture differences. Those errors
cannot generally be combined by simply adding the reported MAEs or p95s.

#pagebreak()
= Capability discovery, caching and PC offload

== Why the camera used to cycle through styles

Supported slider ranges can be style-specific. Initially, the app visits each
calibrated advertised style to read its controls and bounds, then restores the
original settings. This is capability discovery, not fitting against new pictures.
No new checker photographs are taken.

The current app saves a capability snapshot in `LUTLITE/CONFIG/CAMERA.INF` after
the first required scan. Compatible snapshots are reused across sessions, avoiding
the native style sweep. Camera identity, calibration and relevant processing-mode
context must match. Records without explicit bounds for active controls are
re-probed because the fallback fixed values may have changed. *Export camera info*
forces a fresh scan and also exports the exact calibration for PC generation.

The capability-record compatibility context and the numerical fit-cache key are
different. Changing a WB preset or shooting mode may require a capability refresh;
if it yields the same effective ranges, the existing numerical fit can still be
reused. Fluctuating AE readings and AWB colour-temperature readings are not reasons
to refit the fixed chart model.

== What is saved

The style cache stores each winning style identifier, its four integer values,
saturation-active flag, MAE and p95. Its full key includes:

- the selected CUB file's content SHA-256;
- the actual calibration binary's SHA-256;
- supported styles and relevant control availability/effective bounds;
- the fixed-baseline style-fitter version identifier.

Files are under `LUTLITE/CACHE/STYLES`, with DOS 8.3 names. The full identity and
payload checksum are checked inside the file. A filename-prefix match alone is
insufficient. Corrupt, missing or incompatible data causes a fit/rebuild. An
in-memory active fit additionally avoids repeat file reads.

The desktop builder uses the same Java `StylePreview` and cache classes, and the
same native LUT evaluator. Thus exporting `CAMERA.INF` and computing on a PC
changes where the work is done, not the mathematical objective. Compiled CUB
`.BIN` files cache the LUT's parsed numeric representation; they are separate
from style recipes and from the calibration model itself.

== Contrast with matrix/gamma preview

The other preview method fits a 3 × 3 matrix and shared monotone tone curve
directly to the LUT using synthetic RGB samples. It does not use checker photos
or the Creative Style response model. Its training set has 2,048 RGB samples plus
385 gray/near-gray samples, and its error is assessed on 4,096 separate RGB
samples after hardware-parameter quantization. Its cache is keyed by LUT and
fitter version. Its error scope is therefore not directly comparable with the
24-patch style score. Selecting matrix mode skips the style search.

*Source:* #codepath("PreviewCache.java; CameraCacheInfo.java; CameraSession.java; tools/CacheBuilder.java; native/preview_fit.cpp")

#pagebreak()
= Reproduction and implementation map

== From the recorded photographs

The existing RUN0003 annotation can be used to measure a new output directory:
```sh
python3 tools/calibrate.py analyze \
  --chart results/a7ii-run0003-annotation/chart.json \
  --photos external/a7ii/DCIM003 \
  --manifest external/a7ii/CALIB/RUN0003/SHOTS.TSV \
  --output results/a7ii-run0003-analysis-new
```
The existing review recipe is bound to the original measurement file's hash. Do
not blindly apply it to newly serialized measurements; verify/reissue the review
binding if the measurement artifact changes. To reproduce the reviewed model from
the original retained measurements:
```sh
python3 tools/fit_calibration.py \
  results/a7ii-run0003-analysis/measurements.json \
  --review config/A7II-RUN0003.review.json \
  --output results/a7ii-run0003-fit-new
```

For a different camera/run, capture and annotate its own checker sequence and
write its own review decisions. The generic fitter contains no A7 II shot-number
special cases. Calibration fitting requires the Python packages listed in
`tools/calibration-requirements.txt`. Preview-cache generation does not require
the original JPEGs, NumPy or SciPy; its requirements and commands are in
`docs/PC_CACHE.md`.

== Source map

#text(size: 9pt)[
  #table(
    columns: (2fr, 3fr),
    table.header([*File / entry points*], [*Responsibility*]),
    [#codepath("CalibrationPlan.java; CalibrationRun.java")], [Capture design, state readback, manifest and restoration.],
    [#codepath("tools/calibrate.py")], [`read_photo`, `register`, `measure`, `make_profile`, `predict`, `errors`.],
    [#codepath("tools/fit_calibration.py")], [`review_frames`, `features`, `coefficients`, `choose_model`, `fit`, `predict`.],
    [#codepath("tools/export_calibration.py")], [Validated table/interaction serialization to `LTCAL001/002`.],
    [#codepath("StylePreview.java")], [Binary reading, patch prediction, baseline RGB8 conversion and exhaustive search.],
    [#codepath("LutCapture.java; PreviewCache.java")], [Fixed-baseline target generation, per-style ranking and persistent fit reuse.],
    [#codepath("CameraSession.java; PreviewOwner.java")], [Capability discovery/reuse, native application and capture restoration barrier.],
    [#codepath("native/core.cpp; native/lut_cache.cpp")], [Production CUB parsing, quantized tetrahedral evaluation and compiled binaries.],
    [#codepath("tools/CacheBuilder.java; tools/cache_native.cpp")], [Desktop adapters around the same fitting/evaluation/serialization code.],
  )
]
Java files above live under `src/org/paulyang/pmcalutlite/`. Supporting tests include
`tests/StylePreviewTest.java`, `tests/PreviewOwnerTest.java`, the Python calibration
tests, `tests/preview_fixture.py`, session tests and `tests/offload_cache.py`.

== Remaining empirical questions

The main outstanding questions concern transfer from chart to real scenes and
from the JPEG development path to actual live view. A wider set of illuminants,
exposures and colours, independent combination captures, and direct on-camera
preview-versus-saved comparisons would test those assumptions. Such work should
be reported separately from the current chart fit and its cache-hit performance.

This document describes the implemented approximation and its evidence, not a
claim that every selected LUT can be faithfully represented by native Creative
Style controls.
