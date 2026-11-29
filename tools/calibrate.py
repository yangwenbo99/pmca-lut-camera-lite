#!/usr/bin/env python3
"""Offline Classic 24-patch measurement and native-response calibration. GPL-3.0-only."""
import argparse
import base64
import csv
import hashlib
import html
import io
import json
from pathlib import Path

import cv2
import numpy as np
from PIL import Image, ImageCms, ImageOps

STYLE = "color-mode"
AXES = ("contrast", "saturation", "light-balance-for-white-balance", "color-compensation-for-white-balance")
STYLES = ("standard", "neutral", "vivid", "portrait", "landscape", "sunset")
EXTRA_STYLES = ("mono", "sepia", "clear", "deep", "light", "night", "red-leaves")
TONAL_STYLES = ("mono", "sepia")
FIXED = ("scene-mode", "iso-sensitivity", "whitebalance", "color-temperture-white-balance",
         "shutter-speed-nume", "shutter-speed-deno", "aperture", "focus-mode", "picture-size",
         "jpeg-quality", "color-space")
GRID_CORNERS = np.float32([[0, 0], [5, 0], [5, 3], [0, 3]])
CENTRES = np.float32([[x, y] for y in range(4) for x in range(6)])
# Central 36% of the centre-to-centre spacing: generous margins from patch borders.
INSET = np.float32([[-.18, -.18], [.18, -.18], [.18, .18], [-.18, .18]])
LIMITS = {"registration_correlation": .75, "motion_cell_fraction": .35,
          "edge_concentration_ratio": .55, "patch_spread_rgb": .08,
          "baseline_mae_rgb8": 3., "baseline_p95_rgb8": 6.,
          "validation_mae_rgb8": 4., "validation_p95_rgb8": 10.}
ENDPOINT_POLICY = ("Decoded channel values <=1 or >=254 are near-endpoint observations, not proof of "
                   "sensor clipping or bad exposure. Report channels with >1% such samples; retain all "
                   "patch means in response fitting and validation. Hidden pre-clipping values are unknown. "
                   "Neutral-scale, geometry, spread, gamut, repeatability and held-out checks still apply.")


def digest(path):
    value = hashlib.sha256()
    with Path(path).open("rb") as stream:
        for block in iter(lambda: stream.read(1024 * 1024), b""):
            value.update(block)
    return value.hexdigest()


def save_json(path, value):
    Path(path).write_text(json.dumps(value, indent=2, allow_nan=False) + "\n", encoding="utf-8")


def read_photo(path, declared="auto", settings=None):
    """Return oriented source pixels and their encoding; never depend on lens EXIF."""
    with Image.open(path) as source:
        if source.format not in ("JPEG", "MPO"):
            raise ValueError("Expected a JPEG photograph")
        # Sony JPEGs can contain an MPF-indexed preview. Measure the primary
        # full-resolution image, never an appended preview or another frame.
        source.seek(0)
        exif_space = source.getexif().get_ifd(34665).get(40961)
        icc = source.info.get("icc_profile")
        image = ImageOps.exif_transpose(source).convert("RGB")
        if icc:
            image = ImageCms.profileToProfile(image, ImageCms.ImageCmsProfile(io.BytesIO(icc)),
                                             ImageCms.createProfile("sRGB"), outputMode="RGB")
            space = "srgb"
        elif declared != "auto":
            space = declared
        else:
            native = (settings or {}).get("color-space")
            if native in ("standard", "expanded"):
                space = "srgb" if native == "standard" else "adobe-rgb"
            elif exif_space == 1:
                space = "srgb"
            else:
                raise ValueError("Unknown JPEG colour space; specify --input-space srgb or adobe-rgb")
        return np.array(image), space


def working_rgb(pixels, space):
    rgb = np.asarray(pixels, dtype=np.float32) / 255.
    if space == "adobe-rgb":
        # Adobe RGB (1998), D65, gamma 563/256 -> linear sRGB -> encoded sRGB.
        matrix = np.array([[1.39835574, -.39835574, 0.],
                           [0., 1., 0.], [0., -.04292899, 1.04292899]], np.float32)
        linear = (rgb ** (563 / 256)) @ matrix.T
        rgb = np.where(linear <= .0031308, 12.92 * linear,
                       1.055 * np.maximum(linear, 0.) ** (1 / 2.4) - .055)
    return rgb  # Preserve out-of-sRGB-gamut values for rejection, rather than silently clipping.


def preview(pixels):
    height, width = pixels.shape[:2]
    scale = min(1., 1200 / max(width, height))
    size = (round(width * scale), round(height * scale))
    return cv2.resize(pixels, size, interpolation=cv2.INTER_AREA), np.array(size) / [width, height]


def project(points, matrix):
    result = cv2.perspectiveTransform(np.asarray(points, np.float32).reshape(-1, 1, 2), matrix).reshape(-1, 2)
    if not np.isfinite(result).all():
        raise ValueError("Non-finite chart projection")
    return result


