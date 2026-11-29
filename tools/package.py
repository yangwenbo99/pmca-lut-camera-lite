#!/usr/bin/env python3
"""Prepare explicitly selected GPL sources and verify the independent M1 APK."""
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import zipfile

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT
BUILD = Path(sys.argv[2]).resolve()
GALLERY_MODE = os.environ.get('GALLERY_MODE', 'embedded')
assert GALLERY_MODE in ('sony', 'embedded'), 'GALLERY_MODE must be sony or embedded'
VERSION = '0.1.54-live7-' + GALLERY_MODE
APK = ROOT / ('dist/PMCALutCameraLite-' + VERSION + '.apk')
PACKAGE = 'org.paulyang.pmcalutlite'
REUSED = [ROOT / 'capture-test/src/org/paulyang/capturetest' / (n + '.java')
          for n in ('Exit', 'Journal', 'LogWriter')]
REUSED += [ROOT / 'android/platform/SonyGraphicsPrecision.java', ROOT / 'android/capture/CaptureMemoryMap.java']
REUSED += [ROOT / 'android/storage/JpegPreview.java']
CONTROLS = ('ParameterDriver', 'ManualExposure', 'NativeSettings', 'FocusControls', 'ControlLayout',
            'SonyControlAssignments', 'SonyCameraFunctions', 'CameraExposureDriver', 'CameraControlDriver',
            'CameraInputs', 'FocusMagnifier', 'CameraFocusMagnifier', 'CaptureStoreEvents', 'FocusFeedback')
REUSED += [ROOT / 'android/capture' / (n + '.java') for n in CONTROLS]
MAPS = [e for e in json.loads((ROOT / 'config/capture-maps.json').read_text())['maps']
        if e['asset'] in ('MAP6.BIN', 'MAP24R1.BIN')]


def catalog():
    return ''.join('\t'.join(str(e[k]) for k in ('memory', 'pixels', 'revision', 'filename', 'asset', 'size', 'sha256')) + '\n'
                   for e in MAPS).encode('utf-8')


def library(entry):
    return 'lib' + entry['asset'][:-4] + '.so'


def digest(data):
    return hashlib.sha256(data).hexdigest()


def prepare():
    generated = BUILD / 'generated'
    generated.mkdir(parents=True, exist_ok=True)
    (generated / 'GalleryBuild.java').write_text('package ' + PACKAGE + ';\nfinal class GalleryBuild {\n'
        + '    static final boolean SONY=' + str(GALLERY_MODE == 'sony').lower() + ';\n'
        + '    static final String VERSION="' + VERSION + '";\n}\n')
    for path in REUSED:
        text = path.read_text().replace('package org.paulyang.capturetest;', 'package ' + PACKAGE + ';')
        text = text.replace('package io.github.englandlobster.lutcamera;', 'package ' + PACKAGE + ';')
        text = text.replace('capture-test-log', 'lite-log')
        (generated / path.name).write_text(text)
    native = [ROOT / 'native' / n for n in (
        'core.cpp', 'core.hpp', 'lut_cache.cpp', 'uyvy.cpp', 'uyvy.hpp', 'preview_fit.cpp', 'preview_fit.hpp',
        'device_memory.cpp', 'device_memory_api.hpp', 'device_memory_span.hpp', 'review_argb.hpp')]
    files = REUSED + native + list((APP / 'src').rglob('*.java'))
    files += [APP / 'AndroidManifest.xml', APP / 'native/CMakeLists.txt', APP / 'build.sh', Path(__file__).resolve(), ROOT / 'config/capture-maps.json']
    files += [ROOT / 'android-assets/SLNEON.CUB', ROOT / 'android-assets/SAMPLE.JPG', ROOT / 'android-assets/A7II.CAL',
              ROOT / 'config/A7II.json', ROOT / 'config/A7II-FIT.json', ROOT / 'config/A7II-RUN0003.review.json',
               ROOT / 'tools/export_calibration.py', ROOT / 'tools/calibrate.py', ROOT / 'tools/fit_calibration.py',
               ROOT / 'tools/cache_luts.py', ROOT / 'tools/CacheBuilder.java', ROOT / 'tools/cache_native.cpp']
    baseline = list((ROOT / 'capture-test/src').rglob('*.java'))
    head = subprocess.run(['git', 'rev-parse', '--verify', 'HEAD'], cwd=ROOT, text=True, capture_output=True)
    metadata = {
        'package': PACKAGE, 'source_commit': head.stdout.strip() if head.returncode == 0 else None,
        'gallery_mode': GALLERY_MODE, 'version_name': VERSION,
        'note': 'File hashes identify working-tree inputs; commit alone does not include uncommitted sources.',
        'sources': {str(p.relative_to(ROOT)): digest(p.read_bytes()) for p in sorted(files)},
        'capture_test_baseline': {str(p.relative_to(ROOT)): digest(p.read_bytes()) for p in sorted(baseline)},
        'transform': 'Reused Java package renamed; LogWriter thread name changed. Original GPL native sources compiled with JNI symbol aliases.',
    }
    (BUILD / 'SOURCES.json').write_text(json.dumps(metadata, indent=2) + '\n')
    # Reuse existing behavioural tests against the actual relocated log classes.
    for n in ('JournalTest', 'LogWriterTest'):
        text = (ROOT / 'capture-test/tests' / (n + '.java')).read_text().replace('org.paulyang.capturetest', PACKAGE)
        (generated / (n + '.java')).write_text(text)
    text = (ROOT / 'tests/ManualExposureTest.java').read_text().replace('io.github.englandlobster.lutcamera', PACKAGE)
    (generated / 'ManualExposureTest.java').write_text(text)


