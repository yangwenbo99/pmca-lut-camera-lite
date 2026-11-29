#!/usr/bin/env python3
"""Rebuild the manual's SVG schematics from the app's original icon geometry.

References: CameraIcon.java, CameraIconRail.java, CameraReadoutView.java,
ReadoutLayout.java and ViewfinderOverlay.java. These are explanatory drawings,
not captured camera screens. No Sony artwork is used.
"""
from html import escape
from pathlib import Path
import math

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / 'docs/figures'
INK, MUTED, BLUE = '#183f62', '#526174', '#006c82'
SCREEN, WHITE, YELLOW, GREEN, ORANGE = '#18242e', '#eeeeee', '#ffff40', '#40ff60', '#ffaa40'


def text(x, y, value, size=20, color=INK, anchor='start', weight='normal'):
    return f'<text x="{x}" y="{y}" fill="{color}" font-size="{size}" text-anchor="{anchor}" font-weight="{weight}">{escape(value)}</text>'


def lines(x, y, values, size=18, color=MUTED, step=27):
    return ''.join(text(x, y + i * step, value, size, color) for i, value in enumerate(values))


def rect(x, y, w, h, fill='none', stroke='none', radius=0):
    return f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{radius}" fill="{fill}" stroke="{stroke}"/>'


def line(x1, y1, x2, y2, color=WHITE, width=1.6):
    return f'<path d="M{x1} {y1} L{x2} {y2}" fill="none" stroke="{color}" stroke-width="{width}"/>'


def circle(x, y, r, fill='none', stroke=WHITE):
    return f'<circle cx="{x}" cy="{y}" r="{r}" fill="{fill}" stroke="{stroke}"/>'


def icon(kind, x, y, size=60, state=None):
    """32-unit paths match CameraIcon; text baselines are adjusted for SVG fonts."""
    p = ''
    if kind == 'mode':
        label = state or 'PASM'
        size_text = 8 if len(label) > 1 else 18
        p = circle(16, 16, 13) + line(16, 1, 16, 5) + text(16, 16 + size_text * .35, label, size_text, WHITE, 'middle')
    elif kind == 'focus':
        path = '<path d="M4 12 V4 H12" fill="none" stroke="#eeeeee"/>'
        p = ''.join(f'<g transform="rotate({a} 16 16)">{path}</g>' for a in (0, 90, 180, 270))
        p += text(16, 20, state, 9 if len(state) > 3 else 11, WHITE, 'middle') if state else circle(16, 16, 3)
    elif kind == 'warning':
        p = '<path d="M16 2 L30 29 H2 Z" fill="none" stroke="#ffff40"/>'
        p += text(16, 23, '!', 20, YELLOW, 'middle')
    elif kind == 'hold':
        p = rect(0, 8, 32, 15, YELLOW) + text(16, 19, 'HOLD', 10, '#000000', 'middle')
    elif kind == 'wb':
        if state == 'daylight':
            p = circle(16, 16, 6) + ''.join(f'<g transform="rotate({a} 16 16)">{line(16, 2, 16, 6)}</g>' for a in range(0, 360, 45))
        elif state == 'cloudy':
            p = circle(9, 18, 6) + circle(17, 13, 8) + circle(25, 19, 5) + line(7, 25, 27, 25)
        elif state == 'shade':
            p = '<path d="M2 14 L13 4 L24 14 M24 18 L28 14 M24 24 L30 18 M24 30 L30 24" fill="none" stroke="#eeeeee"/>' + rect(6, 14, 14, 14, stroke=WHITE)
        elif state == 'bulb':
            p = circle(16, 12, 9) + rect(12, 21, 8, 7, stroke=WHITE) + line(13, 11, 16, 21) + line(19, 11, 16, 21)
        elif state == 'flash':
            p = '<path d="M20 2 L7 18 H18 L12 30" fill="none" stroke="#eeeeee"/>'
        else:
            p = rect(1, 5, 30, 22, stroke=WHITE) + text(16, 20, state or 'AWB', 9 if state and len(state) > 3 else 11, WHITE, 'middle')
    elif kind == 'aperture':
        p = circle(16, 16, 13) + ''.join(f'<g transform="rotate({a} 16 16)">{line(13, 10, 27, 10)}{line(13, 10, 10, 16)}</g>' for a in range(0, 360, 60))
    elif kind == 'iso':
        p = rect(2, 6, 28, 20, stroke=WHITE) + text(16, 20, 'ISO', 11, WHITE, 'middle')
    elif kind == 'lut':
        p = ''.join(rect(3 + a * 9, 3 + b * 9, 7, 7, stroke=WHITE) for b in range(3) for a in range(3))
    elif kind == 'save':
        p = rect(3, 6, 26, 21, stroke=WHITE) + circle(21, 12, 3) + line(5, 24, 12, 15) + line(12, 15, 22, 25)
    elif kind == 'bolt':
        p = '<path d="M18 2 L6 17 H13 L10 30 L26 12 H18 Z" fill="none" stroke="#eeeeee"/>'
    elif kind == 'settings':
        points = [(16 + math.cos(i * math.pi / 12) * (14 if i % 3 == 0 else 11), 16 + math.sin(i * math.pi / 12) * (14 if i % 3 == 0 else 11)) for i in range(24)]
        p = '<polygon points="' + ' '.join(f'{x:.3f},{y:.3f}' for x, y in points) + '" fill="none" stroke="#eeeeee"/>' + circle(16, 16, 4)
    else:
        raise ValueError(kind)
    return f'<g transform="translate({x} {y}) scale({size / 32})" stroke-width="1.6">{p}</g>'