def chart_matrix(corners, shape):
    corners = np.asarray(corners, np.float32)
    if corners.shape != (4, 2) or not np.isfinite(corners).all():
        raise ValueError("Mark four corner-patch centres, TL/TR/BR/BL")
    if not cv2.isContourConvex(corners) or cv2.contourArea(corners, oriented=True) < 1000:
        raise ValueError("Chart points must form a clockwise, sufficiently large quadrilateral")
    height, width = shape[:2]
    if np.any(corners < 0) or np.any(corners >= [width, height]):
        raise ValueError("Chart points are outside the oriented image")
    return cv2.getPerspectiveTransform(GRID_CORNERS, corners)


def edges(image):
    grey = cv2.cvtColor(image, cv2.COLOR_RGB2GRAY).astype(np.float32) / 255.
    grey = cv2.GaussianBlur(grey, (5, 5), .8)
    result = cv2.magnitude(cv2.Sobel(grey, cv2.CV_32F, 1, 0), cv2.Sobel(grey, cv2.CV_32F, 0, 1))
    return result / max(float(np.percentile(result, 99)), .001)


def chart_mask(matrix, shape):
    polygon = project([[-.4, -.4], [5.4, -.4], [5.4, 3.4], [-.4, 3.4]], matrix)
    mask = np.zeros(shape[:2], np.uint8)
    cv2.fillConvexPoly(mask, np.round(polygon).astype(np.int32), 255)
    return mask


def register(reference, moving, corners, manual=None):
    """Small tripod-motion registration. Homography maps reference -> moving pixels."""
    if reference.shape != moving.shape:
        raise ValueError("Image dimensions changed")
    base = chart_matrix(corners, reference.shape)
    mask = chart_mask(base, reference.shape)
    ref_edges, next_edges = edges(reference), edges(moving)
    cell = np.median([np.linalg.norm(corners[1] - corners[0]) / 5,
                      np.linalg.norm(corners[3] - corners[0]) / 3])
    phase_response = None
    if manual is None:
        try:
            # The repeated patch grid can trap ECC at a one-cell false match. Establish
            # translation independently first and reject large/ambiguous motion.
            shift, phase_response = cv2.phaseCorrelate(ref_edges * (mask != 0), next_edges * (mask != 0))
            if phase_response < .15 or not np.isfinite(shift).all():
                raise ValueError("Ambiguous chart translation; manual corners required")
            if np.linalg.norm(shift) > LIMITS["motion_cell_fraction"] * cell:
                raise ValueError("Motion exceeds the small-tripod-shift limit; manual corners required")
            initial = np.eye(3, dtype=np.float32); initial[:2, 2] = shift
            _, warp = cv2.findTransformECC(ref_edges, next_edges, initial,
                                          cv2.MOTION_HOMOGRAPHY,
                                          (cv2.TERM_CRITERIA_COUNT | cv2.TERM_CRITERIA_EPS, 150, 1e-5), mask, 5)
        except cv2.error as error:
            raise ValueError("Automatic chart registration failed; inspect image or supply per-frame corners") from error
        found = project(corners, warp)
        if np.max(np.linalg.norm(found - corners, axis=1)) > LIMITS["motion_cell_fraction"] * cell:
            raise ValueError("Motion exceeds the small-tripod-shift limit; manual corners required")
    else:
        found = np.asarray(manual, np.float32)
        warp = chart_matrix(found, moving.shape) @ np.linalg.inv(base)
    chart_matrix(found, moving.shape)
    aligned = cv2.warpPerspective(next_edges, warp, (reference.shape[1], reference.shape[0]),
                                  flags=cv2.INTER_LINEAR | cv2.WARP_INVERSE_MAP)
    a, b = ref_edges[mask != 0], aligned[mask != 0]
    correlation = float(np.corrcoef(a, b)[0, 1]) if min(a.std(), b.std()) > 1e-6 else 0.
    concentration = lambda values: float(np.mean(values ** 2) / max(np.mean(values) ** 2, 1e-9))
    sharpness = concentration(b) / max(concentration(a), 1e-9)
    if not np.isfinite(correlation) or correlation < LIMITS["registration_correlation"]:
        raise ValueError(f"Chart edge agreement too low ({correlation:.3f})")
    if sharpness < LIMITS["edge_concentration_ratio"]:
        raise ValueError(f"Chart edges too diffuse versus reference ({sharpness:.3f}); possible blur")
    return found, {"method": "manual" if manual is not None else "edge-ECC-homography",
                   "correlation": correlation, "phase_response": phase_response, "edge_concentration_ratio": sharpness}


