#!/usr/bin/env python3
"""Reproduce the curated LUT copies from pinned upstream revisions (network required)."""
import hashlib
import json
from pathlib import Path
from urllib.parse import quote
from urllib.request import urlopen

ROOT = Path(__file__).resolve().parents[1]
SETS = [
    ('slaycamera/luts', 'a1709044efe115640dde1dee17d4185fc059af0d', 'CC BY 4.0', [
        ('luts/slay-01-amber.cube', 'SLAMBER', 'slay Amber', 'Warm highlights and gentle golden-hour contrast.'),
        ('luts/slay-02-fade.cube', 'SLFADE', 'slay Fade', 'Lifted blacks, muted colour and soft highlights.'),
        ('luts/slay-03-neon.cube', 'SLNEON', 'slay Neon', 'Cyan shadows, magenta highlights and night-city contrast.'),
        ('luts/slay-04-film.cube', 'SLFILM', 'slay Film', 'Deep contrast, teal shadows and warm skin tones.'),
        ('luts/slay-05-portrait.cube', 'SLPORTR', 'slay Portrait', 'Warm skin, gentle contrast and soft highlights.')]),
    ('darkyboys/gtgluts', '200a50cbe4e07ce5ceef3774f381edb770048bf4', 'CC0 1.0', [
        ('GTG Entry Level Skin Separator.cube', 'GTGSKIN', 'GTG Entry Level Skin Separator', 'Entry-level skin separation look by darkyboys.'),
        ('GTG Skin Warmer V2.cube', 'GTGWARM2', 'GTG Skin Warmer V2', 'Skin-warming look, version 2, by darkyboys.'),
        ('GTG Skin Warmer V2_1.cube', 'GTGWARM', 'GTG Skin Warmer V2.1', 'Skin-warming look, version 2.1, by darkyboys.'),
        ('GTG Skin Warmer V2_1 Teal Base.cube', 'GTGTEAL', 'GTG Skin Warmer V2.1 Teal Base', 'Skin-warming look with a teal base by darkyboys.'),
        ('GTG Skin Warmer V2_1 Teal Base XT.cube', 'GTGTEALX', 'GTG Skin Warmer V2.1 Teal Base XT', 'Extended teal-base skin-warming variant by darkyboys.')])]


def fetch(repo, revision, name):
    return urlopen('https://raw.githubusercontent.com/' + repo + '/' + revision + '/' + quote(name)).read()


def main():
    records = []
    for repo, revision, licence, files in SETS:
        directory = ROOT / 'optional-luts' / ('slay' if repo.startswith('slay') else 'gtg')
        directory.mkdir(parents=True, exist_ok=True)
        for upstream, local in [('LICENSE', 'LICENSE.TXT'), ('README.md', 'UPSTREAM.TXT')]:
            (directory / local).write_bytes(fetch(repo, revision, upstream))
        for original, stem, title, comment in files:
            raw = fetch(repo, revision, original)
            # Change metadata only; preserve every numeric row and upstream comment.
            text = '\n'.join(line for line in raw.decode('utf-8-sig').splitlines()
                             if not line.strip().startswith('TITLE')) + '\n'
            text = ('# ' + comment + '\nTITLE "' + title + '"\n# ' + repo + ' / ' + licence +
                    '\n# Renamed and metadata edited by Paul Yang; numeric table unchanged.\n' + text)
            data = text.encode('utf-8')
            file = directory / (stem + '.CUB')
            file.write_bytes(data)
            records.append(dict(path=str(file.relative_to(ROOT)), upstream=original, repository=repo,
                                revision=revision, license=licence, title=title,
                                upstream_sha256=hashlib.sha256(raw).hexdigest(), sha256=hashlib.sha256(data).hexdigest()))
            if stem == 'SLNEON':
                (ROOT / 'android-assets/SLNEON.CUB').write_bytes(data)
    (ROOT / 'optional-luts/SOURCES.json').write_text(json.dumps(records, indent=2) + '\n')


if __name__ == '__main__':
    main()