def badge(x, y, number):
    return circle(x, y, 14, BLUE, '#ffffff') + text(x, y + 6, str(number), 17, '#ffffff', 'middle', 'bold')


def save(name, height, title, description, body):
    OUT.mkdir(parents=True, exist_ok=True)
    svg = f'''<svg xmlns="http://www.w3.org/2000/svg" width="1000" height="{height}" viewBox="0 0 1000 {height}" role="img" aria-labelledby="title desc">
<title id="title">{escape(title)}</title><desc id="desc">{escape(description)}</desc>
<g font-family="DejaVu Sans, sans-serif">{rect(0, 0, 1000, height, '#ffffff')}{body}</g>
</svg>
'''
    (OUT / name).write_text(svg)


def capture(x, y, wide=False):
    w, h = 600, 338 if wide else 400
    p = rect(x, y, w, h, SCREEN, radius=5)
    # Quiet schematic scene: guides remain distinct from subject detail.
    image_w = h * 1.5 if wide else w
    p += f'<path d="M{x} {y+h-28} V{y+h*.7} L{x+160} {y+h*.46} L{x+330} {y+h*.75} L{x+455} {y+h*.58} L{x+image_w} {y+h*.72} V{y+h-28}Z" fill="#233744"/>'
    p += text(x + 8, y + 20, 'Style ~ MAE 1.2 / p95 3.4 [chart24] / vivid / …', 15, WHITE)
    # Native 3:2 image on a wide LCD leaves unused area on the right.
    for a in (1, 2):
        p += line(x + image_w * a / 3, y + 29, x + image_w * a / 3, y + h - 28, '#80909a', .8)
        p += line(x, y + h * a / 3, x + image_w, y + h * a / 3, '#80909a', .8)
    p += rect(x + image_w / 2 - 35, y + h / 2 - 26, 70, 52, stroke='#c7d1d7')
    rail = x + w - 48 if wide else x
    for offset, kind, state in ((0, 'mode', 'A'), (48, 'wb', 'AWB'), (96, 'focus', 'AF-S')):
        p += icon(kind, rail + 6, y + 38 + offset, 36, state)
    p += icon('warning', rail + 10, y + 202, 28)
    p += rect(x + 150, y + h - 26, 150, 24, '#444400')
    for i, value in enumerate(('1/125', 'F2.8', 'ISO A 640', 'EV +0.7')):
        p += text(x + 75 + i * 150, y + h - 7, value, 20, YELLOW if i == 1 else WHITE, 'middle')
    # Numbered callouts belong to this guide, not the app UI.
    for n, bx, by, tx, ty in ((1, x-17, y+12, x+3, y+12), (2, rail+24, y-20, rail+24, y+34),
                             (3, x+image_w/2+69, y+h/2, x+image_w/2+36, y+h/2),
                             (4, x+300, y+h+24, x+300, y+h-2),
                             (5, rail+(70 if not wide else -22), y+215, rail+24, y+215)):
        p += line(bx, by, tx, ty, BLUE, 2) + badge(bx, by, n)
    return p


