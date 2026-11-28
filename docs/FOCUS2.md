# Focus-area aliases and Zone investigation — 0.1.29-focus2

VersionCode **30**. Includes the 0.1.28 Fn fallback and 0.1.27 focus-position fixes.
Camera acceptance of this correction is pending.

## Confirmed Wide defect

The A7 II 0.1.27 logs in `external/a7ii/TEST0.TXT` establish the entry dependency:

- Entering with Wide yields `multi`; selecting Centre and then `multi` succeeds
  (session `d0e81a47…`, requested `multi`, actual `multi`).
- Entering with Centre or Flexible Spot makes the old alias filter choose `wide`
  instead. All three write paths leave the old mode active. The controller then
  removes Wide, while the already-open editor retains its stale choice.

The filter discarded alternate native spellings too early. It now prefers `multi`
for Wide unless the current camera value is already its other spelling, and retains
the complete advertised list for fallback attempts. A rejected spelling is followed
by its advertised equivalent; no unadvertised raw mode is guessed.

Readback recognizes the existing `multi`/`wide` and `zone`/`local` UI families and
keeps the actual camera value. Editor selection follows the same equivalence, so
canonical readback does not highlight an unrelated row. The native modifier write
path no longer overwrites the modifier's output with the original raw string.
Refused entries remain retryable rather than being permanently removed from the
session; the error reports the current mode.

## Zone is not yet established

The owner added `TEST0-2.TXT` after starting from native Zone. Both new sessions
(`1c527ac7…`, `ebe71ab8…`) expose `multi`, and the AF callback supplies the same
26-frame multi table seen in Wide. `local` requests are refused. Thus this is not
merely a wrong English label: the app is reading a Wide-mode value from the API.
It would be incorrect to relabel every `multi` as Zone, since real Wide also uses it.

The previous logs first record the area after capture setup. They cannot distinguish
camera-open inheritance/conversion from a later setup write. This candidate records
`focus-area-type` and its full advertised list at initial camera parameter read,
before JPEG setup, at RAW preconditions, and at focus-control initialization.
Only advertised alternate Zone spellings are tried. Native Zone inheritance and
whether it is available to this capture session remain unresolved.

## Verification and next camera check

Host sessions cover Centre/Wide/Flexible-Spot entry on both legacy and modern write
paths, refusal of one advertised spelling, successful alternate selection, canonical
readback, current-row selection, modifier translation, retry after refusal and
entry-time area restoration. Test camera parameter reads now return independent
snapshots, so refused full writes cannot alter the fake camera before acceptance.
The existing capture/cache/display/focus/release suite remains required.

On A7 II, start in Centre and switch to Wide, then Centre and back to Wide. For Zone,
start in native Zone, launch this build, try the Zone entry once, then retain
`TEST0.TXT` and `TEST1.TXT`. The added early readings should locate the conversion
stage without changing camera startup or guessing new native mode values.
