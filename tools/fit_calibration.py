#!/usr/bin/env python3
"""Fit reusable chart-response candidates from calibrate.py measurements. GPL-3.0-only."""
import argparse
import copy
import json
from pathlib import Path

import numpy as np

try:
    from . import calibrate as cal
except ImportError:
    import calibrate as cal


PAIRS = ((0, 1), (0, 2), (0, 3), (1, 2), (1, 3), (2, 3))
SCALES = np.array([3., 3., 7., 7.])
RIDGE = .1


def rgb(frame):
    value = np.asarray([p["rgb"] for p in frame["patches"]], dtype=float)
    if value.shape != (24, 3) or not np.isfinite(value).all() or np.any((value < 0) | (value > 1)):
        raise ValueError(f"Invalid patch measurements at shot {frame['shot']}")
    return value


def estimate_cross_checks(frames, target, source_keys, weights):
    """Indirect check: hide measured equivalent endpoints, never use validation donors."""
    training = {}
    for frame in frames:
        if frame.get("accepted") and not frame.get("synthetic") and frame["role"] != "validation":
            training.setdefault(cal.signature(frame["settings"]), []).append(frame)
    candidates = [("other_style_same_endpoint", (style, *target[1:]),
                   [(style, *key[1:]) for key in source_keys])
                  for style in sorted({key[0] for key in training}) if style != target[0]]
    candidates.append(("same_style_mirrored_endpoint", (target[0], *[-v for v in target[1:]]),
                       [(key[0], *[-v for v in key[1:]]) for key in source_keys]))
    checks = []
    for kind, setting, sources in candidates:
        if not all(key in training for key in [setting, *sources]):
            continue
        values = [np.median([rgb(f) for f in training[key]], axis=0) for key in sources]
        prediction = np.clip(weights[0] * values[0] + weights[1] * values[1], 0, 1)
        checks.append({"kind": kind, "setting": setting,
                       "target_shots": [f["shot"] for f in training[setting]],
                       "source_shots": [[f["shot"] for f in training[key]] for key in sources],
                       **cal.errors(prediction, np.median([rgb(f) for f in training[setting]], axis=0))})
    return checks


