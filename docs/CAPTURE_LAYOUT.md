# Capture layout: 0.1.16-layout2

The current **0.1.23-controls2** candidate retains [SD-persisted app preferences/text sizing](APP_CONFIG.md)
and retains [model recognition and icon aspect correction](SCREEN_GEOMETRY.md)
on top of the layout recorded below.

Layout checkpoint: **0.1.16-layout2**, versionCode **17**.
Release build, host suites, source/APK identity and signing continuity passed.
APK: `dist/PMCALutCameraLite-0.1.16-layout2.apk`, **3,340,278 bytes**, SHA-256
`d70712fd20bafa80543c27a848797b7f28c34730a27de6e810b021c50f139910`.

## Compact transparent text overlay

- Status and detail are merged into one transparent 18-pixel text line. Elapsed
  time appears there only during work; the permanent log-path line is removed.
  Logging still uses `LUTLITE/DIAG/TEST0.TXT`; log failures appear in the status.
- Header height comes from the font's ascent/descent plus four pixels for its
  shadow. Consistent pixel text units replace the previous mixture of scaled
  text and fixed-pixel container height that could clip the third line.
- The exposure row is transparent. Wide/legacy layouts retain 20-pixel text
  in a 32-pixel row. Squarer layouts use 22-pixel text with row height fitted to
  font ascent/descent plus two pixels, without Android's extra font padding.
- Both text overlays have a small black shadow. Shadows require extra drawing
  and transparency requires composition; neither is free. Values update only
  on changes, and elapsed time ticks only during work. Actual camera rendering
  cost remains unmeasured.
- Review margins follow the new header and exposure-row heights; the rail starts
  eight pixels below the header.

The 5R's wider-looking icons are consistent with its 640x480 Android surface
being mapped to a wider physical screen (non-square effective UI pixels).
Physical aspect and framebuffer aspect can differ; apps drawing coordinate-square
icons without compensating will show the same effect. Its exact mapping remains
unmeasured on the plain legacy display path.

Camera checks: confirm a complete single header line, readable transparent text
over light/dark scenes, slightly larger and more tightly fitted bottom text on
squarer layouts, and responsive capture/progress. The layout selection below
continues to use aspect/API rather than camera model names.

## Previous candidate: 0.1.15-layout1

VersionCode **16**. Removes the capture-screen Capture/AF/Cancel/Settings/Exit
button row and its focus/centre-button interception. Physical shutter and
half-press remain active; MENU opens settings. Centre/directional/custom keys
use the existing read-only native-assignment inspection. **Exit app** is the
first menu entry in both renderers. Android Back still exits from capture.

## Readout

- A transparent 48-pixel-wide side rail contains three 36-pixel state icons:
  exposure mode, white balance and focus mode. No adjacent value labels.
- P/A/S/M, AUTO, AWB, MF/DMF/AF-S/AF-C/AF-A are intrinsic icon markings.
  WB presets use independently drawn sun, cloud, shade, bulb and flash symbols;
  fluorescent/custom/temperature presets use compact badges. Unknown states
  show `?`; full raw values remain available in Settings.
- Shutter speed, aperture, ISO and EV occupy a single 32-pixel bottom strip.
  Readbacks dim while busy. Native-input hints use the existing header detail
  line rather than consuming another bottom row.
- The review area has top/bottom margins of 76/32 pixels, recovering 92 pixels
  vertically from the preceding candidate. The native preview surface is intact.

## Default rail placement

No camera model names are used for layout selection:

1. If the current display provides physical aspect, ratio **>= 1.6** selects
   the right rail; narrower/squarer screens select the left.
2. With no physical aspect, Sony **API 0/1** uses the right rail by default.
   This is a legacy-platform heuristic, not proof of a spare preview strip.
   Its working display path avoids Sony display queries. In particular, the
   5R reports Android 640x480 despite its wider physical display.
3. Other cameras fall back to the same threshold on Android view dimensions.
   Unknown dimensions start with the left rail. Display/surface updates reapply
   the decision.

The right-edge placement needs a camera check against the actual unused preview
area. The rail is transparent in both layouts. Less opaque UI and fewer widgets
recover screen space, but do not establish a rendering-speed improvement;
transparency, icon shadows and display composition have costs of their own.

## Verification

Release build and host suites passed. Artifact:
`dist/PMCALutCameraLite-0.1.15-layout1.apk`, **3,339,958 bytes**, SHA-256
`4230323c49cbc0daca0cc225d523a0b178ef7c21309398e579a4391b5d4e027f`.
Source/APK identity and signing continuity with 0.1.14 were verified.

Host checks cover physical-aspect priority, legacy and dimension fallbacks,
expanded review geometry, reordered menu/readback indices, state badges and
existing contextual key-release suppression. Release build checks cover the
Android UI compilation, capture/session suites and signed APK format.

On camera, check rail placement/legibility, all four bottom values, MENU then
Exit app, centre/directional key inspection without accidental capture, and
three sequential shutter captures. Readback/settings-editing stage and repeat
capture acceptance are described in [CONTROL_READBACK.md](CONTROL_READBACK.md).
