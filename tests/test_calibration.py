"""Meaningful offline regressions: geometry/photometry, manifest attribution and held-out model tests."""
import argparse
import contextlib
import io
import json
from pathlib import Path
import tempfile
import unittest

import cv2
import numpy as np
from PIL import Image

from tools import calibrate as cal


COLOURS = np.array([
    [.36, .23, .15], [.70, .51, .39], [.27, .38, .53], [.25, .34, .18], [.45, .39, .59], [.22, .61, .58],
    [.80, .37, .13], [.22, .27, .57], [.67, .26, .31], [.32, .18, .39], [.59, .67, .24], [.86, .56, .15],
    [.15, .20, .48], [.24, .49, .27], [.62, .19, .16], [.89, .75, .18], [.65, .27, .48], [.13, .49, .62],
    [.88] * 3, [.72] * 3, [.57] * 3, [.43] * 3, [.30] * 3, [.18] * 3,
], np.float32)
CORNERS = np.float32([[130, 100], [505, 100], [505, 325], [130, 325]])


def checker():
    image = np.full((460, 640, 3), 45, np.uint8)
    cv2.rectangle(image, (90, 60), (545, 365), (12, 12, 12), -1)
    for index, (x, y) in enumerate(cal.CENTRES):
        centre = np.array([130 + x * 75, 100 + y * 75]).astype(int)
        colour = tuple(int(round(v * 255)) for v in COLOURS[index])
        cv2.rectangle(image, tuple(centre - 29), tuple(centre + 29), colour, -1)
        cv2.putText(image, str(index + 1), tuple(centre + [-18, 36]), cv2.FONT_HERSHEY_SIMPLEX, .22, (180, 180, 180), 1)
    return image


def settings(style="standard", c=0, s=0, ab=0, gm=0):
    return dict(zip((cal.STYLE, *cal.AXES), (style, str(c), str(s), str(ab), str(gm))))


def camera(style="standard", c=0, s=0, ab=0, gm=0, interaction=False):
    centre = COLOURS + (np.array([.006, -.002, .004]) if style == "neutral" else 0)
    grey = COLOURS.mean(axis=1, keepdims=True)
    result = centre + c * (COLOURS - .5) * .05 + c * c * .0004 + s * (COLOURS - grey) * .06
    result += ab * np.array([.002, -.0005, -.001]) + gm * np.array([.001, -.001, .001])
    if interaction:
        result += c * s * .015 * np.array([1., .5, .2])
    return np.clip(result, 0, 1)


def dataset(interaction=False, styles=("standard", "neutral")):
    frames = []

    def add(role, style="standard", c=0, s=0, ab=0, gm=0):
        rgb = camera(style, c, s, ab, gm, interaction=interaction)
        frames.append({"shot": len(frames) + 1, "accepted": True, "role": role,
                       "settings": settings(style, c, s, ab, gm), "patches": [{"rgb": v.tolist()} for v in rgb]})

    for _ in range(3):
        add("baseline")
    for style in styles:
        add("style", style)
        for value in (-3, -2, -1, 1, 2, 3):
            add("contrast", style, c=value); add("saturation", style, s=value)
        for c in (-2, 2):
            for s in (-2, 2):
                add("validation", style, c=c, s=s)
    for value in range(-7, 8):
        if value:
            add("wb", ab=value); add("wb", gm=value)
    for ab in (-4, 4):
        for gm in (-4, 4):
            add("validation", ab=ab, gm=gm)
    for i in range(8):
        add("validation", c=-1 if i & 1 == 0 else 1, s=-2 if i & 2 == 0 else 2,
            ab=-3 if i & 4 == 0 else 3, gm=3 if i & 1 == 0 else -3)
    add("baseline"); add("baseline")
    return frames, {"identity": "synthetic camera", "initial": {"color-mode-values": ",".join(styles)}}