def assets():
    assert {e['asset'] for e in MAPS} == {'MAP6.BIN', 'MAP24R1.BIN'}
    maps = {}
    for entry in MAPS:
        data = (ROOT / entry['path']).read_bytes()
        assert len(data) == entry['size']
        assert not data.startswith(b'\x7fELF')  # Configuration data, not Sony executable code.
        maps[library(entry)] = data
    lut = (ROOT / 'android-assets/SLNEON.CUB').read_bytes()
    return maps, lut


def pack():
    maps, lut = assets()
    with zipfile.ZipFile(BUILD / 'unsigned.apk', 'a', compression=zipfile.ZIP_DEFLATED) as z:
        z.write(BUILD / 'dex/classes.dex', 'classes.dex')
        for name in ('LICENSE', 'THIRD_PARTY_NOTICES.md', 'ASSET_LICENSES.md'):
            z.write(ROOT / name, 'assets/' + name)
        z.write(APP / 'docs/M1_BUILD.md', 'assets/M1_BUILD.txt')
        z.write(APP / 'docs/PROVENANCE.md', 'assets/PROVENANCE.txt')
        z.write(BUILD / 'SOURCES.json', 'assets/SOURCES.json')
        z.write(Path(os.environ['ANDROID_NDK']) / 'sources/cxx-stl/gnu-libstdc++/4.9/NOTICE', 'assets/GNU-STL-NOTICE.txt')
        z.writestr('assets/SLNEON.CUB', lut)
        z.write(ROOT / 'android-assets/SAMPLE.JPG', 'assets/SAMPLE.JPG')
        z.write(ROOT / 'android-assets/A7II.CAL', 'assets/A7II.CAL')
        z.write(ROOT / 'optional-luts/slay/LICENSE.TXT', 'assets/SLAYLIC.TXT')
        z.write(ROOT / 'optional-luts/slay/UPSTREAM.TXT', 'assets/SLAYINFO.TXT')
        z.writestr('assets/CAPMAP.TXT', catalog())
        for abi in ('armeabi', 'armeabi-v7a'):
            z.write(ROOT / ('out/lut-lite/native-' + abi) / 'libpmcalutlite.so', 'lib/' + abi + '/libpmcalutlite.so')
            for name, data in maps.items():
                z.writestr('lib/' + abi + '/' + name, data)