def layouts():
    p = text(28, 36, 'Where to look on the capture screen', 28, INK, weight='bold')
    p += text(28, 66, 'Schematic • example values • numbered markers are guide annotations', 17, MUTED)
    p += text(50, 105, 'Narrower display: left icon rail', 21, INK, weight='bold') + capture(50, 145)
    p += text(50, 623, 'Wide display / legacy fallback: right rail', 21, INK, weight='bold') + capture(50, 665, True)
    for number, y, label, detail in (
        (1, 155, 'Status line', ['Mode, fit error, LUT and stage.', 'Long text can be truncated.']),
        (2, 287, 'Camera state icons', ['Top to bottom: mode, WB,', 'then focus mode.']),
        (3, 419, 'AF region and guides', ['Markers follow the image area,', 'not the whole screen border.']),
        (4, 551, 'Exposure readouts', ['Shutter · aperture · ISO · EV.', 'Yellow = current dial target.']),
        (5, 683, 'Style-baseline warning', ['Triangle appears below the rail', 'when style-preview baseline', 'differs or cannot be verified.']),
    ):
        p += badge(697, y-7, number) + text(721, y, label, 19, INK, weight='bold') + lines(687, y+34, detail, 17, step=25)
    p += lines(687, 846, ['Rail side follows display/API', 'geometry, not preview mode.', '', 'HOLD and AF feedback are', 'shown separately in the key.', '', 'Illustration uses a 3:2 scene;', '16:9 live view is centred.'], 17, step=24)
    save('capture-layout.svg', 1065, 'Capture screen positions on narrow and wide displays', 'Two original schematic screens locate the top status, side camera icons, AF region, four bottom values and yellow baseline-warning triangle. The left or right rail depends on display geometry.', p)


def cell(x, y, kind, label, detail, state=None):
    p = rect(x, y, 306, 154, '#f1f5f8', radius=8)
    p += rect(x+12, y+12, 64, 64, SCREEN, radius=6) + icon(kind, x+18, y+18, 52, state)
    p += text(x+88, y+40, label, 19, INK, weight='bold')
    p += lines(x+14, y+101, detail, 17, step=25)
    return p


