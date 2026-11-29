#!/usr/bin/env python3
"""End-to-end desktop cache generation and acceptance by the actual app readers."""
import hashlib
from pathlib import Path
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / 'tools'))
from cache_luts import java_tool


def run(command, expected=0):
    result = subprocess.run(list(map(str, command)), cwd=ROOT, text=True, capture_output=True)
    if result.returncode != expected:
        raise AssertionError(result.stdout + result.stderr)
    return result.stdout


build = Path(sys.argv[1]).resolve()
card = build / 'offload-card'
luts = card / 'LUTLITE/LUTS'
luts.mkdir(parents=True)
identity = luts / 'IDENTITY.CUB'
identity.write_text('LUT_3D_SIZE 2\n' + ''.join(f'{r} {g} {b}\n' for b in range(2) for g in range(2) for r in range(2)))
domain = luts / 'DOMAIN.cube'
domain.write_text('LUT_3D_SIZE 2\nDOMAIN_MIN -0.1 0.1 0\nDOMAIN_MAX 0.9 1.1 1\n' +
                  ''.join(f'{r * 1.2 - .1} {g * .8} {b * .7 + .2}\n' for b in range(2) for g in range(2) for r in range(2)))
app = [java_tool('java'), '-Xmx24m', '-cp', build / 'pipeline-tests', 'org.paulyang.pmcalutlite.OffloadCacheTest']
print(run([*app, 'export', card]), end='')
info = card / 'LUTLITE/CONFIG/CAMERA.INF'
cache = card / 'LUTLITE/CACHE'
command = [sys.executable, ROOT / 'tools/cache_luts.py', '--camera-info', info, '--luts', luts, '--output', cache]
output = run(command)
assert output.count('binary generated') == 3 and output.count('matrix generated') == 3 and output.count('styles generated') == 3, output
print(run([*app, 'verify', card]), end='')
# Reuse the freshly built host tools, avoiding repeated compiler work in the test.
host = [java_tool('java'), '-Xmx256m', '-cp', ROOT / 'out/pc-cache/classes', 'org.paulyang.pmcalutlite.CacheBuilder']
native = ROOT / 'out/pc-cache/cache-native'
sources = [ROOT / 'android-assets/SLNEON.CUB', domain, identity]
batch = [*host, 'build', info, native, cache, *sources]
output = run(batch)
assert output.count('binary reused') == 3 and output.count('matrix reused') == 3 and output.count('styles reused') == 3, output
assert 'ILCE-7M2' in run([*host, 'inspect', info])
# Invalid LUTs are reported, while valid inputs still complete.
bad = luts / 'BAD.CUB'
bad.write_text('LUT_3D_SIZE 2\n0 0 0\n')
output = run([*batch, bad], expected=1)
assert 'Completed: 3 / failed: 1' in output
bad.unlink()
# Cached identities and payloads are checked; an interrupted/corrupt file is rebuilt.
binary = cache / (hashlib.sha256(identity.read_bytes()).hexdigest()[:8].upper() + '.BIN')
binary.write_bytes(b'broken')
next((cache / 'STYLES').glob('*.FIT')).write_bytes(b'broken')
next((cache / 'MATRIX').glob('*.FIT')).write_bytes(b'broken')
output = run(batch)
assert output.count('binary generated') == 1 and output.count('matrix generated') == 1 and output.count('styles generated') == 1, output
print(run([*app, 'verify', card]), end='')
only = build / 'offload-binaries'
output = run([*host, 'build', '-', native, only, *sources])
assert output.count('binary generated') == 3 and not (only / 'STYLES').exists() and not (only / 'MATRIX').exists()
# Real native compiled-cache loader: exact numeric representation and image output.
verifier = build / 'offload-native-test'
subprocess.run(['clang++', '-O2', '-std=c++11', '-pthread', str(ROOT / 'tests/offload_native.cpp'),
                str(ROOT / 'native/core.cpp'), str(ROOT / 'native/lut_cache.cpp'), '-o', str(verifier)], check=True)
for source in sources:
    digest = hashlib.sha256(source.read_bytes()).hexdigest()
    print(run([verifier, source, cache / (digest[:8].upper() + '.BIN'), digest]), end='')
    assert (cache / (digest[:8].upper() + '.BIN')).read_bytes() == (only / (digest[:8].upper() + '.BIN')).read_bytes()
print('PASS desktop utility: all cache formats, warm reuse, corrupt rebuild, invalid-input isolation and binaries-only output')
