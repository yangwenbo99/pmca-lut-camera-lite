"""Reusable fitter: explicit endpoint estimates, grouped nested CV and reproducible recipes."""
import contextlib
import copy
import io
import json
from pathlib import Path
import tempfile
import unittest

import numpy as np

from tools import calibrate as cal
from tools import fit_calibration as fit
from test_calibration import dataset
from test_calibration_full import full_dataset


def measurements(full=False, interaction=False):
    frames, metadata = full_dataset() if full else dataset(interaction=interaction)
    return {"schema": "lutlite-chart-measurements-1", "frames": frames, "metadata": metadata}


class FittingTest(unittest.TestCase):
    def test_explicit_endpoint_estimate_and_provenance(self):
        source = measurements(full=True)
        original = copy.deepcopy(source)
        by_key = {cal.signature(f["settings"]): f for f in source["frames"] if f["role"] != "validation"}
        target = by_key[("neutral", -3, 0, 0, 0)]
        target.update(accepted=False, error="Obstructed", source_sha256="bad-image-hash")
        target.pop("patches")
        sources = [by_key[("neutral", v, 0, 0, 0)] for v in (-2, -1)]
        recipe = {"schema": "lutlite-calibration-review-1", "estimates": [
            {"shot": target["shot"], "sources": [f["shot"] for f in sources], "allow_extrapolation": True, "reason": "Interim endpoint estimate"}]}
        model = fit.fit(source, recipe)
        estimate = model["review"]["estimates"][0]
        self.assertEqual(estimate["method"], "linear_extrapolation")
        self.assertEqual(estimate["weights"], [2, -1])
        self.assertEqual(estimate["source_sha256"], "bad-image-hash")
        checks = estimate["indirect_cross_checks"]
        self.assertEqual(len(checks), 13)
        mirror = next(v for v in checks if v["kind"] == "same_style_mirrored_endpoint")
        self.assertEqual(mirror["setting"], ("neutral", 3, 0, 0, 0))
        self.assertLess(mirror["mae_rgb8"], 1)
        expected = np.clip(2 * fit.rgb(sources[0]) - fit.rgb(sources[1]), 0, 1)
        np.testing.assert_allclose(model["axis_model"]["styles"]["neutral"]["contrast"]["-3"], expected)
        self.assertEqual(len(model["styles"]), 13)
        self.assertEqual(len(model["validation"]), 92)
        self.assertEqual(model["status"], "candidate")
        self.assertFalse(target["accepted"])
        self.assertNotIn("patches", target)
        self.assertEqual(source["frames"][0], original["frames"][0])
        recipe["estimates"][0]["allow_extrapolation"] = False
        with self.assertRaisesRegex(ValueError, "allow_extrapolation"): fit.fit(source, recipe)
        # Missing interior levels are interpolation and need no extrapolation permission.
        interior = by_key[("neutral", 1, 0, 0, 0)]; interior["accepted"] = False
        recipe["estimates"] = [{"shot": interior["shot"], "sources": [by_key[("neutral", v, 0, 0, 0)]["shot"] for v in (0, 2)], "reason": "Interior gap"}]
        _, audit = fit.review_frames(source, recipe)
        self.assertEqual(audit["estimates"][0]["method"], "linear_interpolation")

    def test_no_validation_donors_or_synthetic_validation(self):
        source = measurements()
        validation = next(f for f in source["frames"] if f["role"] == "validation")
        training = next(f for f in source["frames"] if f["role"] == "contrast")
        training["accepted"] = False
        recipe = {"schema": "lutlite-calibration-review-1", "estimates": [{"shot": training["shot"],
                  "sources": [validation["shot"], 1], "reason": "Test", "allow_extrapolation": True}]}
        with self.assertRaisesRegex(ValueError, "real training"): fit.fit(source, recipe)
        recipe["estimates"][0]["shot"] = validation["shot"]
        validation["accepted"] = False
        with self.assertRaisesRegex(ValueError, "rejected training"): fit.fit(source, recipe)
        recipe = {"schema": "lutlite-calibration-review-1", "baselines": [{"shot": validation["shot"], "reason": "Test"}]}
        with self.assertRaisesRegex(ValueError, "baseline"): fit.fit(source, recipe)

    def test_interactions_improve_unseen_combinations(self):
        source = measurements(interaction=True)
        model = fit.fit(source)
        old = model["scores"]["additive_validation"]["mean_mae_rgb8"]
        new = model["scores"]["validation"]["mean_mae_rgb8"]
        self.assertLess(new, old * .5)
        self.assertTrue(all(s["method"] == "pairwise_ridge" for s in model["styles"].values()))
        for style in model["styles"]:
            np.testing.assert_allclose(fit.predict(model, style, 0, 0, 0, 0), model["axis_model"]["styles"][style]["centre"], atol=1e-7)
        exact = fit.fit(measurements())
        self.assertTrue(all(s["method"] == "additive" for s in exact["styles"].values()))

    def test_outer_fold_excludes_target_and_all_repeats(self):
        source = measurements(interaction=True)
        before = fit.fit(source)
        target = next(f for f in source["frames"] if f["role"] == "validation")
        key = cal.signature(target["settings"])
        reference = next(r for r in before["validation"] if tuple(r["setting"]) == key)
        for patch in target["patches"]: patch["rgb"] = np.clip(np.array(patch["rgb"]) + .06, 0, 1).tolist()
        repeat = copy.deepcopy(target); repeat["shot"] = 1000; source["frames"].insert(-1, repeat)
        after = fit.fit(source)
        fold = next(r for r in after["validation"] if tuple(r["setting"]) == key)
        self.assertEqual(fold["method"], reference["method"])
        np.testing.assert_array_equal(fold["predicted_rgb"], reference["predicted_rgb"])
        self.assertEqual(set(fold["shots"]), {target["shot"], 1000})
        self.assertGreater(fold["mae_rgb8"], reference["mae_rgb8"])

    def test_recipe_binding_repeatability_and_quality_rejections(self):
        source = measurements()
        target = next(f for f in source["frames"] if f["role"] == "validation" and f["settings"][cal.STYLE] == "neutral")
        target.update(accepted=False, error="Patch spread")
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp); path = root / "measurements.json"; cal.save_json(path, source)
            recipe = root / "review.json"; cal.save_json(recipe, {"schema": "lutlite-calibration-review-1", "measurements_sha256": "wrong"})
            with self.assertRaisesRegex(ValueError, "SHA-256"): fit.run(path, recipe, root / "wrong")
            self.assertFalse((root / "wrong").exists())
            cal.save_json(recipe, {"schema": "lutlite-calibration-review-1", "measurements_sha256": cal.digest(path)})
            with contextlib.redirect_stdout(io.StringIO()):
                first = fit.run(path, recipe, root / "one")
                second = fit.run(path, recipe, root / "two")
            self.assertEqual(first, second)
            self.assertEqual(first["quality_rejections"][0]["shot"], target["shot"])
            self.assertTrue(first["axis_model"].get("missing_validation"))
            self.assertEqual(first["styles"]["neutral"]["expected_combinations"], 4)
            self.assertEqual(len(first["styles"]["neutral"]["missing_combinations"]), 1)
            self.assertEqual(first["status"], "candidate")
            self.assertTrue((root / "one/report.md").exists())
            self.assertEqual(json.loads((root / "one/profile.json").read_text()), json.loads((root / "two/profile.json").read_text()))
            with self.assertRaises(FileExistsError): fit.run(path, recipe, root / "one")