class GeometryTest(unittest.TestCase):
    def test_geometry_and_photometry_are_separate(self):
        original = checker()
        warp = np.array([[1.001, -.008, 5.], [.006, 1., -4.], [0.000005, -.000004, 1.]], np.float32)
        changed = np.clip(original.astype(float) * [1.06, .95, 1.03] + 3, 0, 255).astype(np.uint8)
        moving = cv2.warpPerspective(changed, warp, (640, 460), borderValue=(45, 45, 45))
        located, diagnostics = cal.register(original, moving, CORNERS)
        truth = cal.project(CORNERS, warp)
        self.assertLess(np.max(np.linalg.norm(located - truth, axis=1)), 1.5)
        self.assertGreater(diagnostics["correlation"], .75)
        patches, _ = cal.measure(moving, located, "srgb")
        expected, _ = cal.measure(changed, CORNERS, "srgb")
        self.assertLess(cal.errors([p["rgb"] for p in patches], [p["rgb"] for p in expected])["mae_rgb8"], .8)

    def test_reject_wrong_orientation_small_chart_and_blur(self):
        image = checker()
        patches, _ = cal.measure(image, CORNERS, "srgb")
        cal.baseline_orientation(patches)
        with self.assertRaises(ValueError):
            cal.baseline_orientation(list(reversed(patches)))
        with self.assertRaises(ValueError):
            cal.measure(image, CORNERS * .1, "srgb")
        with self.assertRaises(ValueError):
            cal.register(image, cv2.GaussianBlur(image, (0, 0), 8), CORNERS)
        shifted = cv2.warpAffine(image, np.float32([[1, 0, 75], [0, 1, 0]]), (640, 460))
        with self.assertRaises(ValueError):
            cal.register(image, shifted, CORNERS)

    def test_manual_registration_and_patch_glare(self):
        image = checker(); warp = np.float32([[1, 0, 35], [0, 1, 15], [0, 0, 1]])
        moving = cv2.warpPerspective(image, warp, (640, 460))
        manual = cal.project(CORNERS, warp)
        found, result = cal.register(image, moving, CORNERS, manual=manual)
        np.testing.assert_allclose(found, manual)
        self.assertEqual(result["method"], "manual")
        cv2.circle(image, (130, 100), 8, (250, 250, 250), -1)
        patches, _ = cal.measure(image, CORNERS, "srgb")
        self.assertGreater(max(patches[0]["spread"]), cal.LIMITS["patch_spread_rgb"])

    def test_collapsed_neutral_scale_is_still_unusable(self):
        patches, _ = cal.measure(checker(), CORNERS, "srgb")
        for endpoint in (0., 1.):
            collapsed = patches[:18] + [{"rgb": [endpoint] * 3} for _ in range(6)]
            with self.assertRaises(ValueError):
                cal.baseline_orientation(collapsed)
            with self.assertRaises(ValueError):
                cal.baseline_orientation(collapsed, strict=False)

    def test_adobe_rgb_is_not_silently_srgb(self):
        pixels = np.array([[128, 128, 128], [200, 50, 50]], np.uint8)
        transformed = cal.working_rgb(pixels, "adobe-rgb")
        self.assertLess(np.ptp(transformed[0]), 1e-6)
        self.assertGreater(np.linalg.norm(transformed[1] - pixels[1] / 255), .04)

    def test_gamut_conversion_spread_is_distinct_from_source_variation(self):
        image = checker()
        # Fill the entire first sampling region with two nearby Adobe RGB colours.
        image[80:121, 110:151] = [59, 108, 46]
        image[80:121, 130:151] = [65, 108, 46]
        patches, _ = cal.measure(image, CORNERS, "adobe-rgb")
        patch = patches[0]
        self.assertAlmostEqual(max(patch["source_spread"]) * 255, 6.)
        self.assertGreater(max(patch["spread"]), cal.LIMITS["patch_spread_rgb"])
        self.assertGreater(patch["out_of_gamut_fraction"], .01)


