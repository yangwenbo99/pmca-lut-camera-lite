#!/usr/bin/env python3
"""Export a validated legacy response or a fitted test candidate to CAMERA.CAL."""
import argparse
import hashlib
import json
import math
from pathlib import Path
import struct


def export(source, destination):
    source, destination = Path(source), Path(destination)
    raw = source.read_bytes(); profile = json.loads(raw)
    fitted = profile.get("schema") == "lutlite-fitted-response-1"
    if fitted:
        if profile.get("status") != "candidate":
            raise ValueError("Expected fitted candidate status")
        axes = ("contrast", "saturation", "light-balance-for-white-balance", "color-compensation-for-white-balance")
        pairs = [[axes[a], axes[b]] for a, b in ((0, 1), (0, 2), (0, 3), (1, 2), (1, 3), (2, 3))]
        if profile.get("feature_pairs") != pairs or profile.get("feature_scales") != [3, 3, 7, 7]:
            raise ValueError("Unsupported interaction features/scales")
        response = profile["axis_model"]
        if set(response["styles"]) != set(profile["styles"]):
            raise ValueError("Fitted and axis style sets differ")
    else:
        response = profile
    if not fitted and (profile.get("schema") != "lutlite-chart-response-1" or profile.get("status") != "validated_on_chart" or profile.get("issues")):
        raise ValueError("Export requires a validated_on_chart profile with no issues")
    if profile.get("colour_space") != "sRGB" or response.get("colour_space") != "sRGB":
        raise ValueError("Expected encoded sRGB measurements")
    styles = response["styles"]
    if not 1 <= len(styles) <= 13 or "standard" not in styles:
        raise ValueError("Expected Standard and at most 13 styles")
    data = bytearray(b"LTCAL002" if fitted else b"LTCAL001")

    def text(value):
        encoded = str(value).encode("ascii")
        if len(encoded) > 2048:
            raise ValueError("Calibration metadata too long")
        data.extend(struct.pack(">H", len(encoded))); data.extend(encoded)

    def patches(value, signed=False):
        if len(value) != 24 or any(len(row) != 3 for row in value):
            raise ValueError("Expected 24 RGB patches")
        for row in value:
            for v in row:
                if not isinstance(v, (int, float)) or not math.isfinite(v) or (not signed and not 0 <= v <= 1):
                    raise ValueError("Invalid sRGB patch value")
                data.extend(struct.pack(">f", v))

    text(hashlib.sha256(raw).hexdigest()); text(profile.get("camera", "Unknown camera"))
    text("candidate_for_camera_test" if fitted else profile.get("review", {}).get("status", "validated_on_chart"))
    patches(response["baseline"]); data.extend(struct.pack(">i", len(styles)))
    for name, style in styles.items():
        if not name or any(c not in "abcdefghijklmnopqrstuvwxyz-" for c in name):
            raise ValueError("Invalid style name")
        text(name)
        active = style.get("saturation_active", True) if fitted else True
        if type(active) is not bool:
            raise ValueError("Invalid saturation-active flag")
        if fitted:
            data.append(int(active))
        patches(style["centre"])
        for axis in ("contrast", "saturation"):
            for level in ((0,) if axis == "saturation" and not active else range(-3, 4)):
                patches(style[axis][str(level)])
        if fitted:
            tonal = name in ("mono", "sepia")
            if style.get("wb_source", "standard") != ("style_measured" if tonal else "standard"):
                raise ValueError("WB source differs from the fitted prediction model")
            patches(style["centre"] if tonal else response["baseline"])
            wb = style if tonal else response
            for axis in ("wb_ab", "wb_gm"):
                for level in range(-7, 8): patches(wb[axis][str(level)])
            model = profile["styles"][name]
            if model["method"] not in ("additive", "pairwise_ridge") or len(model["coefficients"]) != 6:
                raise ValueError("Invalid per-style interaction model")
            interactions = model["method"] == "pairwise_ridge"
            data.append(int(interactions))
            for weights in model["coefficients"]:
                if interactions:
                    patches(weights, signed=True)
                elif len(weights) != 24 or any(len(row) != 3 or any(v != 0 for v in row) for row in weights):
                    raise ValueError("Additive model has nonzero/invalid interactions")
    if not fitted:
        for axis in ("wb_ab", "wb_gm"):
            for level in range(-7, 8): patches(response[axis][str(level)])
    with destination.open("xb") as stream:
        stream.write(data)
    return len(data)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("profile"); parser.add_argument("output", help="New output file, normally CAMERA.CAL")
    args = parser.parse_args()
    try:
        size = export(args.profile, args.output)
    except (ValueError, OSError, KeyError, TypeError, OverflowError) as error:
        parser.exit(2, f"Calibration export failed: {error}\n")
    print(f"Wrote {args.output}: {size} bytes. Copy to SD LUTLITE/CONFIG/CAMERA.CAL and reopen the app.")


if __name__ == "__main__":
    main()