def review_frames(measurements, review):
    """Explicit, auditable decisions; never modify the original measurements."""
    frames = copy.deepcopy(measurements["frames"])
    by_shot = {f["shot"]: f for f in frames}
    if len(by_shot) != len(frames):
        raise ValueError("Duplicate shot numbers")
    audit = {"excluded": [], "baselines": [], "estimates": []}
    if not review:
        return frames, audit
    if review.get("schema") != "lutlite-calibration-review-1":
        raise ValueError("Unsupported review schema")
    if set(review) - {"schema", "measurements_sha256", "exclude", "baselines", "estimates"}:
        raise ValueError("Unknown review option")

    def record(entry):
        if not entry.get("reason", "").strip():
            raise ValueError("Every review decision needs a reason")
        frame = by_shot.get(entry["shot"])
        if frame is None:
            raise ValueError(f"Unknown review shot {entry['shot']}")
        return frame, {**entry, "file": frame.get("file"), "source_sha256": frame.get("source_sha256")}

    used = set()
    for action in audit:
        entries = review.get({"excluded": "exclude", "baselines": "baselines", "estimates": "estimates"}[action], [])
        for entry in entries:
            if entry["shot"] in used:
                raise ValueError("A shot has multiple review decisions")
            used.add(entry["shot"])
            frame, receipt = record(entry)
            if action == "excluded":
                frames.remove(frame)
            elif action == "baselines":
                if not frame.get("accepted") or frame["role"] == "validation" or cal.signature(frame["settings"]) != ("standard", 0, 0, 0, 0):
                    raise ValueError("A baseline must be an accepted, non-validation Standard/zero-offset measurement")
                receipt["original_role"] = frame["role"]
                frame["role"] = "baseline"
            else:
                if frame["role"] in ("baseline", "validation") or frame.get("accepted"):
                    raise ValueError("Only a rejected training measurement may be estimated")
                sources = [by_shot[s] for s in entry["sources"]]
                if len(sources) != 2 or sources[0]["shot"] == sources[1]["shot"]:
                    raise ValueError("A linear estimate needs two distinct source shots")
                if any(s not in frames or not s.get("accepted") or s["role"] == "validation" or s.get("synthetic") for s in sources):
                    raise ValueError("Estimate sources must be retained, accepted real training measurements")
                target = cal.signature(frame["settings"])
                keys = [cal.signature(s["settings"]) for s in sources]
                if any(k[0] != target[0] for k in keys):
                    raise ValueError("Estimate sources must use the target style")
                changed = [i for i in range(1, 5) if any(k[i] != target[i] for k in keys)]
                if len(changed) != 1 or any(target[i] != 0 for i in range(1, 5) if i not in changed):
                    raise ValueError("Estimate sources must lie on the same single-axis sweep")
                axis = changed[0]; a, b = keys[0][axis], keys[1][axis]
                if a == b:
                    raise ValueError("Estimate source levels must differ")
                fraction = (target[axis] - a) / (b - a)
                outside = not 0 <= fraction <= 1
                if outside and entry.get("allow_extrapolation") is not True:
                    raise ValueError("Endpoint estimate requires explicit allow_extrapolation")
                raw = rgb(sources[0]) * (1 - fraction) + rgb(sources[1]) * fraction
                receipt.update(method="linear_extrapolation" if outside else "linear_interpolation",
                               setting=target, weights=[1 - fraction, fraction],
                               source_settings=keys, source_hashes=[s.get("source_sha256") for s in sources],
                               clipped_channels=int(np.count_nonzero((raw < 0) | (raw > 1))))
                receipt["indirect_cross_checks"] = estimate_cross_checks(frames, target, keys, [1 - fraction, fraction])
                # No rejected JPEG identity or quality result is attributed to these synthetic values.
                replacement = {"shot": frame["shot"], "role": frame["role"], "settings": frame["settings"],
                               "accepted": True, "synthetic": True,
                               "patches": [{"rgb": v.tolist()} for v in np.clip(raw, 0, 1)]}
                frames[frames.index(frame)] = replacement
                by_shot[frame["shot"]] = replacement
                receipt["estimated_rgb"] = np.clip(raw, 0, 1).tolist()
            audit[action].append(receipt)
    return frames, audit


def features(setting):
    controls = np.asarray(setting[1:], dtype=float) / SCALES
    return np.array([controls[a] * controls[b] for a, b in PAIRS])


def coefficients(x, residual, ridge):
    return np.linalg.solve(x.T @ x + ridge * np.eye(len(PAIRS)), x.T @ residual)


def corrected(base, x, weights):
    return np.clip(base + (x @ weights).reshape(np.shape(base)), 0, 1)


def choose_model(x, base, observed, ridge):
    """Choose with inner leave-one-setting-out MAE; prefer the simpler model on a tie."""
    if len(x) < 3:
        return "additive"
    residual = (observed - base).reshape(len(x), -1)
    predicted = []
    for i in range(len(x)):
        keep = np.arange(len(x)) != i
        weights = coefficients(x[keep], residual[keep], ridge)
        predicted.append(corrected(base[i], x[i], weights))
    return "pairwise_ridge" if np.abs(np.array(predicted) - observed).mean() < np.abs(base - observed).mean() else "additive"


def predict(profile, style, contrast, saturation, ab, gm):
    base = cal.predict(profile["axis_model"], style, contrast, saturation, ab, gm)
    model = profile["styles"][style]
    if model["method"] == "additive":
        return base
    weights = np.asarray(model["coefficients"]).reshape(len(PAIRS), 72)
    return corrected(base, features((style, contrast, saturation, ab, gm)), weights)


