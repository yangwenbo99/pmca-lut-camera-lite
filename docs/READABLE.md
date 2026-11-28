# Readability and EVF alignment — 0.1.34-readable

## Button padding fix — 0.1.36-buttons

VersionCode **37** addresses the owner's report of button labels clipped at the
bottom at 100% and 120% menu text size. All app buttons now use zero vertical
padding, four pixels of horizontal padding, no extra font padding, and no
theme-imposed minimum dimensions. Labels are centred on a single line; labels
too wide for their button use an ellipsis. This applies to Settings Back, LUT
browser/preview actions and control-editor buttons. Camera confirmation is pending.

## Original readability milestone

VersionCode **35**. Widget labels and buttons explicitly use Android's default
typeface with bold weight, including capture readouts, Settings, LUT menus and
control editors. Canvas Settings retains its existing normal-weight paint.
The owner reported thin widget text but comfortable Canvas text; the final visual
weight still needs camera evaluation.

**MENU → Display** now provides independent **Capture text size**, **Menu text
size**, and **Icon size**, each with **80, 100, 120, 140, 170, 200%** presets.
Existing capture choices are preserved. Menu/icon defaults are 100%. Menu text
also scales LUT browser/preview controls, editors and Fn grid labels. Icon size
scales Settings symbols and the capture rail, including its HOLD badge.

All three settings persist in `LUTLITE/CONFIG/APP.CFG`. Text scaling always uses
the original pixel size; revisiting panels or changing outputs cannot compound
the scale. At the owner's request the existing row counts and control layouts
remain in use: large sizes may truncate or overlap. Adaptive layout is deferred.

The owner clarified A7 II 3:2 live view is top-aligned on the LCD and vertically
centred in the EVF. `DisplaySession` forwards active `DEVICE_ID_FINDER` identity
alongside physical aspect, including output changes with identical aspect ratios.
Guidelines, AF frames and the point editor now share the output-aware fit.
LCD 3:2 remains top-left; EVF 3:2 is vertically centred; 16:9 remains centred.
Unavailable output queries reset to the existing non-EVF fallback. The 5R plain
display startup path remains in use.

Host checks cover all presets, independent preference preservation across LUT
updates, picker navigation/cancellation, LCD–EVF switching with identical aspect,
failed queries, and image-centred AF geometry. On-camera font and overlay
acceptance is pending. Post-shot downsampling remains nearest-neighbour.