def symbols():
    p = text(28, 36, 'Capture symbols and white-balance variants', 27, INK, weight='bold')
    p += text(28, 66, 'Shapes follow the app renderer; state text changes with camera readback.', 17, MUTED)
    rows = [
        ('mode', 'Exposure mode', ['P / A / S / M in a circle.', 'Top item in the icon rail.'], 'A'),
        ('wb', 'Auto WB', ['AWB inside a rectangle.', 'Middle item in the rail.'], 'AWB'),
        ('focus', 'Focus mode', ['AF-S / AF-C / AF-A / AF,', 'MF or DMF. Not focus lock.'], 'AF-S'),
        ('hold', 'Focus HOLD', ['Yellow label below focus.', 'Shown during focus hold.'], None),
        ('warning', 'Baseline warning', ['Yellow triangle below the rail.', 'See LUT & output for details.'], None),
        ('mode', 'Unknown value', ['? means missing/unrecognized.', 'Text readouts can show --.'], '?'),
        ('wb', 'Daylight', ['Sun with eight rays.', 'A white-balance preset.'], 'daylight'),
        ('wb', 'Cloudy', ['Three-circle cloud outline.', 'A white-balance preset.'], 'cloudy'),
        ('wb', 'Shade', ['House with diagonal lines.', 'A white-balance preset.'], 'shade'),
        ('wb', 'Incandescent', ['Bulb with base and filaments.', 'A white-balance preset.'], 'bulb'),
        ('wb', 'Flash WB', ['Open lightning-shaped line.', 'WB mode, not flash readiness.'], 'flash'),
        ('wb', 'Fluorescent WB', ['FL W / FL C / FL N / FL D', 'or FL inside a rectangle.'], 'FL W'),
        ('wb', 'Kelvin mode', ['K identifies colour-temp mode.', 'It is not a numeric Kelvin value.'], 'K'),
        ('wb', 'Custom WB', ['C or C1–C3 in a rectangle.', 'Uses native custom WB.'], 'C1'),
        ('focus', 'Manual focus', ['MF or DMF inside brackets.', 'No promise of AF confirmation.'], 'MF'),
    ]
    for i, (kind, label, detail, state) in enumerate(rows):
        p += cell(28+(i%3)*320, 91+(i//3)*170, kind, label, detail, state)
    p += text(28, 970, 'These are state examples; HOLD, warning and focus feedback need not appear together.', 17, MUTED)
    save('capture-symbols.svg', 995, 'Capture icon and white-balance key', 'Fifteen labelled examples reproduce the app mode, focus, HOLD, baseline warning and white-balance symbols, with explanations and their rail locations.', p)


def menus():
    p = text(28, 36, 'Symbols beside Settings rows', 28, INK, weight='bold')
    p += text(28, 66, 'Read the row label for the action; these icons are category cues, not live status.', 17, MUTED)
    rows = [
        ('mode', 'Mode dial', ['Exposure mode row.', 'PASM is the generic menu text.'], 'PASM'),
        ('aperture', 'Iris', ['Capture & focus category;', 'Shutter / aperture / EV row.'], None),
        ('iso', 'ISO box', ['ISO row.', 'Choose an advertised ISO.'], None),
        ('wb', 'Sun', ['White balance row.', 'Menu cue, not current WB.'], 'daylight'),
        ('focus', 'AF brackets', ['Focus mode / magnifier rows.', 'Centre mark is generic.'], ''),
        ('lut', '3 × 3 cells', ['LUT category, selection,', 'Cache all LUTs, Live view mode.'], None),
        ('save', 'Picture frame', ['Save mode, output toggles', 'and Review / gallery.'], None),
        ('bolt', 'Closed bolt', ['Used beside Metering here.', 'Does not mean flash fired.'], None),
        ('settings', 'Gear', ['Other Settings rows.', 'Includes many controls/tools.'], None),
    ]
    for i, (kind, label, detail, state) in enumerate(rows):
        p += cell(28+(i%3)*320, 91+(i//3)*170, kind, label, detail, state)
    p += lines(28, 635, ['The highlighted row is the selection. OK opens/applies; MENU goes back.', 'Icons are original app drawings, not artwork extracted from Sony applications.'], 18)
    save('menu-symbols.svg', 690, 'Settings menu icon key', 'Nine menu-category glyphs and their current uses, including the bolt currently used for Metering and the sun used as a generic white-balance menu icon.', p)


def states():
    p = text(28, 36, 'Focus feedback and post-capture review', 28, INK, weight='bold')
    p += text(28, 66, 'Separate state examples • camera feedback is distinct from the focus-mode icon.', 17, MUTED)
    for i, (name, color, detail) in enumerate((('Focusing', YELLOW, 'Yellow: pending focus'), ('Focused', GREEN, 'Green: reported lock'), ('AF failed', ORANGE, 'Orange: reported failure'))):
        x=28+i*320
        p += rect(x, 91, 306, 183, SCREEN, radius=8)
        p += text(x+16, 120, name, 21, WHITE, weight='bold')
        p += rect(x+111, 147, 84, 58, stroke=color) + circle(x+25, 246, 5, color, color)
        p += text(x, 307, detail, 19, INK)
    p += lines(28, 346, ['Region frames sit over the live image. The small AF-status dot is near its lower-left edge.', 'White/gray guides can appear while idle. Availability depends on camera/lens feedback.'], 18)
    p += text(28, 441, 'Why a photograph may appear twice', 25, INK, weight='bold')
    for i, (label, caption) in enumerate((('Native review', ['Brief camera-provided view;', 'stage depends on the camera.']), ('App graded review', ['Reduced-size graded image.', 'Stays until dismissed; no timer.']), ('Live view', ['Half-press dismisses app review', 'once the camera is ready.']))):
        x=28+i*320
        p += rect(x, 475, 306, 135, SCREEN, radius=7)
        p += text(x+16, 503, label, 20, WHITE, weight='bold')
        p += f'<path d="M{x+22} 588 L{x+92} 535 L{x+155} 581 L{x+209} 550 L{x+284} 588Z" fill="#38606b"/>'
        if i==2:
            p += icon('mode', x+264, 517, 28, 'A') + text(x+20, 602, '1/125     F2.8     ISO 400', 14, WHITE)
        if i<2:
            p += line(x+310, 543, x+318, 543, BLUE, 2)
        p += lines(x, 646, caption, 16, step=25)
    p += lines(28, 726, ['The two reviews do not by themselves indicate two exposures or two LUT applications.', 'Review images are not the same thing as opening the saved JPEG in the gallery.'], 18)
    save('focus-review.svg', 790, 'Focus colours and the two post-capture reviews', 'Three focus feedback states show region and lower-left dot colours. A separate sequence explains native review, persistent app graded review and half-press return to live view.', p)


def main():
    layouts();symbols();menus();states()


if __name__ == '__main__':
    main()