def measure(pixels, corners, space):
    matrix = chart_matrix(corners, pixels.shape)
    measurements, polygons = [], []
    height, width = pixels.shape[:2]
    for centre in CENTRES:
        polygon = project(centre + INSET, matrix)
        if np.any(polygon < 1) or np.any(polygon >= [width - 1, height - 1]):
            raise ValueError("A patch sampling region falls outside the image")
        left, top = np.floor(polygon.min(axis=0)).astype(int)
        right, bottom = np.ceil(polygon.max(axis=0)).astype(int) + 1
        mask = np.zeros((bottom - top, right - left), np.uint8)
        cv2.fillConvexPoly(mask, np.round(polygon - [left, top]).astype(np.int32), 255)
        raw = pixels[top:bottom, left:right][mask != 0]
        if len(raw) < 100:
            raise ValueError("Chart is too small: fewer than 100 source pixels in a patch centre")
        rgb = working_rgb(raw, space)
        ordered = np.sort(rgb, axis=0)
        trim = max(1, len(rgb) // 10)
        mean = ordered[trim:-trim].mean(axis=0)
        spread = np.percentile(rgb, 90, axis=0) - np.percentile(rgb, 10, axis=0)
        measurements.append({"rgb": mean.tolist(), "spread": spread.tolist(), "pixels": len(raw),
                             "source_spread": ((np.percentile(raw, 90, axis=0) - np.percentile(raw, 10, axis=0)) / 255.).tolist(),
                             "clipped_fraction": float(np.mean(np.any((raw <= 1) | (raw >= 254), axis=1))),
                             "low_clipped_fraction": np.mean(raw <= 1, axis=0).tolist(),
                             "high_clipped_fraction": np.mean(raw >= 254, axis=0).tolist(),
                             "out_of_gamut_fraction": float(np.mean(np.any((rgb < 0) | (rgb > 1), axis=1)))})
        polygons.append(polygon)
    return measurements, polygons


def baseline_orientation(patches, strict=True):
    neutral = np.array([p["rgb"] for p in patches[18:24]]) @ [.2126, .7152, .0722]
    steps = np.diff(neutral)
    valid = neutral[0] >= .5 and np.all(steps < -.02) if strict else (
        neutral[0] - neutral[-1] >= .2 and np.all(steps <= .01) and np.count_nonzero(steps < -.02) >= 3)
    if not valid:
        raise ValueError("Reference orientation/exposure check failed: bottom row must run white to black")


def parameters(text):
    return dict(item.split("=", 1) for item in text.split(";") if "=" in item)


def load_manifest(path):
    exposures, saved, metadata, filenames = {}, {}, {}, set()
    with Path(path).open(encoding="utf-8") as stream:
        for fields in csv.reader(stream, delimiter="\t"):
            if not fields:
                continue
            if fields[0] in ("initial", "identity", "plan", "format"):
                metadata[fields[0]] = fields[2]
            elif fields[0] == "expose":
                key = int(fields[2])
                if key in exposures:
                    raise ValueError(f"Duplicate exposure number {key}")
                exposures[key] = {"shot": key, "time_ms": int(fields[1]), "role": fields[3], "settings": parameters(fields[4])}
            elif fields[0] == "saved":
                key = int(fields[2])
                if key in saved:
                    raise ValueError(f"Duplicate saved measurement {key}")
                name = fields[3].replace("\\", "/").lower()
                if name in filenames:
                    raise ValueError("A JPEG filename is assigned to multiple exposures")
                filenames.add(name)
                saved[key] = (fields[3], int(fields[4]))
    if metadata.get("format") != "lutlite-native-calibration-1":
        raise ValueError("Unsupported calibration manifest format")
    shots = []
    for key, (file, size) in saved.items():
        if key not in exposures:
            raise ValueError(f"Saved measurement {key} has no exposure settings")
        shots.append(dict(exposures[key], file=file, bytes=size))
    if not shots:
        raise ValueError("Manifest has no confirmed saved measurements; use image-only analysis for a test JPEG")
    metadata["initial"] = parameters(metadata.get("initial", ""))
    return sorted(shots, key=lambda shot: shot["shot"]), metadata


def photo_index(root):
    root = Path(root).resolve()
    files = sorted(p for p in root.rglob("*") if p.suffix.lower() in (".jpg", ".jpeg") and p.is_file())
    index = {}
    for file in files:
        if not file.resolve().is_relative_to(root):
            raise ValueError(f"Photo symlink escapes input directory: {file}")
        index.setdefault(file.name.lower(), []).append(file)
    return root, index


def resolve_photo(root, index, name):
    normalized = name.replace("\\", "/")
    relative = normalized.split("/DCIM/", 1)[-1] if "/DCIM/" in normalized else normalized.removeprefix("DCIM/")
    for candidate in (root / "DCIM" / relative, root / relative):
        if candidate.resolve().is_relative_to(root) and candidate.is_file():
            return candidate
    matches = index.get(Path(normalized).name.lower(), [])
    if len(matches) != 1:
        raise ValueError(f"Expected one matching JPEG for {name}; found {len(matches)}")
    return matches[0]


def errors(predicted, observed):
    difference = np.abs(np.array(predicted) - np.array(observed)) * 255
    return {"mae_rgb8": float(difference.mean()), "p95_rgb8": float(np.percentile(difference, 95)),
            "max_rgb8": float(difference.max())}


def repeatability(frames):
    baseline = [f for f in frames if f.get("accepted") and f["role"] == "baseline"]
    if not baseline:
        return []
    values = [np.array([p["rgb"] for p in f["patches"]]) for f in baseline]
    centre = np.median(values, axis=0)
    return [{"shot": frame["shot"], **errors(centre, value)} for frame, value in zip(baseline, values)]


def signature(settings):
    return (settings[STYLE],) + tuple(0 if key == "saturation" and settings[STYLE] in TONAL_STYLES
                                    else int(settings[key]) for key in AXES)


def interpolate(table, value):
    keys = sorted(map(int, table))
    if value < keys[0] or value > keys[-1]:
        raise ValueError("Cannot extrapolate beyond measured settings")
    low, high = max(k for k in keys if k <= value), min(k for k in keys if k >= value)
    if low == high:
        return np.array(table[str(low)])
    fraction = (value - low) / (high - low)
    return np.array(table[str(low)]) * (1 - fraction) + np.array(table[str(high)]) * fraction


def predict(profile, style, contrast, saturation, ab, gm):
    """Measured per-patch additive model. Validation, not assumption, determines its adequacy."""
    response = profile["styles"][style]
    base, centre = np.array(profile["baseline"]), np.array(response["centre"])
    value = interpolate(response["contrast"], contrast) + interpolate(response["saturation"], saturation) - centre
    wb = response if style in TONAL_STYLES else profile
    reference = centre if style in TONAL_STYLES else base
    value += interpolate(wb["wb_ab"], ab) + interpolate(wb["wb_gm"], gm) - 2 * reference
    return np.clip(value, 0, 1)


def make_profile(frames, metadata):
    full = "design=full-1" in metadata.get("plan", "").split()
    profile = {"schema": "lutlite-chart-response-2" if full else "lutlite-chart-response-1", "status": "incomplete", "colour_space": "sRGB",
               "scope": "24 measured patch colours at this exposure/WB/illuminant; not a universal 3D colour model",
               "model": "piecewise-linear single-axis responses; additive combinations in encoded sRGB",
               "limits": LIMITS, "camera": metadata.get("identity"), "initial": metadata.get("initial", {}),
               "styles": {}, "wb_ab": {}, "wb_gm": {}, "issues": [], "validation": []}
    profile["endpoint_policy"] = ENDPOINT_POLICY
    profile["endpoint_observations"] = [{"shot": f["shot"], "accepted": f["accepted"],
                                         "channels": f["endpoint_channels"]}
                                        for f in frames if f.get("endpoint_channels")]
    if any(not frame.get("accepted") for frame in frames):
        profile["issues"].append("Some measurements were rejected; inspect the report before using this run")
    usable = [f for f in frames if f.get("accepted") and f.get("settings")]
    baseline = [f for f in usable if f["role"] == "baseline" and signature(f["settings"]) == ("standard", 0, 0, 0, 0)]
    if len(baseline) < 3:
        profile["issues"].append("At least three accepted Standard/zero-offset baseline frames are required")
    if not baseline:
        return profile
    if usable[0]["role"] != "baseline" or usable[-1]["role"] != "baseline":
        profile["issues"].append("Baseline captures must bracket the measured settings at both ends of the run")
    observed = lambda frame: np.array([patch["rgb"] for patch in frame["patches"]])
    base = np.median([observed(f) for f in baseline], axis=0)
    profile["baseline"] = base.tolist()
    profile["baseline_repeatability"] = repeatability(baseline)
    if any(v["mae_rgb8"] > LIMITS["baseline_mae_rgb8"] or v["p95_rgb8"] > LIMITS["baseline_p95_rgb8"] for v in profile["baseline_repeatability"]):
        profile["issues"].append("Repeated baselines are unstable; inspect illumination, glare and alignment")
    # Never train on validation frames, including when the same setting occurs elsewhere.
    training = {}
    for frame in usable:
        if frame["role"] != "validation":
            training.setdefault(signature(frame["settings"]), []).append(observed(frame))
    training = {key: np.median(value, axis=0).tolist() for key, value in training.items()}
    training[("standard", 0, 0, 0, 0)] = base.tolist()
    advertised = metadata.get("initial", {}).get("color-mode-values", "").split(",")
    styles = [s for s in (STYLES + EXTRA_STYLES if full else STYLES) if s in advertised] or sorted({key[0] for key in training})
    missing = []
    for style in styles:
        centre = training.get((style, 0, 0, 0, 0))
        if centre is None:
            missing.append(f"{style}: centre")
            continue
        response = {"centre": centre, "contrast": {}, "saturation": {}}
        tonal = full and style in TONAL_STYLES
        axes = [("contrast", 0, range(-3, 4)), ("saturation", 1, (0,) if tonal else range(-3, 4))]
        if full:
            response.update(saturation_active=not tonal, wb_source="style_measured" if tonal else "standard")
        if tonal:
            axes += [("wb_ab", 2, range(-7, 8)), ("wb_gm", 3, range(-7, 8))]
        for name, axis, levels in axes:
            response[name] = {}
            for value in levels:
                offsets = [0, 0, 0, 0]; offsets[axis] = value
                measured = training.get((style, *offsets))
                if measured is None:
                    missing.append(f"{style}: {name}={value}")
                else:
                    response[name][str(value)] = measured
        profile["styles"][style] = response
    for name, axis in (("wb_ab", 2), ("wb_gm", 3)):
        for value in range(-7, 8):
            offsets = [0, 0, 0, 0]; offsets[axis] = value
            measured = training.get(("standard", *offsets))
            if measured is None:
                missing.append(f"{name}={value}")
            else:
                profile[name][str(value)] = measured
    if missing:
        profile["issues"].append("Missing single-axis measurements")
        profile["missing"] = missing
        return profile
    # Readback is not proof that a native development path honours each control.
    noise = max(v["mae_rgb8"] for v in profile["baseline_repeatability"])
    response_floor = max(1., 2 * noise)
    response_checks = {}
    for style, response in profile["styles"].items():
        for axis in ("contrast", "saturation"):
            if len(response[axis]) == 1:
                continue
            response_checks[f"{style}/{axis}"] = max(errors(response["centre"], response[axis][str(v)])["mae_rgb8"] for v in (-3, 3))
    for axis in ("wb_ab", "wb_gm"):
        response_checks[axis] = max(errors(base, profile[axis][str(v)])["mae_rgb8"] for v in (-7, 7))
    profile["axis_response_rgb8"] = response_checks
    profile["response_noise_floor_rgb8"] = response_floor
    for name, value in response_checks.items():
        if value <= response_floor:
            profile["issues"].append(f"No reliable measured response above baseline noise: {name}")
    expected = {(s, c, t, 0, 0) for s in styles if not full or s in STYLES for c in (-2, 2) for t in (-2, 2)}
    if full:
        for style in styles:
            if style in EXTRA_STYLES:
                expected |= supplement_validation(style)
    expected |= {("standard", 0, 0, a, g) for a in (-4, 4) for g in (-4, 4)}
    expected |= {("standard", -1 if i & 1 == 0 else 1, -2 if i & 2 == 0 else 2,
                  -3 if i & 4 == 0 else 3, 3 if i & 1 == 0 else -3) for i in range(8)}
    seen = set()
    for frame in usable:
        if frame["role"] != "validation":
            continue
        key = signature(frame["settings"])
        if key not in expected:
            profile["issues"].append(f"Unexpected validation combination at shot {frame['shot']}")
            continue
        result = errors(predict(profile, *key), observed(frame))
        profile["validation"].append({"shot": frame["shot"], "setting": key, **result})
        seen.add(key)
    if expected - seen:
        profile["issues"].append("Missing held-out setting combinations")
        profile["missing_validation"] = sorted(expected - seen)
    if any(v["mae_rgb8"] > LIMITS["validation_mae_rgb8"] or v["p95_rgb8"] > LIMITS["validation_p95_rgb8"] for v in profile["validation"]):
        profile["issues"].append("Additive response model fails held-out validation; collect/revise interaction model before use")
    if not profile["issues"]:
        profile["status"] = "validated_on_chart"
    elif not (expected - seen):
        profile["status"] = "rejected"
    return profile


def supplement_validation(style):
    tonal = style in TONAL_STYLES
    expected = ({(style, 0, 0, a, g) for a in (-4, 4) for g in (-4, 4)} if tonal else
                {(style, c, s, 0, 0) for c in (-2, 2) for s in (-2, 2)})
    expected |= {(style, -2 if i & 1 == 0 else 2, 0 if tonal else (-2 if i & 2 == 0 else 2),
                  -3 if i & 2 == 0 else 3, 3 if i & 1 == 0 else -3) for i in range(4)}
    return expected


def predict_supplement(profile, base, style, contrast, saturation, ab, gm):
    response = profile["styles"][style]
    centre = np.array(response["centre"])
    value = interpolate(response["contrast"], contrast) + interpolate(response["saturation"], saturation) - centre
    wb = response if style in TONAL_STYLES else base
    reference = centre if style in TONAL_STYLES else np.array(base["baseline"])
    value += interpolate(wb["wb_ab"], ab) + interpolate(wb["wb_gm"], gm) - 2 * reference
    return np.clip(value, 0, 1)


def make_supplement(frames, metadata, base):
    """Review a separate capture against its source run; never silently merge datasets."""
    if base.get("schema") != "lutlite-chart-response-1" or base.get("status") != "validated_on_chart" or base.get("issues") or base.get("colour_space") != "sRGB":
        raise ValueError("Supplement requires a validated sRGB base profile with no issues")
    profile = {"schema": "lutlite-style-supplement-1", "status": "incomplete", "colour_space": "sRGB",
               "scope": "Supplementary chart response; review before merging/exporting for the app",
               "camera": metadata.get("identity"), "initial": metadata.get("initial", {}),
               "base_profile_sha256": metadata.get("base_profile_sha256"), "limits": LIMITS,
               "styles": {}, "issues": [], "validation": [], "endpoint_policy": ENDPOINT_POLICY}
    issues = profile["issues"]
    if not profile["camera"] or profile["camera"] != base.get("camera"):
        issues.append("Camera/firmware identity differs from the base profile")
    for key in FIXED:
        if base.get("initial", {}).get(key) != profile["initial"].get(key):
            issues.append(f"Capture setup differs from base profile: {key}")
    if any(not f.get("accepted") for f in frames):
        issues.append("Some measurements were rejected; inspect the report before using this run")
    usable = [f for f in frames if f.get("accepted") and f.get("settings")]
    baselines = [f for f in usable if f["role"] == "baseline" and signature(f["settings"]) == ("standard", 0, 0, 0, 0)]
    if len(baselines) < 3:
        issues.append("At least three accepted Standard/zero-offset baseline frames are required")
        return profile
    if usable[0]["role"] != "baseline" or usable[-1]["role"] != "baseline":
        issues.append("Baseline captures must bracket the measured settings at both ends of the run")
    observed = lambda f: np.array([p["rgb"] for p in f["patches"]])
    profile["baseline"] = np.median([observed(f) for f in baselines], axis=0).tolist()
    profile["baseline_repeatability"] = repeatability(baselines)
    profile["baseline_bridge"] = [{"shot": f["shot"], **errors(base["baseline"], observed(f))} for f in baselines]
    for name in ("baseline_repeatability", "baseline_bridge"):
        if any(v["mae_rgb8"] > LIMITS["baseline_mae_rgb8"] or v["p95_rgb8"] > LIMITS["baseline_p95_rgb8"] for v in profile[name]):
            issues.append("Repeated baselines are unstable" if name == "baseline_repeatability" else
                          "Standard references differ from the base run; do not merge across changed lighting/setup")
    training = {}
    for f in usable:
        if f["role"] != "validation":
            training.setdefault(signature(f["settings"]), []).append(observed(f))
    training = {k: np.median(v, axis=0).tolist() for k, v in training.items()}
    advertised = profile["initial"].get("color-mode-values", "").split(",")
    styles = [s for s in EXTRA_STYLES if s in advertised]
    if not styles:
        issues.append("No additional styles advertised")
        return profile
    missing = []
    for style in styles:
        centre = training.get((style, 0, 0, 0, 0))
        if centre is None:
            missing.append(f"{style}: centre")
            continue
        response = {"centre": centre, "contrast": {}, "saturation": {},
                    "saturation_active": style not in TONAL_STYLES,
                    "wb_source": "style_measured" if style in TONAL_STYLES else "base_standard"}
        axes = [("contrast", 0, range(-3, 4)), ("saturation", 1, (0,) if style in TONAL_STYLES else range(-3, 4))]
        if style in TONAL_STYLES:
            axes += [("wb_ab", 2, range(-7, 8)), ("wb_gm", 3, range(-7, 8))]
        for name, axis, levels in axes:
            response[name] = {}
            for level in levels:
                offsets = [0, 0, 0, 0]; offsets[axis] = level
                measured = training.get((style, *offsets))
                if measured is None:
                    missing.append(f"{style}: {name}={level}")
                else:
                    response[name][str(level)] = measured
        profile["styles"][style] = response
    if missing:
        issues.append("Missing supplementary single-axis measurements")
        profile["missing"] = missing
        return profile
    floor = max(1., 2 * max(v["mae_rgb8"] for v in profile["baseline_repeatability"]))
    profile["response_noise_floor_rgb8"] = floor
    profile["axis_response_rgb8"] = {}
    for style, response in profile["styles"].items():
        for name in ("contrast", "saturation", "wb_ab", "wb_gm"):
            if name not in response or len(response[name]) == 1:
                continue
            extent = 7 if name.startswith("wb_") else 3
            value = max(errors(response["centre"], response[name][str(level)])["mae_rgb8"] for level in (-extent, extent))
            profile["axis_response_rgb8"][f"{style}/{name}"] = value
            # Tonal WB may legitimately have no effect; keep its measured response.
            if name in ("contrast", "saturation") and value <= floor:
                issues.append(f"No reliable measured response above baseline noise: {style}/{name}")
    expected = set().union(*(supplement_validation(style) for style in styles)); seen = set()
    for f in usable:
        if f["role"] != "validation":
            continue
        key = signature(f["settings"])
        if key not in expected:
            issues.append(f"Unexpected validation combination at shot {f['shot']}")
            continue
        profile["validation"].append({"shot": f["shot"], "setting": key, **errors(predict_supplement(profile, base, *key), observed(f))})
        seen.add(key)
    if expected - seen:
        issues.append("Missing held-out setting combinations")
        profile["missing_validation"] = sorted(expected - seen)
    if any(v["mae_rgb8"] > LIMITS["validation_mae_rgb8"] or v["p95_rgb8"] > LIMITS["validation_p95_rgb8"] for v in profile["validation"]):
        issues.append("Supplementary model fails held-out validation")
    profile["status"] = "validated_supplement_on_chart" if not issues else "incomplete" if expected - seen else "rejected"
    return profile


def prepare(args):
    output = Path(args.output); output.mkdir(parents=True, exist_ok=False)
    with Image.open(args.reference) as source:
        image = ImageOps.exif_transpose(source).convert("RGB")
        width, height = image.size
        image.thumbnail((1200, 1200)); data = io.BytesIO(); image.save(data, "JPEG", quality=95)
    payload = {"schema": "lutlite-classic24-chart-1", "reference": Path(args.reference).name,
               "reference_sha256": digest(args.reference), "image_size": [width, height], "corners": [],
               "baselines": [Path(args.reference).name]}
    template = Path(__file__).with_name("calibration_chart.html").read_text(encoding="utf-8")
    template = template.replace("__IMAGE__", base64.b64encode(data.getvalue()).decode("ascii"))
    template = template.replace("__CONFIG__", json.dumps(payload).replace("<", "\\u003c"))
    (output / "chart.html").write_text(template, encoding="utf-8")
    print(f"Open {output / 'chart.html'} in a browser; mark four corner-patch centres and download chart.json")


def analyze(args):
    config = json.loads(Path(args.chart).read_text(encoding="utf-8"))
    if config.get("schema") != "lutlite-classic24-chart-1":
        raise ValueError("Unsupported chart annotation schema")
    root, index = photo_index(args.photos)
    reference_path = resolve_photo(root, index, config["reference"])
    if digest(reference_path) != config["reference_sha256"]:
        raise ValueError("Reference JPEG changed since annotation")
    if args.manifest:
        shots, metadata = load_manifest(args.manifest)
        metadata["manifest_sha256"] = digest(args.manifest)
    else:
        files = [reference_path] + [p for paths in index.values() for p in paths if p != reference_path]
        baselines = {resolve_photo(root, index, name) for name in config.get("baselines", [config["reference"]])}
        shots = [{"shot": i + 1, "file": str(p.relative_to(root)), "role": "baseline" if p in baselines else "test", "settings": {}}
                 for i, p in enumerate(files)]
        metadata = {"mode": "image-only registration/measurement trial"}
    metadata["analysis_sha256"] = digest(__file__)
    supplement = "design=supplement-1" in metadata.get("plan", "")
    base = None
    if supplement:
        if not getattr(args, "base_profile", None):
            raise ValueError("Additional-style run requires --base-profile (use config/A7II.json for RUN0002)")
        base = json.loads(Path(args.base_profile).read_text(encoding="utf-8"))
        metadata["base_profile_sha256"] = digest(args.base_profile)
    elif getattr(args, "base_profile", None):
        raise ValueError("--base-profile is only for a design=supplement-1 manifest")
    metadata["opencv_version"], metadata["numpy_version"] = cv2.__version__, np.__version__
    initial = metadata.get("initial", {})
    pixels, space = read_photo(reference_path, args.input_space, initial)
    if [pixels.shape[1], pixels.shape[0]] != config["image_size"]:
        raise ValueError("Reference image dimensions changed")
    corners = np.asarray(config["corners"], np.float32)
    reference_patches, _ = measure(pixels, corners, space)
    baseline_orientation(reference_patches)
    reference, scale = preview(pixels); del pixels
    preview_corners = corners * scale
    output = Path(args.output); output.mkdir(parents=True, exist_ok=False)
    overlays = output / "overlays"; overlays.mkdir()
    frames = []
    for shot in shots:
        frame = dict(shot, accepted=False); frames.append(frame)
        small, polygons, moving_scale = None, [], None
        try:
            path = resolve_photo(root, index, shot["file"])
            frame["source_sha256"] = digest(path)
            if shot.get("bytes") is not None and path.stat().st_size != shot["bytes"]:
                raise ValueError("JPEG length differs from saved manifest")
            settings = shot["settings"]
            if args.manifest:
                signature(settings)
                for key in FIXED:
                    if key in initial and settings.get(key) != initial[key]:
                        raise ValueError(f"Fixed capture setting changed: {key}")
            pixels, encoding = read_photo(path, args.input_space, settings or initial)
            if [pixels.shape[1], pixels.shape[0]] != config["image_size"]:
                raise ValueError("Image dimensions differ from reference")
            small, moving_scale = preview(pixels)
            manual = config.get("frames", {}).get(path.name)
            if path == reference_path:
                found, registration = preview_corners, {"method": "reference", "correlation": 1., "edge_concentration_ratio": 1.}
            else:
                found, registration = register(reference, small, preview_corners,
                                                np.asarray(manual, np.float32) * moving_scale if manual is not None else None)
            frame["registration"] = registration
            frame["corners"] = (found / moving_scale).tolist()
            patches, polygons = measure(pixels, found / moving_scale, encoding)
            frame["patches"], frame["source_encoding"] = patches, encoding
            frame["endpoint_channels"] = [
                {"patch": number, "channel": channel, "low_fraction": low, "high_fraction": high}
                for number, patch in enumerate(patches, 1)
                for channel, low, high in zip("RGB", patch["low_clipped_fraction"], patch["high_clipped_fraction"])
                if max(low, high) > .01]
            failures = []
            baseline_orientation(patches, strict=shot["role"] == "baseline")
            if any(max(p["spread"]) > LIMITS["patch_spread_rgb"] for p in patches):
                failures.append("High working-sRGB patch spread: inspect source_spread and gamut; conversion can amplify variation")
            if any(p["out_of_gamut_fraction"] > .01 for p in patches):
                failures.append("Patch samples fall outside sRGB; use an sRGB capture for this model")
            if failures:
                raise ValueError("; ".join(failures))
            frame["accepted"] = True
        except (ValueError, OSError, KeyError, cv2.error) as error:
            frame["error"] = str(error)
        if small is not None:
            for number, polygon in enumerate(polygons, 1):
                points = np.round(polygon * moving_scale).astype(np.int32)
                cv2.polylines(small, [points], True, (0, 255, 0), 1)
                cv2.putText(small, str(number), tuple(points[0]), cv2.FONT_HERSHEY_SIMPLEX, .4, (255, 255, 255), 1)
            filename = f"{shot['shot']:04d}.jpg"
            Image.fromarray(small).save(overlays / filename, quality=90)
            frame["overlay"] = "overlays/" + filename
        print(f"{shot['shot']:03d} {'OK' if frame['accepted'] else 'REJECT'} {Path(shot['file']).name} {frame.get('error', '')}")
    profile = make_supplement(frames, metadata, base) if supplement else make_profile(frames, metadata)
    profile["provenance"] = metadata
    profile["sources"] = [{"shot": f["shot"], "sha256": f.get("source_sha256"), "accepted": f["accepted"]} for f in frames]
    report = {"schema": "lutlite-chart-measurements-1", "metadata": metadata, "limits": LIMITS,
              "endpoint_policy": ENDPOINT_POLICY,
              "chart": config, "frames": frames, "baseline_repeatability": repeatability(frames), "profile_status": profile["status"]}
    save_json(output / "measurements.json", report); save_json(output / "profile.json", profile)
    with (output / "patches.csv").open("w", newline="", encoding="utf-8") as stream:
        writer = csv.writer(stream); writer.writerow(["shot", "file", "role", "accepted", STYLE, *AXES, "patch", "r_srgb", "g_srgb", "b_srgb", "spread_max", "source_spread_max", "clipped_fraction", "out_of_gamut_fraction",
                                                     "low_r_fraction", "low_g_fraction", "low_b_fraction", "high_r_fraction", "high_g_fraction", "high_b_fraction"])
        for frame in frames:
            for number, patch in enumerate(frame.get("patches", []), 1):
                writer.writerow([frame["shot"], frame["file"], frame["role"], frame["accepted"],
                                 *(frame["settings"].get(key, "") for key in (STYLE, *AXES)), number, *patch["rgb"], max(patch["spread"]), max(patch["source_spread"]), patch["clipped_fraction"], patch["out_of_gamut_fraction"],
                                 *patch["low_clipped_fraction"], *patch["high_clipped_fraction"]])
    rows = []
    for frame in frames:
        picture = f'<a href="{frame["overlay"]}"><img width="600" loading="lazy" src="{frame["overlay"]}"></a>' if "overlay" in frame else "Registration failed before sampling"
        endpoints = "".join(f'<tr><td>{v["patch"]}</td><td>{v["channel"]}</td><td>{v["low_fraction"]:.1%}</td><td>{v["high_fraction"]:.1%}</td></tr>'
                            for v in frame.get("endpoint_channels", []))
        diagnostics = ('<h3>Near-endpoint channels (informational)</h3><table><tr><th>Patch</th><th>Channel</th>'
                       '<th>At 0/1</th><th>At 254/255</th></tr>' + endpoints + '</table>') if endpoints else ""
        rows.append(f'<h2>{frame["shot"]}: {html.escape(Path(frame["file"]).name)} — {"OK" if frame["accepted"] else "REJECT"}</h2><p>{html.escape(frame.get("error", ""))}</p>{diagnostics}{picture}')
    (output / "report.html").write_text('<!doctype html><meta charset="utf-8"><title>Calibration analysis</title>'
        '<h1>Classic 24-patch analysis</h1><p>Review every overlay. Green polygons must lie inside the intended patches.</p>'
        f'<p>{html.escape(ENDPOINT_POLICY)}</p>'
        f'<p>Profile: {profile["status"]}. Real-camera validation is required.</p><pre>{html.escape(json.dumps(profile["issues"], indent=2))}</pre>'
        f'<h2>Baseline repeatability (8-bit RGB units)</h2><pre>{html.escape(json.dumps(report["baseline_repeatability"], indent=2))}</pre>'
        + (f'<h2>Cross-run Standard reference agreement</h2><pre>{html.escape(json.dumps(profile["baseline_bridge"], indent=2))}</pre>' if "baseline_bridge" in profile else "")
        + "\n".join(rows), encoding="utf-8")
    print(f"Report: {output / 'report.html'}; profile: {profile['status']}")
    return report, profile


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)
    setup = commands.add_parser("prepare", help="Create an offline browser chart-annotation page")
    setup.add_argument("reference"); setup.add_argument("--output", required=True)
    run = commands.add_parser("analyze", help="Register, measure and validate a photo set")
    run.add_argument("--chart", required=True); run.add_argument("--photos", required=True)
    run.add_argument("--manifest", help="SHOTS.TSV; omit for a small image-only trial")
    run.add_argument("--base-profile", help="Validated earlier profile for an additional-style capture")
    run.add_argument("--input-space", choices=("auto", "srgb", "adobe-rgb"), default="auto")
    run.add_argument("--output", required=True)
    args = parser.parse_args()
    try:
        if args.command == "prepare":
            prepare(args)
        else:
            analyze(args)
    except (ValueError, OSError, KeyError) as error:
        parser.exit(2, f"Calibration error: {error}\n")


if __name__ == "__main__":
    main()
