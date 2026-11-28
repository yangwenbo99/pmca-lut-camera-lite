# 5R Fn fallback — 0.1.28-fn2

VersionCode **29**. The owner reports an empty two-row Fn menu on NEX-5R in
0.1.26. Its native menu has one row with six assignments. Camera validation of
this correction is pending.

## Findings

The old reader treated any nonempty array of at most 64 integers as a native
layout. Arrays containing only UNKNOWN (1024), NONE (1025), zeroes, or unrecognized
function codes therefore displayed empty cells instead of using the fallback.

Public [CustomLauncherFunction declarations](https://github.com/ma1co/OpenMemories-Framework/blob/master/stubs/src/main/jasmin/com/sony/scalar/sysutil/didep/Settings%24CustomLauncherFunction.j)
are marked “added in V3”. The older camera's encoding may differ; the available
`external/5r/TEST0.TXT` predates the Fn build, so its actual returned array is not
yet established. No alternative legacy Fn-array API was found in the inspected
public Settings declarations. Shooting-key/custom-button function codes are a
different namespace and are not guessed as substitutes.

The 5R's six-function native menu is documented in the
[NEX-5R preview](https://www.dpreview.com/reviews/sony-alpha-nex-5r/3).
An app-drawn two-row grid alone does not indicate whether the native API worked.

## Correction

- Use the native layout only when at least one returned code has a known label.
  Mixed layouts retain unknown/empty positions and disabled known entries.
  A layout consisting of known but unimplemented functions remains labelled and
  disabled, as requested.
- Null, empty, failed, or wholly unrecognized/unassigned arrays use the populated
  two-row app fallback. Supported Focus mode, Focus area, ISO, WB, metering and
  flash/exposure controls remain accessible according to camera capabilities.
- A valid native layout with six or fewer slots displays one row. Left/right or
  rotary moves through it; vertical keys leave selection unchanged. Larger native
  layouts and the app fallback use two rows.
- `fn_slots fallback reported=[...] slots=[...]` records the rejected raw codes
  as well as the fallback, so a subsequent 5R log can establish its encoding.

Regression tests cover absent APIs, zero-filled/UNKNOWN/NONE/legacy-looking arrays,
mixed and known-disabled native layouts, six-slot navigation, and opening/changing
ISO from the actual fallback grid on both legacy and modern session fixtures.
The release includes the 0.1.27 focus corrections.

On 5R, Fn should now show **App layout** with populated entries if the native
assignments are unusable. Please retain the new `fn_slots` log line if exact native
assignment support is still desired.