class ModelTest(unittest.TestCase):
    def test_endpoint_channels_remain_in_training_and_held_out_errors(self):
        frames, metadata = dataset()
        for frame in frames:
            for patch in frame["patches"][:6]:
                patch["rgb"][2] = 0.
        profile = cal.make_profile(frames, metadata)
        self.assertEqual(profile["status"], "validated_on_chart", profile["issues"])
        np.testing.assert_array_equal(cal.predict(profile, "standard", 0, 0, 0, 0)[:6, 2], 0.)
        # A combination can leave an endpoint even when its single-axis captures
        # cannot. Never hide this failure by masking endpoint channels from errors.
        for frame in frames:
            if frame["role"] == "validation":
                for patch in frame["patches"][:6]:
                    patch["rgb"][2] = .3
        failed = cal.make_profile(frames, metadata)
        self.assertEqual(failed["status"], "rejected")
        self.assertTrue(any("held-out validation" in issue for issue in failed["issues"]))
        self.assertGreater(failed["validation"][0]["mae_rgb8"], cal.LIMITS["validation_mae_rgb8"])

    def test_axis_curves_predict_held_out_combinations(self):
        frames, metadata = dataset()
        profile = cal.make_profile(frames, metadata)
        self.assertEqual(profile["status"], "validated_on_chart", profile["issues"])
        self.assertEqual(len(profile["validation"]), 20)
        for record in profile["validation"]:
            self.assertLess(record["max_rgb8"], .001)
        np.testing.assert_allclose(cal.predict(profile, "neutral", -1, 2, 3, -3), camera("neutral", -1, 2, 3, -3), atol=1e-6)
        with self.assertRaises(ValueError):
            cal.predict(profile, "standard", 0, 0, 8, 0)

    def test_reject_unmodelled_interactions_without_validation_leakage(self):
        frames, metadata = dataset(interaction=True)
        profile = cal.make_profile(frames, metadata)
        self.assertEqual(profile["status"], "rejected")
        self.assertTrue(any("held-out validation" in issue for issue in profile["issues"]))
        # The held-out coupled response must not be baked into the single-axis model.
        np.testing.assert_allclose(cal.predict(profile, "standard", 2, 2, 0, 0), camera(c=2, s=2), atol=1e-6)

    def test_missing_or_unstable_measurements_do_not_make_valid_profile(self):
        frames, metadata = dataset()
        removed = [f for f in frames if f["settings"].get(cal.AXES[2]) != "7"]
        self.assertEqual(cal.make_profile(removed, metadata)["status"], "incomplete")
        frames[0]["patches"] = [{"rgb": (np.array(p["rgb"]) + .06).tolist()} for p in frames[0]["patches"]]
        self.assertEqual(cal.make_profile(frames, metadata)["status"], "rejected")

    def test_readback_without_colour_effect_is_not_a_valid_calibration(self):
        frames, metadata = dataset()
        for frame in frames:
            frame["patches"] = [{"rgb": v.tolist()} for v in COLOURS]
        profile = cal.make_profile(frames, metadata)
        self.assertEqual(profile["status"], "rejected")
        self.assertTrue(any("No reliable measured response" in issue for issue in profile["issues"]))