def verify():
    bt = Path(os.environ['ANDROID_SDK']) / 'build-tools/36.0.0'
    host = {'linux': 'linux-x86_64', 'darwin': 'darwin-x86_64'}[sys.platform]
    elf = Path(os.environ['ANDROID_NDK']) / ('toolchains/arm-linux-androideabi-4.9/prebuilt/' + host + '/bin/arm-linux-androideabi-readelf')
    maps, lut = assets()
    with zipfile.ZipFile(APK) as z:
        assert z.testzip() is None
        dex = z.read('classes.dex')
        assert dex[:8] == b'dex\n035\0'
        assert z.read('assets/SLNEON.CUB') == lut
        assert z.read('assets/SAMPLE.JPG') == (ROOT / 'android-assets/SAMPLE.JPG').read_bytes()
        assert z.read('assets/A7II.CAL') == (ROOT / 'android-assets/A7II.CAL').read_bytes()
        assert {n for n in z.namelist() if n.lower().endswith(('.cub', '.cube'))} == {'assets/SLNEON.CUB'}
        assert not any(n.startswith('optional-luts/') for n in z.namelist())
        assert z.read('assets/SLAYLIC.TXT') == (ROOT / 'optional-luts/slay/LICENSE.TXT').read_bytes()
        assert z.read('assets/CAPMAP.TXT') == catalog()
        assert z.read('assets/SOURCES.json') == (BUILD / 'SOURCES.json').read_bytes()
        assert {n for n in z.namelist() if n.startswith('lib/')} == {
            'lib/' + a + '/' + n for a in ('armeabi', 'armeabi-v7a') for n in ['libpmcalutlite.so', *maps]}
        assert not any(s in dex for s in (b'com/sony/imaging/app/', b'PreJpegProbeActivity', b'startDirectShutter', b'org/paulyang/capturetest/'))
        for abi, arch in (('armeabi', 'v5TE'), ('armeabi-v7a', 'v7')):
            for name, data in maps.items():
                assert z.read('lib/' + abi + '/' + name) == data
            native = z.read('lib/' + abi + '/libpmcalutlite.so')
            assert native[:5] == b'\x7fELF\x01' and native[18:20] == b'\x28\0'
            directory = ROOT / ('out/lut-lite/native-' + abi)
            symbols = subprocess.check_output([str(elf), '-Ws', str(directory / 'libpmcalutlite.so')], text=True)
            for method in ('devicePreflight', 'prepareDeviceLutBudget', 'deviceLutLoadInfo', 'deviceInfo', 'deviceLutCached', 'deviceLutArgb', 'applyLutArgb', 'fitPreview', 'releaseDeviceLut'):
                assert 'Java_org_paulyang_pmcalutlite_LutNative_' + method in symbols
            objects = list(directory.glob('CMakeFiles/pmcalutlite.dir/**/*.o'))
            assert len(objects) == 5
            attrs = subprocess.check_output([str(elf), '-A', *map(str, objects)], text=True)
            assert set(re.findall(r'Tag_CPU_arch: (\S+)', attrs)) == {arch}
            assert 'Advanced_SIMD' not in attrs
    badging = subprocess.check_output([str(bt / 'aapt2'), 'dump', 'badging', str(APK)], text=True)
    assert "name='" + PACKAGE + "'" in badging
    assert "versionCode='55'" in badging and "versionName='" + VERSION + "'" in badging
    assert re.search(r"(?:minSdkVersion|sdkVersion):'10'", badging)
    manifest = subprocess.check_output([str(bt / 'aapt2'), 'dump', 'xmltree', str(APK), '--file', 'AndroidManifest.xml'], text=True)
    assert re.search(r'android:debuggable[^\n]*=false', manifest)
    assert re.findall(r'android:name[^\n]*="(\.[^"]*Activity)"', manifest) == ['.CaptureActivity', '.GalleryActivity']
    sha = digest(APK.read_bytes())
    APK.with_suffix('.apk.sha256').write_text(sha + '  ' + APK.name + '\n')
    report = {'apk': str(APK.relative_to(ROOT)), 'sha256': sha, 'bytes': APK.stat().st_size,
              'package': PACKAGE, 'min_sdk': 10, 'dex': '035', 'debuggable': False,
              'camera_tested': False, 'real_capture_tested': False, 'ui_benchmarked': False,
              'maps': MAPS, 'lut': 'slay Neon', 'baseline': 'Capture Test 0.4',
              'sources': json.loads((BUILD / 'SOURCES.json').read_text())}
    APK.with_suffix('.json').write_text(json.dumps(report, indent=2) + '\n')
    print('PASS APK: independent package, DEX035, minSDK10, ARMv5/v7, JNI, packaged assets, release manifest')
    print(APK.relative_to(ROOT), APK.stat().st_size, sha)


{'prepare': prepare, 'pack': pack, 'verify': verify}[sys.argv[1]]()