def summarize(records):
    if not records:
        return {"combinations": 0, "passes": False}
    return {"combinations": len(records), "mean_mae_rgb8": float(np.mean([r["mae_rgb8"] for r in records])),
            "max_mae_rgb8": max(r["mae_rgb8"] for r in records), "max_p95_rgb8": max(r["p95_rgb8"] for r in records),
            "failed_shots": [s for r in records if r["mae_rgb8"] > cal.LIMITS["validation_mae_rgb8"] or
                             r["p95_rgb8"] > cal.LIMITS["validation_p95_rgb8"] for s in r["shots"]],
            "passes": all(r["mae_rgb8"] <= cal.LIMITS["validation_mae_rgb8"] and r["p95_rgb8"] <= cal.LIMITS["validation_p95_rgb8"] for r in records)}


def fit(measurements, review=None, ridge=RIDGE):
    if measurements.get("schema") != "lutlite-chart-measurements-1":
        raise ValueError("Expected calibrate.py measurements.json")
    if not np.isfinite(ridge) or ridge <= 0:
        raise ValueError("Ridge strength must be finite and positive")
    frames, audit = review_frames(measurements, review)
    for frame in frames:
        if frame.get("accepted"):
            rgb(frame)
    axis = cal.make_profile(frames, measurements["metadata"])
    if axis.get("missing") or "baseline" not in axis or not axis["styles"]:
        raise ValueError("Incomplete training tables: " + "; ".join(axis["issues"]) + " " + str(axis.get("missing", "")))
    result = {"schema": "lutlite-fitted-response-1", "status": "candidate", "camera": axis["camera"],
              "colour_space": "sRGB", "scope": axis["scope"], "axis_model": axis, "review": audit,
              "model": "Measured single-axis response plus optional per-style ridge pair interactions in encoded sRGB",
              "selection": "Inner leave-one-setting-out MAE; outer leave-one-setting-out evaluates selection and fitting",
              "feature_pairs": [[cal.AXES[a], cal.AXES[b]] for a, b in PAIRS], "feature_scales": SCALES.tolist(),
              "ridge": ridge, "styles": {}, "validation": [], "additive_validation": [], "training_errors": [],
              "quality_rejections": [{"shot": f["shot"], "file": f.get("file"), "error": f.get("error")} for f in frames if not f.get("accepted")],
              "limitations": ["24-patch chart response, not a universal colour transform or live-view validation.",
                              "Original combination hold-outs are now fitting data; errors are nested cross-validation, not a new independent capture.",
                              "Rank-deficient interaction designs identify only combined effects; ridge supplies a minimum-norm extension."]}
    for style in axis["styles"]:
        groups = {}
        for frame in frames:
            if frame.get("accepted") and frame["role"] == "validation" and frame["settings"][cal.STYLE] == style:
                groups.setdefault(cal.signature(frame["settings"]), []).append(frame)
        settings = sorted(groups)
        if not settings:
            raise ValueError(f"No accepted combination measurements for {style}")
        x = np.array([features(k) for k in settings])
        observed = np.array([np.median([rgb(f) for f in groups[k]], axis=0) for k in settings])
        base = np.array([cal.predict(axis, *k) for k in settings])
        residual = (observed - base).reshape(len(x), -1)
        method = choose_model(x, base, observed, ridge)
        weights = coefficients(x, residual, ridge) if method == "pairwise_ridge" else np.zeros((len(PAIRS), 72))
        result["styles"][style] = {"method": method, "design_rank": int(np.linalg.matrix_rank(x)),
                                   "combination_count": len(x), "coefficients": weights.reshape(len(PAIRS), 24, 3).tolist()}
        for i, setting in enumerate(settings):
            keep = np.arange(len(x)) != i
            outer_method = choose_model(x[keep], base[keep], observed[keep], ridge)
            outer_weights = coefficients(x[keep], residual[keep], ridge) if outer_method == "pairwise_ridge" else np.zeros_like(weights)
            info = {"setting": setting, "shots": [f["shot"] for f in groups[setting]]}
            prediction = corrected(base[i], x[i], outer_weights)
            result["validation"].append({**info, "method": outer_method,
                                         "predicted_rgb": prediction.tolist(), **cal.errors(prediction, observed[i])})
            result["additive_validation"].append({**info, **cal.errors(base[i], observed[i])})
            result["training_errors"].append({**info, **cal.errors(corrected(base[i], x[i], weights), observed[i])})
    result["scores"] = {name: summarize(result[name]) for name in ("validation", "additive_validation", "training_errors")}
    for style, model in result["styles"].items():
        expected = {tuple(r["setting"]) for r in axis["validation"] if r["setting"][0] == style}
        expected |= {tuple(k) for k in axis.get("missing_validation", []) if k[0] == style}
        model["expected_combinations"] = len(expected)
        model["missing_combinations"] = [k for k in axis.get("missing_validation", []) if k[0] == style]
        model["scores"] = {name: summarize([r for r in result[name] if r["setting"][0] == style])
                           for name in ("validation", "additive_validation", "training_errors")}
    return result