class WorkflowTest(unittest.TestCase):
    def test_native_endpoint_colours_are_measured_and_reported_not_rejected(self):
        with tempfile.TemporaryDirectory(prefix="lut-endpoints-") as temp:
            root = Path(temp); photos = root / "photos"; photos.mkdir()
            image = checker()
            cv2.rectangle(image, (101, 146), (159, 204), (255, 80, 0), -1)
            for name in ("A.JPG", "B.JPG"):
                Image.fromarray(image).save(photos / name, quality=100, subsampling=0)
            chart = root / "chart.json"
            cal.save_json(chart, {"schema": "lutlite-classic24-chart-1", "reference": "A.JPG",
                "reference_sha256": cal.digest(photos / "A.JPG"), "image_size": [640, 460],
                "corners": CORNERS.tolist(), "baselines": ["A.JPG", "B.JPG"]})
            args = argparse.Namespace(chart=str(chart), photos=str(photos), manifest=None,
                                      input_space="srgb", output=str(root / "analysis"))
            with contextlib.redirect_stdout(io.StringIO()):
                report, profile = cal.analyze(args)
            self.assertTrue(all(f["accepted"] for f in report["frames"]), [f.get("error") for f in report["frames"]])
            patch = report["frames"][0]["patches"][6]
            self.assertGreater(patch["low_clipped_fraction"][2], .99)
            self.assertGreater(patch["high_clipped_fraction"][0], .99)
            self.assertLess(patch["rgb"][2], 2 / 255)
            self.assertEqual(len(report["baseline_repeatability"]), 2)
            self.assertEqual(len(profile["endpoint_observations"]), 2)
            self.assertEqual(profile["status"], "incomplete")
            self.assertIn("Near-endpoint channels", (root / "analysis/report.html").read_text())
            self.assertIn("low_b_fraction", (root / "analysis/patches.csv").read_text())

    def test_image_only_workflow_without_any_lens_metadata(self):
        with tempfile.TemporaryDirectory(prefix="lut-calibration-") as temp:
            root = Path(temp); photos = root / "photos"; photos.mkdir()
            reference = photos / "A.JPG"; Image.fromarray(checker()).save(reference, quality=98)
            shifted = cv2.warpAffine(checker(), np.float32([[1, 0, 4], [0, 1, -3]]), (640, 460))
            Image.fromarray(shifted).save(photos / "B.JPG", quality=98)
            annotation = root / "annotation"
            with contextlib.redirect_stdout(io.StringIO()):
                cal.prepare(argparse.Namespace(reference=str(reference), output=str(annotation)))
            self.assertIn("data:image/jpeg;base64,", (annotation / "chart.html").read_text())
            config = {"schema": "lutlite-classic24-chart-1", "reference": "A.JPG", "reference_sha256": cal.digest(reference),
                      "image_size": [640, 460], "corners": CORNERS.tolist(), "baselines": ["A.JPG", "B.JPG"]}
            chart = root / "chart.json"; cal.save_json(chart, config)
            args = argparse.Namespace(chart=str(chart), photos=str(photos), manifest=None, input_space="srgb", output=str(root / "analysis"))
            with contextlib.redirect_stdout(io.StringIO()):
                report, profile = cal.analyze(args)
            self.assertTrue(all(f["accepted"] for f in report["frames"]), [f.get("error") for f in report["frames"]])
            self.assertEqual(profile["status"], "incomplete")
            self.assertEqual(len(report["baseline_repeatability"]), 2)
            self.assertLess(report["baseline_repeatability"][1]["mae_rgb8"], 1.)
            self.assertEqual(len((root / "analysis/patches.csv").read_text().splitlines()), 49)
            self.assertTrue((root / "analysis/overlays/0002.jpg").exists())
            with self.assertRaises(FileExistsError):
                cal.analyze(args)
            with self.assertRaises(ValueError):
                cal.read_photo(reference, "auto")  # Untagged files require an explicit colour-space choice.

    def test_multi_picture_jpeg_measures_primary_not_preview(self):
        with tempfile.TemporaryDirectory(prefix="lut-mpo-") as temp:
            path = Path(temp) / "SONY.JPG"
            Image.fromarray(checker()).save(path, format="MPO", save_all=True,
                append_images=[Image.new("RGB", (160, 120), "red")], quality=98)
            # Sony files also have padding after their JPEG images.
            with path.open("ab") as stream:
                stream.write(b"\0" * 4096)
            with Image.open(path) as source:
                self.assertEqual(source.format, "MPO")
                self.assertEqual(source.n_frames, 2)
            pixels, space = cal.read_photo(path, "adobe-rgb")
            self.assertEqual(space, "adobe-rgb")
            self.assertEqual(pixels.shape, checker().shape)
            patches, _ = cal.measure(pixels, CORNERS, "srgb")
            self.assertLess(cal.errors(COLOURS, [p["rgb"] for p in patches])["mae_rgb8"], 1.)

    def test_manifest_and_photo_attribution(self):
        with tempfile.TemporaryDirectory(prefix="lut-manifest-") as temp:
            root = Path(temp); manifest = root / "SHOTS.TSV"
            header = "format\t0\tlutlite-native-calibration-1\ninitial\t1\tcolor-space=standard;aperture=0;\n"
            expose = "expose\t100\t1\tbaseline\tcolor-mode=standard;contrast=0;saturation=0;light-balance-for-white-balance=0;color-compensation-for-white-balance=0;\n"
            manifest.write_text(header + expose)
            with self.assertRaises(ValueError):
                cal.load_manifest(manifest)  # Never infer a saved measurement from exposure intent.
            saved = "saved\t200\t1\t/storage/sdcard0/DCIM/100MSDCF/_DSC8090.JPG\t1234\n"
            manifest.write_text(header + expose + saved)
            shots, metadata = cal.load_manifest(manifest)
            self.assertEqual(metadata["initial"]["aperture"], "0")
            self.assertEqual(shots[0]["bytes"], 1234)
            manifest.write_text(header + expose + saved + saved)
            with self.assertRaises(ValueError):
                cal.load_manifest(manifest)
            for directory in ("one", "two"):
                (root / directory).mkdir(); (root / directory / "_DSC8090.JPG").write_bytes(b"test")
            _, index = cal.photo_index(root)
            with self.assertRaises(ValueError):
                cal.resolve_photo(root, index, "_DSC8090.JPG")

    def test_saved_manifest_through_images_to_validated_profile(self):
        with tempfile.TemporaryDirectory(prefix="lut-calibration-full-") as temp:
            root = Path(temp); photos = root / "photos"; photos.mkdir()
            frames, metadata = dataset()
            rows = ["format\t0\tlutlite-native-calibration-1", "identity\t1\tsynthetic camera",
                    "initial\t1\tcolor-space=standard;aperture=0;color-mode-values=standard,neutral;"]
            for frame in frames:
                image = checker(); values = [patch["rgb"] for patch in frame["patches"]]
                for point, colour in zip(cal.CENTRES, values):
                    centre = (np.array([130, 100]) + point * 75).astype(int)
                    cv2.rectangle(image, tuple(centre - 29), tuple(centre + 29), tuple(int(round(v * 255)) for v in colour), -1)
                if frame["shot"] % 3 == 0:
                    image = cv2.warpAffine(image, np.float32([[1, 0, 2], [0, 1, -1]]), (640, 460))
                file = photos / f"TEST{frame['shot']:04d}.JPG"; Image.fromarray(image).save(file, quality=98)
                actual = dict(frame["settings"], **{"color-space": "standard", "aperture": "0"})
                pairs = ";".join(f"{key}={value}" for key, value in actual.items())
                rows.append(f"expose\t{frame['shot'] * 100}\t{frame['shot']}\t{frame['role']}\t{pairs}")
                rows.append(f"saved\t{frame['shot'] * 100 + 50}\t{frame['shot']}\t/storage/sdcard0/DCIM/100MSDCF/{file.name}\t{file.stat().st_size}")
            manifest = root / "SHOTS.TSV"; manifest.write_text("\n".join(rows) + "\n")
            config = {"schema": "lutlite-classic24-chart-1", "reference": "TEST0001.JPG", "reference_sha256": cal.digest(photos / "TEST0001.JPG"),
                      "image_size": [640, 460], "corners": CORNERS.tolist()}
            chart = root / "chart.json"; cal.save_json(chart, config)
            args = argparse.Namespace(chart=str(chart), photos=str(photos), manifest=str(manifest), input_space="auto", output=str(root / "analysis"))
            with contextlib.redirect_stdout(io.StringIO()):
                report, profile = cal.analyze(args)
            self.assertEqual(profile["status"], "validated_on_chart", (profile["issues"], [f.get("error") for f in report["frames"] if not f["accepted"]]))
            self.assertEqual(len(report["frames"]), len(frames))


if __name__ == "__main__":
    unittest.main()
