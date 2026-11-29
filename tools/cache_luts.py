#!/usr/bin/env python3
"""Build SD-ready compiled LUTs and preview fits using the app's production code."""
import argparse
import os
from pathlib import Path
import shlex
import shutil
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[1]
JAVA_SOURCES = ('CameraCacheInfo', 'PreviewCache', 'StylePreview', 'NativePreviewProfile', 'LutFiles')


def java_tool(name):
    home = os.environ.get('JAVA_HOME')
    if home:
        return str(Path(home) / 'bin' / name)
    bundled = ROOT / 'vendor/toolchains/jdk-17/bin' / name
    return str(bundled) if bundled.is_file() else name


def build_tools(native):
    build = ROOT / 'out/pc-cache'
    classes = build / 'classes'
    classes.mkdir(parents=True, exist_ok=True)
    subprocess.run([java_tool('javac'), '--release', '7', '-Xlint:-options', '-encoding', 'UTF-8',
                    '-d', str(classes), *[str(ROOT / 'src/org/paulyang/pmcalutlite' / (name + '.java')) for name in JAVA_SOURCES],
                    str(ROOT / 'tools/CacheBuilder.java')], check=True)
    helper = build / 'cache-native'
    if native:
        compiler = shlex.split(os.environ.get('CXX', 'clang++' if shutil.which('clang++') else 'g++'))
        subprocess.run([*compiler, '-O2', '-std=c++11', '-pthread', str(ROOT / 'tools/cache_native.cpp'),
                        *[str(ROOT / 'native' / name) for name in ('core.cpp', 'lut_cache.cpp', 'preview_fit.cpp')],
                        '-o', str(helper)], check=True)
    return [java_tool('java'), '-Xmx256m', '-cp', str(classes), 'org.paulyang.pmcalutlite.CacheBuilder'], helper


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--camera-info', type=Path, help='SD LUTLITE/CONFIG/CAMERA.INF exported by the app')
    parser.add_argument('--luts', type=Path, help='directory containing .CUB/.CUBE files (nonrecursive)')
    parser.add_argument('--output', type=Path, help='destination LUTLITE/CACHE directory, or a staging directory')
    parser.add_argument('--binaries-only', action='store_true', help='compile CUBs only; no camera info needed')
    parser.add_argument('--inspect', type=Path, metavar='CAMERA.INF', help='display and validate exported camera info')
    args = parser.parse_args()
    if args.inspect:
        if args.camera_info or args.luts or args.output or args.binaries_only:
            parser.error('--inspect is used alone')
        command, _ = build_tools(False)
        return subprocess.run([*command, 'inspect', str(args.inspect.resolve())]).returncode
    if not args.luts or not args.output:
        parser.error('--luts and --output are required')
    if not args.binaries_only and not args.camera_info:
        parser.error('--camera-info is required unless --binaries-only is selected')
    if args.binaries_only and args.camera_info:
        parser.error('--binaries-only does not use --camera-info')
    if not args.luts.is_dir():
        parser.error('--luts must be a directory')
    # Include the app's built-in LUT even when it is not present in the SD library.
    luts = [ROOT / 'android-assets/SLNEON.CUB']
    luts += sorted((path.resolve() for path in args.luts.iterdir()
                    if path.is_file() and path.suffix.lower() in ('.cub', '.cube')), key=lambda p: (p.name.lower(), p.name))
    command, helper = build_tools(True)
    return subprocess.run([*command, 'build', str(args.camera_info.resolve()) if args.camera_info else '-',
                           str(helper), str(args.output.resolve()), *map(str, luts)]).returncode


if __name__ == '__main__':
    try:
        sys.exit(main())
    except (OSError, subprocess.CalledProcessError) as error:
        print('Cache builder failed: ' + str(error), file=sys.stderr)
        sys.exit(1)
