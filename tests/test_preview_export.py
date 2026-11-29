import copy
import json
from pathlib import Path
import struct
import tempfile
import unittest

from tools.export_calibration import export

ROOT = Path(__file__).resolve().parents[1]


class ExportTest(unittest.TestCase):
    def test_bundled_reproducible(self):
        with tempfile.TemporaryDirectory() as directory:
            output = Path(directory) / 'CAMERA.CAL'
            export(ROOT / 'config/A7II-FIT.json', output)
            self.assertEqual(output.read_bytes(), (ROOT / 'android-assets/A7II.CAL').read_bytes())
            with self.assertRaises(FileExistsError):
                export(ROOT / 'config/A7II-FIT.json', output)

    def test_reject_invalid_without_partial_output(self):
        original = json.loads((ROOT / 'config/A7II.json').read_text())
        for change in (lambda p: p.update(status='rejected'), lambda p: p.update(issues=['unstable']),
                       lambda p: p.update(colour_space='Adobe RGB'),
                       lambda p: p['baseline'][0].__setitem__(0, float('nan')),
                       lambda p: p['styles']['standard']['contrast'].pop('-3')):
            profile = copy.deepcopy(original)
            change(profile)
            with tempfile.TemporaryDirectory() as directory:
                source, output = Path(directory) / 'source.json', Path(directory) / 'CAMERA.CAL'
                source.write_text(json.dumps(profile))
                with self.assertRaises((ValueError, KeyError)):
                    export(source, output)
                self.assertFalse(output.exists())

    def test_binary_values_match_source(self):
        profile = json.loads((ROOT / 'config/A7II.json').read_text())
        with tempfile.TemporaryDirectory() as directory:
            output = Path(directory) / 'LEGACY.CAL'; export(ROOT / 'config/A7II.json', output); data = output.read_bytes()
        position = 8
        def text():
            nonlocal position
            length, = struct.unpack_from('>H', data, position)
            position += 2
            value = data[position:position + length].decode('ascii')
            position += length
            return value
        def patches(expected):
            nonlocal position
            values = struct.unpack_from('>72f', data, position)
            position += 288
            for a, b in zip(values, (v for rgb in expected for v in rgb)):
                self.assertAlmostEqual(a, b, places=7)
        self.assertEqual(data[:8], b'LTCAL001')
        text(); self.assertEqual(text(), profile['camera']); text()
        patches(profile['baseline'])
        count, = struct.unpack_from('>i', data, position); position += 4
        self.assertEqual(count, len(profile['styles']))
        for name, style in profile['styles'].items():
            self.assertEqual(text(), name); patches(style['centre'])
            for axis in ('contrast', 'saturation'):
                for level in range(-3, 4): patches(style[axis][str(level)])
        for axis in ('wb_ab', 'wb_gm'):
            for level in range(-7, 8): patches(profile[axis][str(level)])
        self.assertEqual(position, len(data))

    def test_fitted_binary_values_match_source(self):
        profile = json.loads((ROOT / 'config/A7II-FIT.json').read_text())
        axis = profile['axis_model']; data = (ROOT / 'android-assets/A7II.CAL').read_bytes(); position = 8
        def text():
            nonlocal position
            length, = struct.unpack_from('>H', data, position); position += 2
            value = data[position:position + length].decode('ascii'); position += length; return value
        def byte():
            nonlocal position
            value = data[position]; position += 1; return value
        def patches(expected):
            nonlocal position
            actual = struct.unpack_from('>72f', data, position); position += 288
            for a, b in zip(actual, (v for row in expected for v in row)): self.assertAlmostEqual(a, b, places=7)
        self.assertEqual(data[:8], b'LTCAL002'); text(); self.assertEqual(text(), profile['camera'])
        self.assertEqual(text(), 'candidate_for_camera_test'); patches(axis['baseline'])
        count, = struct.unpack_from('>i', data, position); position += 4; self.assertEqual(count, 13)
        for name, style in axis['styles'].items():
            self.assertEqual(text(), name); active = byte(); self.assertEqual(bool(active), style['saturation_active'])
            patches(style['centre'])
            for key in ('contrast', 'saturation'):
                for level in ((0,) if key == 'saturation' and not active else range(-3, 4)): patches(style[key][str(level)])
            tonal = name in ('mono', 'sepia'); patches(style['centre'] if tonal else axis['baseline'])
            for key in ('wb_ab', 'wb_gm'):
                for level in range(-7, 8): patches((style if tonal else axis)[key][str(level)])
            interaction = byte(); model = profile['styles'][name]
            self.assertEqual(bool(interaction), model['method'] == 'pairwise_ridge')
            if interaction:
                for weights in model['coefficients']: patches(weights)
        self.assertEqual(position, len(data))

    def test_invalid_fitted_model_has_no_partial_output(self):
        original = json.loads((ROOT / 'config/A7II-FIT.json').read_text())
        changes = (lambda p: p.update(status='rejected'), lambda p: p.update(feature_scales=[1, 1, 1, 1]),
                   lambda p: p['styles'].pop('mono'),
                   lambda p: p['styles']['standard']['coefficients'][0][0].__setitem__(0, float('nan')),
                   lambda p: p['styles']['neutral']['coefficients'][0][0].__setitem__(0, .1),
                   lambda p: p['axis_model']['styles']['mono']['wb_ab'].pop('-7'),
                   lambda p: p['axis_model']['styles']['mono'].update(wb_source='standard'),
                   lambda p: p['axis_model']['styles']['mono'].update(saturation_active='false'))
        for change in changes:
            profile = copy.deepcopy(original); change(profile)
            with tempfile.TemporaryDirectory() as directory:
                source, output = Path(directory) / 'source.json', Path(directory) / 'CAMERA.CAL'
                source.write_text(json.dumps(profile))
                with self.assertRaises((ValueError, KeyError)): export(source, output)
                self.assertFalse(output.exists())
