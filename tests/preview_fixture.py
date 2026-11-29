"""Independent Python predictions for Java's production binary reader and evaluator."""
import itertools
import json
from pathlib import Path
import random
import struct
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from tools import calibrate as cal
from tools.export_calibration import export
from tools.fit_calibration import predict


def generate(directory):
    directory = Path(directory)
    export('config/A7II.json', directory / 'LEGACY.CAL')
    profile = json.loads(Path('config/A7II-FIT.json').read_text())
    rng = random.Random(20261129)
    rows = []
    for style in profile['styles']:
        tonal = style in cal.TONAL_STYLES
        cases = {(0, 0, 0, 0)}
        for axis, limit in enumerate((3, 0 if tonal else 3, 7, 7)):
            for level in range(-limit, limit + 1):
                values = [0, 0, 0, 0]; values[axis] = level; cases.add(tuple(values))
        cases.update(itertools.product((-3, 3), (0,) if tonal else (-3, 3), (-7, 7), (-7, 7)))
        for _ in range(20): cases.add((rng.randint(-3, 3), 0 if tonal else rng.randint(-3, 3), rng.randint(-7, 7), rng.randint(-7, 7)))
        for values in sorted(cases): rows.append((style, values, predict(profile, style, *values)))
    with (directory / 'PREDICT.BIN').open('xb') as out:
        def text(value):
            value = value.encode('ascii'); out.write(struct.pack('>H', len(value))); out.write(value)
        out.write(b'LTPRED01'); text(cal.digest('config/A7II-FIT.json')); out.write(struct.pack('>i', len(rows)))
        for style, values, prediction in rows:
            text(style); out.write(struct.pack('>4i', *values)); out.write(struct.pack('>72f', *prediction.ravel()))


if __name__ == '__main__':
    generate(sys.argv[1])
