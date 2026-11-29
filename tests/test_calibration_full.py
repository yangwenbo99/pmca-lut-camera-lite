"""One-setup full calibration: independent source data, complete coverage and tonal WB."""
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
from tools.export_calibration import export
from test_calibration import CORNERS, checker, dataset
from test_calibration_supplement import supplement, extra_camera


def full_dataset():
    core, metadata = dataset(styles=cal.STYLES)
    extra, _, _ = supplement()
    samples = [f for f in core + extra if f["role"] != "baseline"]
    samples = [f for f in samples if f["role"] == "style"] + [f for f in samples if f["role"] != "style"]
    frames = [copy.deepcopy(core[0]) for _ in range(3)]
    for i, frame in enumerate(samples, 1):
        frames.append(frame)
        if i % 12 == 0:
            frames.append(copy.deepcopy(core[0]))
    frames.extend(copy.deepcopy(core[0]) for _ in range(2))
    for i, frame in enumerate(frames, 1): frame["shot"] = i
    metadata["initial"]["color-mode-values"] = ",".join(cal.STYLES + cal.EXTRA_STYLES)
    metadata["plan"] = "design=full-1 shots=365 time_cap=none"
    return frames, metadata


class FullCalibrationTest(unittest.TestCase):
    def test_complete_independent_profile(self):
        frames, metadata = full_dataset()
        self.assertEqual(len(frames), 365)
        # All measurements may use a new illuminant/exposure; no old baseline is consulted.
        for frame in frames:
            for patch in frame["patches"]: patch["rgb"] = (np.array(patch["rgb"]) - .03).tolist()
        metadata["initial"]["iso-sensitivity"] = "200"
        profile = cal.make_profile(frames, metadata)
        self.assertEqual(profile["status"], "validated_on_chart", profile["issues"])
        self.assertEqual(profile["schema"], "lutlite-chart-response-2")
        self.assertEqual(set(profile["styles"]), set(cal.STYLES + cal.EXTRA_STYLES))
        self.assertEqual(len(profile["validation"]), 92)
        self.assertEqual(len(profile["baseline_repeatability"]), 32)
        self.assertNotIn("baseline_bridge", profile)
        self.assertNotIn("base_profile_sha256", profile)
        for result in profile["validation"]: self.assertLess(result["max_rgb8"], .001)
        for style in cal.TONAL_STYLES:
            self.assertEqual(set(profile["styles"][style]["saturation"]), {"0"})
            np.testing.assert_allclose(cal.predict(profile, style, 2, 0, -7, 7), extra_camera(style, 2, 0, -7, 7) - .03, atol=1e-6)
        with tempfile.TemporaryDirectory() as temp:
            source = Path(temp) / "profile.json"; cal.save_json(source, profile)
            with self.assertRaises(ValueError): export(source, Path(temp) / "CAMERA.CAL")

    def test_missing_data_drift_and_interactions(self):
        frames, metadata = full_dataset()
        for key in (("portrait", 3, 0, 0, 0), ("mono", 0, 0, -7, 0)):
            subset = [f for f in frames if cal.signature(f["settings"]) != key]
            self.assertEqual(cal.make_profile(subset, metadata)["status"], "incomplete")
        subset = [f for f in frames if cal.signature(f["settings"]) != ("sepia", 0, 0, 4, -4)]
        self.assertEqual(cal.make_profile(subset, metadata)["status"], "incomplete")
        changed = copy.deepcopy(frames)
        for patch in changed[-1]["patches"]: patch["rgb"] = (np.array(patch["rgb"]) + .04).tolist()
        profile = cal.make_profile(changed, metadata)
        self.assertEqual(profile["status"], "rejected")
        self.assertTrue(any("unstable" in issue for issue in profile["issues"]))
        for frame in frames:
            if frame["role"] == "validation" and frame["settings"][cal.STYLE] == "mono":
                for patch in frame["patches"]: patch["rgb"] = (np.array(patch["rgb"]) + .08).tolist()
        profile = cal.make_profile(frames, metadata)
        self.assertEqual(profile["status"], "rejected")
        self.assertTrue(any("held-out" in issue for issue in profile["issues"]))

    def test_full_jpeg_manifest_without_base_profile(self):
        frames, metadata = full_dataset()
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp); photos = root / "photos"; photos.mkdir()
            rows = ["format\t0\tlutlite-native-calibration-1", "identity\t0\tsynthetic camera",
                    "plan\t0\t" + metadata["plan"], "initial\t0\tcolor-mode-values=" + metadata["initial"]["color-mode-values"] + ";"]
            for frame in frames:
                image = checker()
                for point, patch in zip(cal.CENTRES, frame["patches"]):
                    centre = (np.array([130, 100]) + point * 75).astype(int)
                    cv2.rectangle(image, tuple(centre - 29), tuple(centre + 29), tuple(int(round(v * 255)) for v in patch["rgb"]), -1)
                path = photos / f"TEST{frame['shot']:04d}.JPG"; Image.fromarray(image).save(path, quality=98)
                pairs = ";".join(f"{k}={v}" for k, v in frame["settings"].items())
                rows.extend((f"expose\t0\t{frame['shot']}\t{frame['role']}\t{pairs}", f"saved\t0\t{frame['shot']}\t{path.name}\t{path.stat().st_size}"))
            manifest = root / "SHOTS.TSV"; manifest.write_text("\n".join(rows))
            chart = root / "chart.json"; cal.save_json(chart, {"schema": "lutlite-classic24-chart-1", "reference": "TEST0001.JPG",
                "reference_sha256": cal.digest(photos / "TEST0001.JPG"), "image_size": [640, 460], "corners": CORNERS.tolist()})
            args = argparse.Namespace(chart=str(chart), photos=str(photos), manifest=str(manifest), base_profile=None, input_space="srgb", output=str(root / "analysis"))
            with contextlib.redirect_stdout(io.StringIO()): report, profile = cal.analyze(args)
            self.assertEqual(profile["status"], "validated_on_chart", (profile["issues"], [f.get("error") for f in report["frames"] if not f["accepted"]]))
            self.assertEqual(len(report["frames"]), 365)
            self.assertEqual(len(profile["validation"]), 92)
            self.assertNotIn("Cross-run Standard", (root / "analysis/report.html").read_text())