def write_report(profile, path):
    lines = ["# Fitted calibration candidate", "", "Status: **candidate**. Not an app-ready CAMERA.CAL.", "",
             "Each outer fold excludes every repeat of one control combination. Model selection happens inside that fold.",
             "The final per-style method is selected again using all available combinations; training errors are separate.", "",
             "| Style | Final method | Groups / expected / rank | Additive mean MAE | Nested CV mean / worst MAE | Nested CV worst p95 | Assessed CV passes |",
             "| --- | --- | ---: | ---: | ---: | ---: | --- |"]
    for style, model in profile["styles"].items():
        score = model["scores"]["validation"]; additive = model["scores"]["additive_validation"]
        lines.append(f"| {style} | {model['method']} | {model['combination_count']} / {model['expected_combinations']} / {model['design_rank']} | {additive['mean_mae_rgb8']:.3f} | {score['mean_mae_rgb8']:.3f} / {score['max_mae_rgb8']:.3f} | {score['max_p95_rgb8']:.3f} | {score['passes']} |")
    lines += ["", "## Review decisions", "", "```json", json.dumps(profile["review"], indent=2), "```",
              "", "## Image-quality rejections", "", "```json", json.dumps(profile["quality_rejections"], indent=2), "```",
              "", "## Original axis-model checks", "", *["- " + s for s in profile["axis_model"]["issues"]],
              "", "## Limitations", "", *["- " + s for s in profile["limitations"]]]
    path.write_text("\n".join(lines) + "\n", encoding="utf-8")


def run(measurements_path, review_path, output, ridge=RIDGE):
    measurements_path, output = Path(measurements_path), Path(output)
    source_hash = cal.digest(measurements_path)
    measurements = json.loads(measurements_path.read_text(encoding="utf-8"))
    review = json.loads(Path(review_path).read_text(encoding="utf-8")) if review_path else None
    if review and review.get("measurements_sha256") != source_hash:
        raise ValueError("Review must be bound to this measurements.json SHA-256")
    profile = fit(measurements, review, ridge)
    profile["provenance"] = {"measurements": str(measurements_path), "measurements_sha256": source_hash,
                             "review_sha256": cal.digest(review_path) if review_path else None,
                             "fitter_sha256": cal.digest(__file__), "analyzer_sha256": cal.digest(cal.__file__),
                             "numpy_version": np.__version__, "capture": measurements["metadata"]}
    output.mkdir(parents=True, exist_ok=False)
    cal.save_json(output / "profile.json", profile)
    write_report(profile, output / "report.md")
    print(f"Fitted {len(profile['styles'])} styles: {output / 'profile.json'}")
    print("Nested cross-validation:", json.dumps(profile["scores"]["validation"]))
    return profile


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("measurements", help="measurements.json from calibrate.py analyze")
    parser.add_argument("--review", help="Explicit exclusions, baseline roles and linear estimates; SHA-256 bound to input")
    parser.add_argument("--ridge", type=float, default=RIDGE, help="Fixed regularization strength (default: 0.1); do not tune against outer CV")
    parser.add_argument("--output", required=True, help="New output directory")
    args = parser.parse_args()
    try:
        run(args.measurements, args.review, args.output, args.ridge)
    except (ValueError, KeyError, TypeError, OSError) as error:
        parser.exit(2, f"Calibration fitting error: {error}\n")


if __name__ == "__main__":
    main()
