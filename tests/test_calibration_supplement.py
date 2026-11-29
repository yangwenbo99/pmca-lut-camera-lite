"""Supplement-specific response, cross-run compatibility and monochrome workflow checks."""
import argparse
import contextlib
import copy
import io
from pathlib import Path
import tempfile
import unittest

import cv2
import numpy as np
from PIL import Image

from tools import calibrate as cal
from test_calibration import COLOURS, CORNERS, camera, checker, dataset, settings


def extra_camera(style, c=0, s=0, ab=0, gm=0):
    if style not in cal.TONAL_STYLES:
        return camera(style, c, s, ab, gm)
    grey = COLOURS.mean(axis=1, keepdims=True)
    value = np.repeat(grey + c * (grey - .5) * .05 + c * c * .0004 + ab * .001 + gm * .002, 3, axis=1)
    if style == "sepia":
        value += [.025, 0, -.025]
    return value


def supplement(styles=cal.EXTRA_STYLES):
    old_frames, metadata = dataset()
    base = cal.make_profile(old_frames, metadata)
    metadata = copy.deepcopy(metadata)
    metadata["initial"]["color-mode-values"] = ",".join(("standard", *styles))
    metadata["plan"] = "design=supplement-1"
    frames = []

    def add(role, style="standard", c=0, s=0, ab=0, gm=0):
        rgb = extra_camera(style, c, s, ab, gm)
        p = settings(style, c, s, ab, gm)
        if style in cal.TONAL_STYLES:
            p.pop("saturation")
        frames.append({"shot": len(frames) + 1, "role": role, "accepted": True,
                       "settings": p, "patches": [{"rgb": v.tolist()} for v in rgb]})

    for _ in range(3): add("baseline")
    for style in styles:
        add("style", style)
        for level in (-3, -2, -1, 1, 2, 3):
            add("contrast", style, c=level)
            if style not in cal.TONAL_STYLES: add("saturation", style, s=level)
        if style in cal.TONAL_STYLES:
            for level in range(-7, 8):
                if level:
                    add("wb", style, ab=level); add("wb", style, gm=level)
        for key in sorted(cal.supplement_validation(style)): add("validation", *key)
    add("baseline"); add("baseline")
    return frames, metadata, base


class SupplementTest(unittest.TestCase):
    def test_seven_styles_and_native_tonal_wb(self):
        frames, metadata, base = supplement()
        original = copy.deepcopy(base)
        p = cal.make_supplement(frames, metadata, base)
        self.assertEqual(p["status"], "validated_supplement_on_chart", p["issues"])
        self.assertEqual(len(p["styles"]), 7)
        self.assertEqual(len(p["validation"]), 56)
        self.assertEqual(base, original)
        for result in p["validation"]: self.assertLess(result["max_rgb8"], .001)
        for a, g in ((-7, 7), (7, -7)):
            mono = cal.predict_supplement(p, base, "mono", 2, 0, a, g)
            np.testing.assert_allclose(mono[:, 0], mono[:, 2], atol=1e-6)
        self.assertEqual(list(p["styles"]["mono"]["saturation"]), ["0"])
        # An inactive tonal WB axis is legitimate and retains its measured no-op table.
        for f in frames:
            if f["settings"][cal.STYLE] == "mono":
                c, s, a, g = cal.signature(f["settings"])[1:]
                f["patches"] = [{"rgb": v.tolist()} for v in extra_camera("mono", c, s, 0, 0)]
        self.assertEqual(cal.make_supplement(frames, metadata, base)["status"], "validated_supplement_on_chart")

    def test_setup_and_reference_mismatch_prevent_combination(self):
        frames, metadata, base = supplement()
        for key in ("iso-sensitivity", "whitebalance", "color-space"):
            changed = copy.deepcopy(metadata); changed["initial"][key] = "different"
            self.assertEqual(cal.make_supplement(frames, changed, base)["status"], "rejected")
        changed = dict(metadata, identity="another camera")
        self.assertEqual(cal.make_supplement(frames, changed, base)["status"], "rejected")
        for f in frames:
            for patch in f["patches"]: patch["rgb"] = (np.array(patch["rgb"]) + .04).tolist()
        p = cal.make_supplement(frames, metadata, base)
        self.assertEqual(p["status"], "rejected")
        self.assertTrue(any("Standard references" in v for v in p["issues"]))
        self.assertLess(p["baseline_repeatability"][0]["mae_rgb8"], .001)

    def test_missing_or_interacting_samples_rejected(self):
        frames, metadata, base = supplement()
        removed = [f for f in frames if cal.signature(f["settings"]) != ("mono", 0, 0, 7, 0)]
        self.assertEqual(cal.make_supplement(removed, metadata, base)["status"], "incomplete")
        validation = next(f for f in frames if f["role"] == "validation")
        removed = [f for f in frames if f is not validation]
        self.assertEqual(cal.make_supplement(removed, metadata, base)["status"], "incomplete")
        for patch in validation["patches"]: patch["rgb"] = (np.array(patch["rgb"]) + .1).tolist()
        p = cal.make_supplement(frames, metadata, base)
        self.assertEqual(p["status"], "rejected")
        self.assertTrue(any("held-out" in v for v in p["issues"]))
        np.testing.assert_allclose(p["styles"]["mono"]["centre"], extra_camera("mono"), atol=1e-6)

    def test_monochrome_jpegs_through_manifest_and_report(self):
        frames, metadata, base = supplement(("mono",))
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp); photos = root / "photos"; photos.mkdir()
            rows = ["format\t0\tlutlite-native-calibration-1", "identity\t0\tsynthetic camera",
                    "plan\t0\tdesign=supplement-1", "initial\t0\tcolor-mode-values=standard,mono;"]
            for f in frames:
                image = checker()
                for point, patch in zip(cal.CENTRES, f["patches"]):
                    centre = (np.array([130, 100]) + point * 75).astype(int)
                    cv2.rectangle(image, tuple(centre - 29), tuple(centre + 29), tuple(int(round(v * 255)) for v in patch["rgb"]), -1)
                path = photos / f"TEST{f['shot']:04d}.JPG"; Image.fromarray(image).save(path, quality=98)
                pairs = ";".join(f"{k}={v}" for k, v in f["settings"].items())
                rows.extend((f"expose\t0\t{f['shot']}\t{f['role']}\t{pairs}", f"saved\t0\t{f['shot']}\t{path.name}\t{path.stat().st_size}"))
            manifest = root / "SHOTS.TSV"; manifest.write_text("\n".join(rows))
            chart = root / "chart.json"; cal.save_json(chart, {"schema": "lutlite-classic24-chart-1", "reference": "TEST0001.JPG",
                "reference_sha256": cal.digest(photos / "TEST0001.JPG"), "image_size": [640, 460], "corners": CORNERS.tolist()})
            source = root / "base.json"; cal.save_json(source, base)
            args = argparse.Namespace(chart=str(chart), photos=str(photos), manifest=str(manifest), base_profile=str(source), input_space="srgb", output=str(root / "analysis"))
            with contextlib.redirect_stdout(io.StringIO()): report, p = cal.analyze(args)
            self.assertEqual(p["status"], "validated_supplement_on_chart", (p["issues"], [f.get("error") for f in report["frames"]]))
            self.assertEqual(p["base_profile_sha256"], cal.digest(source))
            self.assertIn("Cross-run Standard", (root / "analysis/report.html").read_text())
