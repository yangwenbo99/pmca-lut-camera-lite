# PMCA LUT Camera Lite — User Manual

**Applies to 0.1.54-live7-embedded.** Menu names below match this version.
The embedded-gallery build is the normal release; the separate Sony-gallery build
is an experimental alternative.

## Contents

1. [Quick start and suggested settings](#1-quick-start-and-suggested-settings)
2. [How the image pipeline works](#2-how-the-image-pipeline-works)
3. [Taking photos and expected camera behaviour](#3-taking-photos-and-expected-camera-behaviour)
4. [Understanding the capture screen](#4-understanding-the-capture-screen)
5. [Camera settings and compatibility](#5-camera-settings-and-compatibility)
6. [Controls and complete Settings reference](#6-controls-and-complete-settings-reference)
7. [Selecting and comparing LUTs](#7-selecting-and-comparing-luts)
8. [Review and gallery](#8-review-and-gallery)
9. [Importing data from a PC](#9-importing-data-from-a-pc)
10. [Precomputing caches on a PC](#10-precomputing-caches-on-a-pc)
11. [Calibration tools](#11-calibration-tools)
12. [Messages, troubleshooting and diagnostics](#12-messages-troubleshooting-and-diagnostics)

## 1. Quick start and suggested settings

The app takes a still photograph, applies a selected **3D LUT** to the
camera-developed image, and saves a graded JPEG to the camera's normal DCIM area.
A LUT is a table that transforms input RGB colours into output RGB colours.

The built-in look is **slay Neon**. You can shoot with it immediately; importing
additional LUTs is optional. The app remembers its selected LUT and app preferences
on the SD card.

### First photograph

1. In the native camera, choose a supported **P, A, S or M** shooting mode and your
   preferred exposure, focus mode, image size and JPEG quality.
2. For an initial colour comparison, use **sRGB**, Picture Profile off and Picture
   Effect off. If testing Creative Style preview, set **Standard**, contrast **0**,
   saturation **0**, WB A–B **0** and WB G–M **0** in the native camera first.
3. Launch the app and wait for it to become ready. Use **MENU → LUT & output →
   LUT selection** if you want to choose another LUT.
4. Start with **Live view mode → Off** for a reference capture. Off means the
   live view is not LUT-approximated; **the saved JPEG still receives the LUT**.
5. Return to capture. Half-press the shutter to focus as appropriate for the
   camera's focus mode; fully press to take one photograph.
6. Wait for processing/saving and readiness for the next shot. Half-press to
   dismiss the retained review image and return to live view.
7. Check the saved image in playback or the app's gallery. Then try a live-view
   approximation and compare its appearance with the saved photograph.

### Suggested everyday configuration

| Item | Suggested setting and reason |
| --- | --- |
| Shooting mode | Use P/A/S/M. A is convenient for general shooting; M with fixed settings is useful for controlled comparisons. |
| Image size / JPEG quality | Choose them in the native camera. Fine or Extra Fine is a useful starting point; the app inherits these rather than automatically maximizing them. |
| White balance | AWB is allowed. Fixed WB is useful when comparing shots or wanting consistent colour across a series. |
| Capture baseline for Creative Style preview | Standard, contrast/saturation/WB offsets all zero. The app warns about a mismatch; it does not normalize your capture settings. |
| Live view mode | On a calibrated A7 II, try Creative Style after a reference capture. Try matrix/gamma when supported, especially to avoid the style-baseline requirement. Keep whichever gives a useful visual guide for that LUT; neither guarantees an exact match. |
| Caching | Precompute on a PC before a session, or run Cache all preview fits on the camera. Keep the resulting caches for normal shooting. |
| Live view toggle key | None initially. Later choose a spare key if convenient; it takes precedence over that key's native assignment on the capture screen. |
| Save original JPEG / Save RAW | Both Off for a simple, one-JPEG workflow. Enable one extra output only when you want it. |
| Capture/menu/icon sizes | Start at 100%; adjust each independently for readability. |
| Gallery | Start with the default 4×4 grid and position overview On. |
| UI renderer | Widgets, the default. Canvas is a menu-performance comparison option. |

The bundled Creative Style calibration is a **13-style A7 II test candidate**.
It includes an estimated Neutral contrast −3 endpoint and remaining validation
limitations. Matrix/gamma camera processing order and live-view equivalence still
need hardware validation. See [the preview test guide](LIVE_PREVIEW_TEST.md).

## 2. How the image pipeline works

### Saved photograph

```text
Your normal camera exposure / focus / development settings
    ↓ restore any temporary live-preview adjustments
One exposure → RAW data → camera-native full-size development
    ├─ optional original JPEG, before the app's LUT
    ↓ full selected 3D LUT, using the complete LUT grid
Graded image → camera-native JPEG save → normal DCIM file/catalogue
    └─ optional RAW companion, instead of the original-JPEG extra
```

The main output is always the LUT-graded JPEG. Development includes the camera's
native rendering settings: “original JPEG” means **before this app's LUT**, not
an untouched sensor image. The RAW companion does not receive the app's pixel LUT.

The app uses the full LUT for saved photographs, with tetrahedral interpolation
between table entries. It does not substitute the preview approximation for final
grading. Image processing and cache preparation run on a processing worker; camera
commands and settings transactions run on a camera worker.

### Live view

The app does not run the full 3D LUT over every live-view frame. It offers:

| Mode | What is shown | What the fitting uses |
| --- | --- | --- |
| **Off** | Normal camera live view without an app LUT approximation. | No preview fit. |
| **Creative Style** | A temporary native Creative Style plus contrast/saturation/WB adjustments that approximate the LUT. | The selected LUT, measured calibration, a fixed Standard/zero-offset baseline, and the camera's supported style/control ranges. |
| **3x3 matrix + gamma** | A temporary 3×3 colour matrix and one shared tone curve applied through supported camera APIs. | The selected LUT sampled over RGB colours; no chart calibration or Standard baseline is required. |

For Creative Style, the app predicts the 24 chart colours under the fixed baseline,
applies the LUT to those colours, then searches each available calibrated style for
the closest settings. Mono/Sepia use their measured WB response and omit inactive
saturation. The lowest-error applicable candidate is tried first.

For matrix/gamma, the app fits 2,048 RGB samples plus 385 gray/near-gray samples,
then evaluates the hardware-quantized result on 4,096 separate samples.

Neither fitter analyzes the current live-view frame. AE and AWB can continue to
operate without fitting every frame. Accuracy may vary with lighting and exposure.
Changing the underlying camera rendering can also change how well the approximation
represents the eventual saved image.

Before autofocus/capture, temporary preview settings are restored. The app waits
for the required original-colour preview acknowledgement before proceeding. It also
suspends the approximation for menus, setting edits, focus-related holds,
magnification, gallery and calibration, then resumes it when appropriate.

### Three different caches

| Cache | Saves work on | Does not do |
| --- | --- | --- |
| Compiled LUT `.BIN` | Reading/parsing a CUB into the app's numeric representation. | Eliminate full-image grading for each shot. |
| Creative Style `.FIT` | Searching style/contrast/saturation/WB combinations. | Make the chart model exact for every scene. |
| Matrix/gamma `.FIT` | Optimizing the matrix and tone curve. | Replace the full LUT used for saving. |

These are persistent SD caches. The active LUT/fits can also stay in memory.
Camera information in `CAMERA.INF` is a separate capability/calibration snapshot;
it lets the app avoid repeating a compatible native style-capability scan.

## 3. Taking photos and expected camera behaviour

### Capture and repeat shots

- The capture screen is button-free: use the **physical shutter** to take a photo.
- Half-press requests focus according to the current focus mode. MF remains MF.
- Full-press starts **one exposure**. The app uses single-shot drive; holding the
  shutter does not provide a burst sequence.
- While developing, grading, saving, fitting or performing a LUT operation, the
  camera may not be ready for another shot. Busy shutter presses are not queued
  for unexpected later captures.
- The session rearms after a successful save/recovery. There is no need to restart
  the app between ordinary photographs.
- If a preview approximation was active, a brief **Restoring preview** stage can
  precede focus/exposure. This is camera-state restoration, not another LUT fit.
- A full press made while a half-press restoration is already pending is retained
  once. Releasing half-press before deferred autofocus cancels that autofocus.

### Post-capture review: two appearances can be normal

The current app enables native review and also displays its own graded-image
review after saving. You may see a brief native review followed by the app's
review. The native image's exact processing stage can depend on the camera.

The app review is a reduced-size image derived from the LUT-graded pixel buffer;
it is not a new exposure or a second LUT application. **It has no automatic
dismissal timer.** It remains until half-press or another action returns to live
view. It is also distinct from opening the gallery and decoding a saved JPEG.
Some older bodies may not show the review reliably; missing review alone does not
establish that the saved image is missing.

### Menus, focus holds and leaving the app

- **MENU** opens Settings; **Fn** opens the quick grid. Half-press dismisses menus
  and cancels pending edits. Release the shutter fully before a fresh focus/capture
  press after dismissing a menu.
- Native-assigned AEL, AF/MF and focus-hold functions follow their supported
  hold/toggle behaviour. Key releases remain handled while the app is busy.
- **Settings → Exit app**, the first root item, returns to the native camera.
  An in-flight save or owned camera operation is allowed to finish/clean up first.
- Temporary app-owned native overrides are restored on normal teardown. Camera
  parameter edits are session-managed rather than stored as app preferences.
- Native sleep/wake behaviour is not implemented as a user-selectable feature;
  the capture activity keeps the screen awake. The calibration completion auto-exit
  described below is a separate behaviour.

## 4. Understanding the capture screen

The app overlays a transparent top status line, four bottom exposure values and
a side icon rail. Placement and icon aspect are adapted to the camera/display.
On the LCD, 3:2 preview is top-left aligned; 16:9 is centred. The app aligns its
guidelines and AF markers to the preview area rather than stretching the image.

![Capture-screen map: top status, side icons, AF guides, bottom exposure values and style-baseline warning on narrower and wide displays.](figures/capture-layout.svg)

*Screen map — schematic examples, not camera screenshots. Numbered circles are
guide annotations. The rail is on the right at physical display aspect ≥1.6,
otherwise on the left; an unknown-aspect legacy display defaults to the right.
Text and icon sizes are independently adjustable, so actual spacing can differ.*

### Top status line

| Example / text | Meaning |
| --- | --- |
| `Preview off` | The live view is not LUT-approximated. Saved photographs still get the active LUT. |
| `Style ~ MAE 1.2 / p95 3.4 [chart24] / vivid` | Approximation scores and the selected native preview style. `~` means approximate. `vivid` is the temporary preview recipe, not necessarily your starting capture style. |
| `Matrix ~ MAE … / p95 … [RGB4096]` | Matrix/gamma approximation scores on its separate RGB sample set. |
| `A7 II default / 13-style test` | The bundled A7 II candidate supplies the style model. `Custom calibration` identifies an SD override. |
| `Expected Standard / C0 S0 WB0` | Your capture baseline differs from, or cannot be verified against, the style fitter's expected baseline. |
| `Preview paused / original colour` | Temporary preview grading has been suspended, for example while restoring capture settings. |
| Active LUT title/name | The look that will grade the saved photograph. The built-in default is `slay Neon`. |
| `shot 1` / `next 2` | Session shot/attempt numbering, not the camera's DCIM filename counter. |
| `Preparing preview` | Loading compatible fits or computing missing ones. A cold fit can take time. |
| `Capturing`, `Developing`, `Applying LUT`, `Saving` | The current capture/processing stage. |
| `… / 3 s / …` | Elapsed whole seconds in the current timed stage, not shutter duration or an estimated time remaining. |
| `JPEG present: DSC….JPG (… bytes; primary JPEG complete)` | The named file was found and the primary JPEG structure passed the app's completeness check. This is not an image-quality assessment. |
| `Store returned; … unavailable` / `file unconfirmed` | The camera's store call returned, but independent named-file confirmation was unavailable or inconclusive. Check playback. |
| `RAW companion requested` | RAW saving was requested through the camera API; the app does not independently validate the ARW contents. |
| `Processing failed`, `fallback`, `Error` | Read the accompanying detail; a fallback is not confirmation of a successfully LUT-graded photo. |
| `Log error: …` | Writing diagnostics failed; this message can replace ordinary status detail. |

**MAE** is mean absolute error per RGB channel. **p95** is the 95th percentile of
the sampled absolute channel errors. Units are encoded RGB8 levels: MAE 1.2 means
an average absolute channel difference of 1.2 on a 0–255 scale for that sample set.
Lower is closer. They are not percentages or perceptual Delta E values.

`[chart24]` uses 24 modelled checker colours; `[RGB4096]` uses 4,096 held-out RGB
samples. **Do not directly rank the two methods by comparing these numbers.**
Neither score measures the current live frame or includes all calibration-model
uncertainty. p95 is not a maximum error guarantee.

### Bottom exposure values

Left to right:

| Display | Meaning |
| --- | --- |
| `1/125`, `0.500s`, etc. | Camera-read shutter time. |
| `F2.8` | Camera-read aperture. `F--` means unavailable, for example with some manual lenses. |
| `ISO 400` | Fixed ISO readback. |
| `ISO Auto` | Auto ISO is selected but no effective value is available. |
| `ISO A 640` | Auto ISO is selected and the camera reported an effective ISO of 640. |
| `EV +0.7` | Exposure compensation readback. It is not a histogram or an exposure-error meter. |
| `--`, `ISO --`, `EV --` | Missing/unreadable information, not a measured zero. |

The value controlled by a supported dial briefly turns **yellow** with a faint
background (about 1.2 seconds). Program shift can highlight both shutter and
aperture. Readouts dim while the app is not ready for shooting.

### Icons, AF indicators and guidelines

![Capture symbol key showing mode, focus, HOLD, baseline warning and the white-balance variants.](figures/capture-symbols.svg)

*Symbol key — the shapes follow the app's original renderer. HOLD and the warning
are optional state indicators, shown separately here.*

| Indicator | Meaning |
| --- | --- |
| Mode-dial icon with `P`, `A`, `S`, `M` | Current exposure mode readback. `?` means unrecognized/unavailable. |
| WB icon / `AWB` | White balance: sun/cloud/shade/bulb/flash symbols identify common presets; AWB is automatic. |
| `FL W`, `FL C`, `FL N`, `FL D`, `FL` | Fluorescent WB variants. |
| `K`, `C`, `C1`–`C3` in the WB icon | Colour-temperature or custom WB selection; `K` is a mode badge, not the numeric Kelvin value. |
| Focus-frame icon with `AF-S`, `AF-C`, `AF-A`, `AF`, `MF`, `DMF` | Camera focus-mode readback. It is not a focus-success indicator. |
| Yellow `HOLD` | The app's supported focus-hold function is active. |
| Yellow triangle with `!` | Active Creative Style preview is based on a different/unknown starting baseline. Open **LUT & output → Style preview warning** for details. |
| White/gray AF guide | Available AF region/position guide. Wide AF may show fewer idle guides to avoid clutter. |
| Yellow AF guide or dot | Focusing/pending AF feedback. |
| Green AF boxes or dot | Camera-reported focused/locked feedback. |
| Orange AF guide or dot | Camera-reported AF failure feedback. |
| Rule-of-thirds, square or diagonal/square lines | The camera's native grid selection, drawn by the app. These guides are not written into photographs. |

The current icon rail does **not** provide battery, JPEG-quality or RAW-enabled
icons. Check output mode in Settings and size/quality in the native camera.
DISP, when routed through its supported native assignment, toggles app overlays.

![Focus feedback: yellow pending, green focused and orange failed; native review followed by persistent app review and half-press return to live view.](figures/focus-review.svg)

*Focus and review — AF feedback is distinct from the rail's focus-mode icon.
The review sequence illustrates the two appearances described in section 3.*

## 5. Camera settings and compatibility

### What the app reads

The app reads camera parameters, advertised supported values/ranges, native
button/dial assignments and available status callbacks. UI values are snapshots
of that readback, not hard-coded assumptions about your camera.

Readback is refreshed during idle operation (normally around once per second),
after relevant controls and on **Refresh camera readback**. Polling is suspended
while capture is busy or temporary preview settings are owned, so those preview
adjustments are not mistaken for your normal capture baseline. A display can
therefore briefly show the last known value rather than a new live measurement.

Camera commands run on the camera worker. The UI requests actions and renders
snapshots; it does not continuously query the hardware while drawing.

### Inherited settings, temporary changes and app preferences

| Group | Behaviour |
| --- | --- |
| Shutter, aperture, ISO, WB, focus and metering | Camera-sourced, subject to supported session controls and shooting-mode restrictions. |
| Image size / JPEG quality | Inherited from the native camera; no dedicated app editor. |
| Custom WB / colour temperature | Existing camera values can be inherited. The app offers supported direct WB presets, not custom-WB measurement or a dedicated Kelvin editor. |
| Native button/dial assignments | Resolved in the current exposure mode, including supported M-mode dial swap and AEL/AF-MF lever behaviour. |
| Drive | Temporarily uses single shot. |
| Storage format | Temporarily uses the JPEG capture pipeline; the app's RAW-companion toggle is handled separately. |
| HDR / digital zoom | Supported HDR and smart/super-resolution/precision-zoom controls are temporarily disabled as required by this capture path. |
| Preview style/WB or matrix/gamma | Temporary app-owned adjustments; restored before focus/exposure and on normal teardown. |
| LUT selection, output toggles, display sizes, gallery options, preview mode/key | App preferences, saved centrally in SD `LUTLITE/CONFIG/APP.CFG`. |

The app does not store a private SD copy of your native exposure settings or button
assignments to reapply at next launch. Set native features without an app editor
in the native camera before launching. Starting Creative Style, its sliders, WB
offsets, Picture Profile, grid choice and JPEG quality are examples.

### Availability and model differences

- **P/A/S/M are the supported shooting modes.** On a body with a mode dial, use
  that dial. Software mode selection is offered only when the camera explicitly
  reports that it has no mode dial. Unsupported AUTO/scene/movie positions can be
  mapped to P for this still-capture session; inspect the readback.
- Aperture adjustment needs A or M; shutter adjustment needs S or M. A fixed
  aperture ring or manual lens can limit app control/readback.
- EV availability depends on the mode. A marked physical EV dial can own the value,
  preventing the app's step editor from overriding it.
- Auto ISO in M is camera-dependent. If the camera refuses it or changes mode,
  the app reports the failure and restores the prior fixed-ISO state where possible.
- Focus options, flash, flexible spots, magnification and hold functions appear
  only as supported by the camera/lens/API. Unsupported functions show a message
  rather than an invented setting.
- NEX-5R and A7 II are the principal development/test bodies. Working still captures
  have been reported on both; this does not establish every feature on every body
  or firmware. Model recognition for display geometry is not full camera support.
- The bundled style model is specifically for the A7 II. Another body may load it,
  but that does not make its colour response calibrated. Use a measured custom
  calibration for that body, or evaluate another preview mode.
- Matrix/gamma requires advertised camera support and successful application.
  Full-LUT saving does not require either preview method to be available.

## 6. Controls and complete Settings reference

### General navigation and editors

| Control | Normal function |
| --- | --- |
| MENU | Open Settings; go back within menus. |
| Fn | Open the quick grid. |
| Wheel / Up / Down | Move menu/list selection. |
| Left / Right | Page through Settings/lists; context-specific actions in editors/gallery. |
| Centre / OK | Open or confirm the selected item. |
| Touch a supported row/button | Select/open/confirm that action. |
| Half-press in a menu/editor | Dismiss panels and cancel a pending edit; release before a new shooting press. |
| Playback on the capture screen | Open review/gallery. Inside the 5R LUT browser it has a different, contextual role. |

**List editor:** highlight a choice, then OK applies it and checks readback.
MENU/Back cancels without applying the highlighted item.

**Step editor:** increases/decreases are previewed on the camera. OK keeps the
result; MENU/Back restores the entry value. Follow the on-screen direction hints.

**Flexible AF-point editor:** arrows preview the point position; rotary changes
spot size when available. OK keeps the result; Back restores it. Coordinates such
as `Point -200, 100` use native −1000…+1000 coordinates, not screen pixels.

**Focus magnifier:** directions/dials move the view, centre cycles supported
magnification levels, and half-press exits. MF/DMF ring assistance follows native
enable/duration settings when supported.

### Settings root

The root contains **Exit app**, **Capture & focus**, **LUT & output**, **Display**,
**Native controls** and **Tools**, in that order. Exit waits for required save and
restoration work. Each category remembers its selection while navigating the menu.
The header's **“N of M”** is the menu page number, followed by the camera/app stage.
In preference pickers, **Current** marks the applied choice; **Saving to SD** means
publication is in progress; **Not saved / retry** means the session value has not
been persisted. A percentage beside a size item is a UI scale, not image quality.

### Capture & focus

![Settings icon key: mode dial, aperture iris, ISO box, WB sun, focus brackets, LUT grid, picture frame, metering bolt and gear.](figures/menu-symbols.svg)

*Menu symbols — these appear beside row labels. The row label defines the action;
the generic menu symbol does not report the current camera setting.*

| Item | Use / suggested setting |
| --- | --- |
| Exposure mode | Follow the physical P/A/S/M dial, or select a supported mode on a confirmed dial-less body. |
| Shutter / aperture / EV | Opens **Aperture**, **Shutter speed**, **Exposure compensation** step editors. Availability follows the mode/dial rules above. |
| ISO | Choose a camera-advertised ISO, including Auto where supported. |
| White balance | Choose supported direct presets. AWB is valid for ordinary shooting; fixed WB helps repeatable comparisons. |
| Focus mode | Select advertised AF-S/AF-C/AF-A, MF or DMF variants. |
| Focus area | Select a supported area. Choosing flexible spot can open position/size editing. |
| AF point | Open flexible-point positioning when supported by the current area/camera. |
| Face priority | Set the supported native face-detection mode. The app does not add a native face-box overlay. |
| Focus magnifier | Start/cycle the camera's supported focus magnification. Useful for MF. |
| Metering | Choose a camera-advertised metering mode. |
| Flash mode | Choose a camera-advertised flash mode; actual operation depends on the camera/flash. |
| Flash compensation | Adjust the supported native flash-compensation value. |
| Refresh camera readback | Request fresh values and native assignment information; does not intentionally change settings. |
| Cancel pending capture | Request cancellation before exposure and wait for acknowledgement. It is not a way to undo an already saved photo. |

### LUT & output

| Item | Use / suggested setting |
| --- | --- |
| LUT selection | Browse the built-in LUT and SD LUTs; select, generate or sample-preview a look. |
| Style preview baseline / Style preview warning | Opens current/expected values for Creative Style, contrast, saturation and both WB offsets, plus explanatory rows. It is informational, not an editor. |
| Live view mode | Opens **Off**, **Creative Style**, **3x3 matrix + gamma**. OK applies/saves; Back cancels. An unavailable explicit choice reports why and retains the current mode. |
| Cache all preview fits | Precompute supported style and matrix/gamma fits for every available LUT. Styles use Standard/zero baseline. Prefer doing this before shooting, or offload it to a PC. |
| Export camera info | Force a fresh capability scan and write `LUTLITE/CONFIG/CAMERA.INF` for the PC builder. It includes the active calibration. |
| Cache all LUTs | Generate/reuse compiled CUB binaries for the collection. This alone does **not** precompute preview fits. |
| Clear all caches | Remove derived compiled/preview caches from SD/private cache. Keep this for troubleshooting; normally retain caches for speed. Source LUTs, photos, configuration, camera info and logs are retained. |
| Live view toggle key | Select **None**, **Custom 1**, **Custom 2**, **Custom button**, **Delete button** or **Soft key B**. The chosen key cycles supported preview modes temporarily on the capture screen, once per press; menus/gallery retain contextual functions. The next launch uses the last mode selected in Settings. Changing the key binding does not save a temporary mode. |
| Save mode | Read-only summary of the two output toggles below. |
| Save original JPEG | When On: one exposure produces an ungraded native-developed JPEG plus the graded JPEG. Enabling it turns Save RAW off. |
| Save RAW | When On: request a RAW companion alongside the graded JPEG. Enabling it turns Save original JPEG off. Unsupported API requests are reported. |
| Review / gallery | Open the embedded gallery. |

Both output toggles default to Off. They apply to the next exposure and persist
on SD. Original/graded JPEGs use native naming; the app does not offer simultaneous
original JPEG + graded JPEG + RAW. RAW companion contents/naming and paired-JPEG
firmware behaviour should be checked on the body in use.

The baseline-details page contains: **Creative Style**, **Contrast**, **Saturation**,
**WB A-B offset**, **WB G-M offset**, **When settings differ**, **Capture settings**,
**Auto white balance / exposure**, and **Matrix/gamma preview**. Scroll/page to see
the explanation as well as the individual values. A missing value is shown as a
warning rather than assumed to be zero.

### Display

| Item | Use / suggested setting |
| --- | --- |
| Capture text size | Capture/status text scale. |
| Menu text size | Menu/editor/gallery text scale. |
| Icon size | Independent icon scale. |
| Native guidelines | Show the camera's grid selection; change the choice in the native camera. |
| Display geometry | Read-only model/output/aspect information, useful if placement or icon proportions look wrong. |
| Gallery tiles | Cycle 2×2, 3×3, 4×4, 5×5. Default 4×4; smaller grids give larger thumbnails. |
| Zoom position overview | On/Off miniature position overview while zooming in the gallery. Default On; gallery C1 also toggles it. |

Size choices are **80%, 100%, 120%, 140%, 170%, 200%**. Select a size and confirm;
Back cancels the picker. These preferences are saved separately on the SD card.

### Native controls

| Item | Meaning |
| --- | --- |
| Native button assignments | Read-only list of the camera's bindings. Change assignments in the native camera, then refresh/reopen. |
| Native dial preferences | Readback of dial swap/EV ownership and related native values. |
| Refresh camera readback | Refresh the inspection data. |

The binding list covers **Dial 1 +/−, Dial 2 +/−, Wheel +/−, Up, Down, Left, Right,
Centre, Fn, AEL, AF/MF, AF/MF-AEL button, Custom 1, Custom 2, Preview button,
Focus hold, Custom button, Delete button and Soft key B**. Some entries may not
exist physically or report a function on your body.

`L…` identifies a native logical-function code; `C…` identifies a custom-assignment
code. These are diagnostic identifiers, not LUTs or exposure values. `Unassigned`
means no action is assigned; `Assignment API unavailable` means the app could not
read that information. An unknown function code does not mean the app implements it.

### Fn quick grid

Fn follows the camera's recognizable native slot layout, including unavailable
slots. If there is no usable native layout, the app supplies a fallback grid.
Six-slot layouts and larger layouts are supported.

Enabled functions can include **ISO, WB, exposure compensation, exposure mode,
focus mode/area, metering, flash mode and flash compensation**, subject to camera
support. A dim/disabled slot is not operable in this app. In particular, a native
Fn label such as Creative style, DRO/HDR, Picture effect or Drive mode does not
imply a corresponding app editor. Use the native camera for unsupported items.

Wheel moves between slots; arrows move within the grid. OK/tap opens an enabled
item. Confirming/cancelling its editor can return to Fn. MENU switches from Fn to
Settings, while Back leaves Fn. Half-press dismisses it
for shooting.

### Tools

| Item | Use / suggested setting |
| --- | --- |
| Calibrate all styles | Advanced chart-capture sequence, up to 365 A7 II JPEGs. Not needed for ordinary use of the bundled A7 II model. |
| Calibrate original six styles | Older six-style chart-capture design, up to 158 JPEGs. Use for a deliberate legacy calibration workflow. |
| Clear all caches | Same cache deletion action as in LUT & output. |
| UI renderer | Toggle Widgets/Canvas for Settings rendering. Leave Widgets unless comparing UI performance. |
| Measure menu UI | Start/stop menu timing diagnostics. Leave Off for normal use. |
| Export logs | **Placeholder, not implemented.** Copy the existing SD diagnostics directory from a PC. |
| Other app preferences | **Placeholder, not implemented.** |

## 7. Selecting and comparing LUTs

Open **LUT selection**. The browser scans `LUTLITE/LUTS` without descending into
subdirectories. Each entry can show its filename, embedded `TITLE` and first comment.
An **asterisk** marks the active shooting LUT. The built-in Neon entry remains
available even when the SD LUT directory is empty.

| Action | C1/C2 bodies | NEX-5R / touch |
| --- | --- | --- |
| Select highlighted LUT | Centre/OK | Centre/OK or tap the row. |
| Generate its binary without selecting | C1 | Soft key B, or Generate button. |
| Preview it on the bundled sample | C2 | Playback, or Preview button. |
| Move/page through the list | Wheel/arrows | Wheel/arrows; touch selection. |

The sample preview does not photograph the current scene and does not change the
active shooting LUT until selected. Within sample preview:

- Arrows/wheel or Previous/Next browse LUTs.
- OK or C1/soft key B selects the displayed look.
- C2/playback or Compare toggles original/graded sample appearance.
- MENU returns to the list.

**Rescan LUTs** refreshes files copied from the PC. **Cache all LUTs** compiles the
collection without changing the active look. **Clear all caches** removes derived
files. Leaving a batch operation stops it between LUTs; the current native operation
can finish first. Invalid LUTs are reported rather than replacing a working selection.

If the saved SD LUT is missing/unloadable at startup, the app falls back to bundled
Neon and reports the fallback. If loading succeeds but saving the preference fails,
the new look remains active for that session; select again to retry persistence.

## 8. Review and gallery

The retained post-capture review described earlier is separate from **Review /
gallery**. Open the gallery with Playback from capture or its Settings item.
It browses JPEGs using the camera's catalogue, with a DCIM fallback where needed.
RAW files are not independently displayed as gallery images.

### Gallery controls

| Context | Control / result |
| --- | --- |
| Single fitted photo | Wheel/arrows browse photographs; OK toggles zoom. |
| A7 II grid/zoom shortcuts | AEL/AF-MF-AEL enters/leaves the grid when not zoomed; while zoomed it steps out. C3 opens zoom from a single photo or leaves the grid. |
| NEX-5R grid shortcut | Down opens the grid from a single, nonzoomed photo. |
| Thumbnail grid | Arrows move by cell/row; wheel moves sequentially. OK or tapping a thumbnail opens it. |
| Zoomed photo | Wheel changes magnification; arrows pan. OK or MENU returns to fit. |
| Position overview | C1 toggles the miniature overview; its rectangle marks the viewed region. |
| Delete | Delete button, or 5R Soft key B, opens confirmation. Arrows choose; OK confirms. Initial choice is Cancel. |
| Leave gallery | MENU/Back from ordinary browsing, Playback, or half-press. A dismissing shutter gesture is consumed; release before a fresh capture press. |

Zoom is measured **relative to fit-to-screen**, up to 32×; it is not automatically
a 1:1 sensor-pixel indication. The top line shows filename, zoom multiplier and
available image/detail information:

- `Loading preview…`: reading the initial preview.
- `JPEG detail loading…`: decoding a visible region of the full JPEG.
- `JPEG W×H / detail 1:N`: JPEG dimensions and the detail decoder's sampling factor.
- `Preview only / detail failed: …`: the preview remains available, but full-JPEG
  detail could not be loaded.

In the grid, a **yellow border** marks the selected thumbnail; other borders are
gray. `...` marks a thumbnail still loading, and `Unavailable` marks a failed
thumbnail. Touch can open a thumbnail, swipe grid pages or single photos, tap a
single photo to toggle zoom, and drag a zoomed view to pan.

Deletion is a real file/catalogue operation: **the associated RAW can be removed
with its JPEG**. The app releases the camera before transferring to its deletion
workflow. Confirm only the intended photo. A paired original JPEG is a separate
JPEG entry, not automatically the RAW companion of a graded image.

## 9. Importing data from a PC

Use the SD card root as the starting directory. A typical layout is:

```text
DCIM/                         camera photographs
LUTLITE/
  LUTS/                       your .CUB / .CUBE source files
  CONFIG/
    APP.CFG                   app preferences
    CAMERA.CAL                optional custom style calibration
    CAMERA.INF                exported camera information/capabilities
  CACHE/
    XXXXXXXX.BIN              compiled LUTs
    STYLES/XXXXXXXX.FIT        Creative Style fits
    MATRIX/XXXXXXXX.FIT        matrix/gamma fits
  DIAG/                       diagnostic logs
  CALIB/RUNnnnn/SHOTS.TSV      calibration-run manifest, if captured
```

### Import LUTs

1. Exit the app and make the SD card available to your PC.
2. Copy compatible LUTs directly into **`LUTLITE/LUTS/`**. Prefer DOS 8.3 names,
   such as `MYLOOK.CUB`, for camera-filesystem compatibility.
3. Return the card, reopen the app, then open **LUT selection** or choose **Rescan LUTs**.
4. Select a look with OK. Its binary cache is generated automatically if needed.

Supported LUTs are ordinary **3D CUBE tables with 2–65 points per axis**, optional
`TITLE`, `#` comments and `DOMAIN_MIN`/`DOMAIN_MAX`. Extensions `.CUB` and `.CUBE`
are recognized case-insensitively. 1D LUTs and combined shaper/3D LUTs are not
supported. The app does not convert Sony Log or scene-linear input into a LUT's
expected space: choose looks intended for camera-developed RGB images.

The repository's [optional collection](../optional-luts/README.md) supplies
additional slay and GTG looks with short filenames. Copy the files you want out of
their collection subfolders into the single SD LUT directory. Only Neon is bundled.

### Import a custom calibration

For an already fitted profile, the repository exporter creates the camera binary:

```sh
python3 tools/export_calibration.py results/my-camera-fit/profile.json CAMERA.CAL
```

The output file must not already exist. Copy it to **`LUTLITE/CONFIG/CAMERA.CAL`**
and reopen the app. A custom file takes precedence over the bundled calibration.
An invalid custom file disables style fitting with an explanation; it does not
silently fall back to the A7 II bundle. To return to the bundled model, move/rename
the override, for example to `CAMERA.OLD`, and reopen.

`CAMERA.INF` and `CAMERA.CAL` serve different purposes. **Do not rename an exported
camera-info file to CAMERA.CAL.** A cache or camera-info snapshot also does not
install a new calibration into the app.

### Import caches

Copy the PC builder's **output-directory contents** into `LUTLITE/CACHE`, preserving
its `STYLES` and `MATRIX` subdirectories and generated filenames. Keep the original
CUBs in `LUTLITE/LUTS`: the app hashes them to validate/cache-match the content.
Renaming a cache by hand does not change the full identity recorded inside it.

## 10. Precomputing caches on a PC

This moves LUT parsing and preview fitting off the camera. It does not eliminate
exposure, full-resolution LUT grading, JPEG saving or preview restoration time.

### Export once for the intended camera configuration

In the app, select **Settings → LUT & output → Export camera info** and wait for
the success message. The result is **`LUTLITE/CONFIG/CAMERA.INF`**. It contains
camera/platform/firmware identification where available, exact active calibration,
supported style/control ranges, matrix support and format/fitter versions.

The export action deliberately refreshes capabilities, so it can temporarily
cycle through styles before restoring your settings. If `CAMERA.INF` is absent,
discovery runs at startup before Ready, even with live preview Off. This discovery
also saves a record. Later compatible preview preparation reuses the record,
including across app restarts, without repeating the scan.

Export again after a calibration/camera/firmware/fitter change or relevant
capability restriction. Shooting-mode and WB-preset changes can invalidate a
capability snapshot; fluctuating AE/AWB readings do not. If explicit active-control
bounds are missing, the app re-probes rather than trusting an old fixed value.

### PC requirements

Use a copy of this repository matching the app. The utility needs **Python 3.8+,
JDK 17+, and clang++ or g++ with C++11/pthreads**. Linux, macOS and Windows through
WSL are supported workflows; native Windows is not currently supported. Android
SDK/NDK and scientific Python packages are not needed for cache generation.

Run from the repository root. Replace `/media/CARD` below with your card's mount
path. The utility respects `JAVA_HOME` and `CXX`, and builds host helpers in
`out/pc-cache`. It scans the specified LUT directory nonrecursively and includes
the built-in Neon LUT automatically.

### Generate all applicable caches directly on the card

```sh
python3 tools/cache_luts.py \
  --camera-info /media/CARD/LUTLITE/CONFIG/CAMERA.INF \
  --luts /media/CARD/LUTLITE/LUTS \
  --output /media/CARD/LUTLITE/CACHE
```

This generates compiled binaries and the preview methods supported by the export.
Creative Style uses the fixed Standard/zero baseline. Matrix/gamma uses the LUT
alone. No new scene photographs or live-view frames are required.

### Generate CUB binaries only

Camera information is unnecessary for binary compilation:

```sh
python3 tools/cache_luts.py --binaries-only \
  --luts /media/CARD/LUTLITE/LUTS \
  --output /media/CARD/LUTLITE/CACHE
```

### Inspect the export

```sh
python3 tools/cache_luts.py \
  --inspect /media/CARD/LUTLITE/CONFIG/CAMERA.INF
```

This validates and prints identity, capability context, calibration hash, styles,
matrix support and format versions. The file itself is binary, not a text settings
file to edit manually.

### Generate locally, then copy

You may use a local copy of `CAMERA.INF` and the CUB directory, with an output such
as `results/pc-cache`. Copy everything **inside** that output directory into SD
`LUTLITE/CACHE`. The output directory is already the cache root; do not create an
extra nested `CACHE/CACHE` level.

Valid existing caches are reused; missing/corrupt files are rebuilt. A bad LUT is
reported and later LUTs continue. Any failed LUT causes a nonzero process exit
status. Incompatible camera-info versions are rejected. The app independently
validates full hashes/checksums before reuse, and computes missing fits normally.

Style cache identity includes LUT content, calibration content, relevant style
capabilities and fitter version. Matrix cache identity includes LUT content and
fitter version. Compiled binaries include LUT content identity and binary format
version. Changing a LUT's bytes—even only its comments—changes its content hash.

The desktop tool uses the app's actual Java style fitter and C++ LUT/matrix code.
See [PC cache details](PC_CACHE.md) for implementation and verification information.

## 11. Calibration tools

Calibration is an advanced workflow for measuring a camera's Creative Style
response. **It is separate from fitting a particular LUT or generating caches.**
Ordinary A7 II use can start with the bundled candidate without a new chart run.

- **Calibrate all styles** captures up to 365 A7 II JPEGs across all 13 styles,
  including repeated references and combination checks. Fewer supported styles
  reduce the sequence. There is no overall time cap; allow roughly an hour or
  more rather than treating an early estimate as a deadline.
- **Calibrate original six styles** retains the older, up-to-158-shot design.
- Use a Classic 24-patch checker, tripod, stable even lighting, M exposure, fixed
  ISO/WB, MF, sRGB and suitable JPEG quality. Manual-lens EXIF is not required.
  Follow [the full capture instructions](CALIBRATION_FULL.md) for setup/exposure.
- Calibration photographs are ungraded. Extra original-JPEG/RAW outputs are
  temporarily suppressed. The run restores its visited style/WB settings afterward.
- MENU during capture requests a stop after the current save. A failed/uncertain
  shot is not automatically retried.
- After successful completion and restoration, the calibration screen starts a
  **60-second idle exit countdown**. Any key, wheel or touch interaction cancels
  auto-exit; leaving the screen also cancels it. It does not start for a failed or
  partial run.
- Retain the run's `LUTLITE/CALIB/RUNnnnn/SHOTS.TSV` and all DCIM JPEGs it names.

On the PC, [annotate/analyze the chart](CALIBRATION_ANALYSIS.md), review the
measurements, then [fit a calibration model](CALIBRATION_FITTING.md). Export its
profile to `CAMERA.CAL`, install it as above, export fresh camera info, and regenerate
style fits. A calibration capture does not automatically replace the bundled model.

## 12. Messages, troubleshooting and diagnostics

| Situation | Meaning / next step |
| --- | --- |
| Styles cycle at startup | With no `CAMERA.INF`, the app records style-specific capabilities before Ready. An existing record skips this startup step. Incompatible records may need a later scan; Export camera info intentionally refreshes it. |
| Preview preparation takes time | One or more fits/caches are missing or invalid. Precompute before shooting; selecting matrix mode alone does not run the style search. |
| Warning triangle | Check **Style preview warning**. Match Standard/C0/S0/WB0 in the native camera for the expected style-preview baseline, or accept that the preview can differ. |
| Saved image differs from live view | Preview is approximate. Compare against the saved image; check LUT input colour space, baseline and calibration. Off/On should not intentionally change final LUT application. |
| Photo appears twice and remains | Native review and app review can both appear. Half-press dismisses the app review; no timeout is configured. |
| Graded image is absent from review | Check gallery/native playback and the save status. Review allocation/display can fail separately from saving. |
| `Not saved` / SD preference error | The session choice may be active without persistence. Retry the relevant preference action after resolving the SD write failure. |
| `SD preview cache not saved` / `Camera info not saved` | Computed preview can still work, but the next session may need preparation again. Check the SD directory/write status. |
| Unsupported/unavailable setting | The camera did not advertise/support the necessary control or refused it. Use a supported choice or configure the feature natively. |
| `Store returned` but file unconfirmed | Check the actual DCIM file/playback. This is weaker evidence than `JPEG present`; it is not proof that the save failed. |
| Preview-restoration or uncertain-save error | Follow the displayed instruction, usually Exit/reopen. The app blocks unsafe repeat capture rather than guessing that the previous operation completed. |
| PC cache not reused | Confirm CUB bytes, active calibration, capability context and matching tool/app versions. Re-export information if needed; keep source CUBs on the card. |

Diagnostics are under **`LUTLITE/DIAG`**. Copy that directory using a PC; the
**Export logs** menu item is only a placeholder. For an issue report, include app
version, camera/firmware, LUT, preview mode, starting settings, displayed scores
and the sequence of actions. A saved image and a photograph of the screen help
distinguish live preview, post-capture review and actual file output.

Useful cache log events include `preview_cache … hit`, `preview_capabilities …
saved record reused`, `camera_info_saved` and the corresponding error/miss events.
Clear caches only when you want to remove derived data and accept regeneration;
it does not reset app preferences or erase source LUTs/photos.

---

**Further reading:** [preview test/profile limitations](LIVE_PREVIEW_TEST.md),
[PC caching](PC_CACHE.md), [output modes](OUTPUT_MODES.md),
[app preference storage](APP_CONFIG.md), [asset credits/licences](../ASSET_LICENSES.md).
