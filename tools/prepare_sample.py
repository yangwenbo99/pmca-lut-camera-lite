#!/usr/bin/env python3
"""Make the display-sized, attributed derivative; requires the owner's local JPEG."""
from pathlib import Path
from PIL import Image, ImageOps

root = Path(__file__).resolve().parents[1]
with Image.open(root / 'tmp/_DSC8044.JPG') as source:
    image = ImageOps.exif_transpose(source).convert('RGB')
    image.thumbnail((640, 480), Image.Resampling.LANCZOS)
    exif = Image.Exif()
    exif[315] = 'Paul Yang'
    exif[33432] = 'Paul Yang; CC BY-NC-SA 4.0; https://creativecommons.org/licenses/by-nc-sa/4.0/'
    exif[270] = 'Resized from _DSC8044.JPG for PMCA LUT Camera Lite LUT previews.'
    image.save(root / 'android-assets/SAMPLE.JPG', quality=90, exif=exif)
