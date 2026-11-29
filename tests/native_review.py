#!/usr/bin/env python3
"""Run the original fused-review numerical tests on generated LUTs in a private workdir."""
from pathlib import Path
import os
import subprocess
import sys

root = Path(__file__).resolve().parents[1]
work = Path(sys.argv[1]).resolve() / 'native-review'
fixtures = work / 'out/tests'
fixtures.mkdir(parents=True, exist_ok=True)
for name, size, colour in [('ID33.CUB', 33, False), ('COLOR17.CUB', 17, True)]:
    with (fixtures / name).open('w') as out:
        out.write('LUT_3D_SIZE %d\n' % size)
        for b in range(size):
            for g in range(size):
                for r in range(size):
                    rgb = (r / (size - 1), g / (size - 1), b / (size - 1))
                    if colour:
                        rgb = (rgb[0] ** 1.2, rgb[1] ** 0.9, rgb[2] ** 1.1)
                    out.write('%.9f %.9f %.9f\n' % rgb)
binary = work / 'review-tests'
sources = [root / 'native' / name for name in ('core.cpp', 'uyvy.cpp', 'uyvy_tests.cpp')]
subprocess.run(['clang++', '-O2', '-std=c++11', '-pthread', *map(str, sources), '-o', str(binary)], check=True)
subprocess.run([str(binary)], cwd=work, check=True)
preview_binary = work / 'preview-fit-tests'
subprocess.run(['clang++', '-O2', '-std=c++11', '-pthread', str(root / 'tests/native_preview.cpp'),
                str(root / 'native/core.cpp'), str(root / 'native/preview_fit.cpp'), '-o', str(preview_binary)], check=True)
profile = work / 'PREVIEW.TXT'
subprocess.run([str(preview_binary), str(fixtures / 'ID33.CUB'), str(fixtures / 'COLOR17.CUB'), str(profile)], check=True)
classes = Path(sys.argv[1]).resolve() / 'pure-tests'
subprocess.run(['javac', '--release', '7', '-Xlint:-options', '-d', str(classes),
                str(root / 'src/org/paulyang/pmcalutlite/NativePreviewProfile.java'), str(root / 'tests/MatrixProfileTest.java')], check=True)
subprocess.run(['java', '-Xmx24m', '-cp', str(classes), 'org.paulyang.pmcalutlite.MatrixProfileTest', str(profile)], check=True)
tests = Path(__file__).resolve().parent
jdk = Path(os.environ['JAVA_HOME'])
cache_binary = work / 'cache-tests'
link = ['-Wl,-dead_strip'] if sys.platform == 'darwin' else ['-Wl,--gc-sections', '-ldl']
subprocess.run(['clang++', '-O2', '-std=c++11', '-pthread', '-ffunction-sections', '-fdata-sections',
                '-I' + str(tests / 'native-stubs'), '-I' + str(jdk / 'include'),
                '-I' + str(jdk / 'include' / ('darwin' if sys.platform == 'darwin' else 'linux')),
                str(tests / 'native_cache.cpp'), str(root / 'native/core.cpp'),
                str(root / 'native/lut_cache.cpp'), str(root / 'native/uyvy.cpp'),
                *link, '-o', str(cache_binary)], check=True)
subprocess.run([str(cache_binary), str(fixtures / 'COLOR17.CUB'), str(work),
                *map(str, sorted((root / 'optional-luts').rglob('*.CUB')))], check=True)
