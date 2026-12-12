"""Render from the repo root with python promo/film.py."""

from math import sin, cos, pi, exp
from pathlib import Path
from functools import lru_cache
import random
import subprocess
import sys

import numpy as np
import skia as sk

ROOT = Path(__file__).resolve().parent
FONT = ROOT.parent / "shared/src/commonMain/composeResources/font"
bold, regular = [
    sk.Typeface.MakeFromFile(str(FONT / f"google_sans_flex_{w}.ttf"))
    for w in ("bold", "regular")
]
screens = [
    sk.Image.open(str(ROOT / "screens" / (n + ".png")))
    for n in ("navigation", "tides", "astronomy-dark")
]
W, H, FPS = 1080, 1920, 30
cream = "fff6de"
palettes = [
    "19364b 987579 ffad65 ffe291 c67850 884834 512e2c 281f23 12191c",
    "092f35 287068 aace9c ffe995 78a483 497e70 255454 113b3d 062026",
    "0e3356 2f7794 9ed0ce ffd7a1 75a5ae 446f83 254962 163149 081e34",
    "070e27 343469 9e6596 f89878 995e84 614671 382e55 1b2140 090f25",
    "122930 325458 e58454 ffc874 b75436 793832 43272b 221e23 11191b",
]
palettes = [s.split() for s in palettes]
sample = sk.SamplingOptions(sk.FilterMode.kLinear)


def clamp(x):
    return min(1, max(0, x))


def smooth(x):
    u = clamp(x)
    return u * u * (3 - 2 * u)


def out(x):
    return 1 - (1 - clamp(x)) ** 4


def color(h):
    return int("ff" + h, 16)


def paint(h, alpha=1, line=0):
    brush = sk.Paint(Color=color(h), AntiAlias=True, Alphaf=clamp(alpha))
    if line:
        brush.setStyle(sk.Paint.kStroke_Style)
        brush.setStrokeWidth(line)
    return brush


def gradient(c, y, end, colors):
    b = sk.Paint(
        Shader=sk.GradientShader.MakeLinear(
            [(0, y), (0, end)], list(map(color, colors))
        )
    )
    c.drawRect(sk.Rect.MakeLTRB(-300, y, 1400, end), b)


def polygon(c, pts, h, a=1):
    p = sk.Path()
    p.addPoly(pts, True)
    c.drawPath(p, paint(h, a))


def words(c, s, y, size, h=cream, a=1, tracking=0, face=bold, x=540):
    f = sk.Font(face, size)
    f.setSubpixel(True)
    f.setEdging(sk.Font.Edging.kAntiAlias)
    if not tracking:
        c.drawString(s, x - f.measureText(s) / 2, y, f, paint(h, a))
        return
    widths = [f.measureText(ch) for ch in s]
    x -= (sum(widths) + tracking * (len(s) - 1)) / 2
    for ch, w in zip(s, widths):
        c.drawString(ch, x, y, f, paint(h, a))
        x += w + tracking


def pine(c, r, x, y, height, h):
    pts = []
    for side in (1, -1):
        edge = [(x, y - height)]
        for j in range(1, 32):
            t = j / 36
            d = height * (0.008 + 0.17 * t**0.8) * side
            edge.extend(
                [
                    (x + d * r.uniform(0.71, 1.14), y + height * (t - 1 + 0.055 * t)),
                    (x + 0.43 * d, y + height * (t - 1)),
                ]
            )
        edge.extend(
            [
                (x + height * 0.015 * side, y - height * 0.17),
                (x + height * 0.015 * side, y),
            ]
        )
        pts += edge[::side]
    polygon(c, pts, h)


@lru_cache(None)
def ridge(k, i):
    r = random.Random(k * 77 + i)
    surf = sk.Surface(1540, 1950)
    c = surf.getCanvas()
    c.clear(0)
    h = palettes[k][4 + i]
    heights = [
        [1020, 930, 1050, 970, 1040],
        [1060, 1150, 1220, 1110, 1230],
        [1310, 1360, 1270, 1420, 1330],
        [1490, 1540, 1650, 1490, 1520],
        [1720, 1810, 1870, 1770, 1740],
    ]
    base = heights[i][k]
    xs = np.arange(0, 1541, 2)
    ys = base + np.zeros_like(xs, dtype=float)
    for step in (370, 170, 73, 31, 13, 5):
        knots = np.arange(0, 1540 + step, step)
        ys += (
            np.interp(xs, knots, [r.uniform(-1, 1) for _ in knots])
            * step
            * (0.56 if i < 3 else 0.18)
        )
    if i >= 3:
        ys += 110 - 340 * ((xs - 770) / 770) ** 2
    if k == 2 and i >= 2:
        ys = base + 120 - 690 * ((xs - 770) / 770) ** 2 + ys * 0.06
    polygon(c, list(zip(xs, ys)) + [(1540, 1950), (0, 1950)], h)
    if i >= 2 and k != 2:
        for x in range(0, 1540, [0, 0, 5, 10, 21][i]):
            pine(
                c,
                r,
                x,
                ys[x // 2] + 32,
                r.uniform(0.28, 1) * [0, 0, 98, 250, 495][i],
                h,
            )
        if i == 4:
            for x in [300, 1210, 1330]:
                pine(c, r, x, ys[x // 2] + 55, r.uniform(550, 840), h)
    return surf.makeImageSnapshot()


def needle(c, x, y, r, angle):
    c.save()
    c.translate(x, y)
    c.rotate(angle)
    for h in ("ff730e", "ffffff"):
        polygon(c, [(0, -r), (r * 0.17, 0), (-r * 0.17, 0)], h)
        c.rotate(180)
    c.restore()


def sky(c, k, u):
    p = palettes[k]
    gradient(c, 0, 1200, p[:4] if k != 4 else [p[0], p[1], "435352", p[3]])
    c.drawRect(sk.Rect.MakeXYWH(0, 1199, 1080, 730), paint(p[3]))
    r = random.Random(33)
    for _ in range(235):
        x, y = r.random() * 1100, r.random() * 920
        a = (0.52 + 0.4 * sin(2 * u + x)) * (1 - y / 970)
        if k in (0, 3, 4):
            c.drawCircle(
                x - 3 * u,
                y,
                r.uniform(0.9, 3.4),
                paint(cream, a * (1 if k == 3 else 0.53)),
            )
    if k == 3:
        for j in range(2):
            v = (u - 0.55 - j * 2.3) * 1.28
            for i in range(80):
                t = v - i / 360
                c.drawCircle(
                    985 - 950 * t,
                    45 + 450 * t,
                    2.4,
                    paint(cream, (1 - i / 80) * sin(pi * clamp(v))),
                )
    if k in (0, 4):
        y = 937 - 114 * out(u / 3.9) - u * 6 if not k else 1100 + u * 16
        for j in range(5, 0, -1):
            c.drawCircle(540, y, 180 + j * 42, paint("ffce79", 0.055))
        c.drawCircle(540, y, 180, paint("ffdf89"))
        if not k:
            c.save()
            c.translate(540, y)
            c.rotate(-36 * (1 - out(u / 2.6)) + u * 2)
            for j in range(120):
                d = 44 if j % 10 == 0 else 26 if j % 5 == 0 else 12
                c.drawLine(
                    0, -208, 0, -208 - d, paint(cream, 0.8, 4 if j % 5 == 0 else 2)
                )
                c.rotate(3)
            c.restore()
            needle(c, 540, y, 144, -102 * exp(-1.7 * u) * cos(3 * u) + 9)
    else:
        c.drawCircle(1010 - u * 6, 706 - u * 10, 71, paint("ffedc7", 0.94))
    if k in (0, 2):
        for j in range(6):
            x = 52 + j * 47 + u * 41
            y = 706 + abs(j - 3) * 22 + 17 * sin(j * 8) - u * 17
            for side in [-1, 1]:
                path = sk.Path()
                path.moveTo(x, y)
                path.quadTo(
                    x + side * 8, y - 9, x + side * 18, y - 6 + 7 * sin(u * 5 + j)
                )
                c.drawPath(path, paint(p[7], 0.85, 3))


def layer(c, k, i, u):
    if i == 4 and k in (1, 3):
        c.save()
        c.translate(0, 225)
    c.drawImage(
        ridge(k, i), -230 + (u - 2.5) * (i + 1) * 7 * (-1 if k % 2 else 1), 0, sample
    )
    if i == 4 and k in (1, 3):
        c.restore()
    if k == 2 and i == 1:
        gradient(c, 1100, 1920, ["69bfc1", "1b6384", "123151"])
        r = random.Random(9)
        for j in range(230):
            y = r.uniform(1100, 1810)
            x = (r.uniform(0, 1190) + u * (y - 1060) * 0.07) % 1190 - 70
            c.drawLine(
                x,
                y,
                x + r.uniform(10, 103),
                y,
                paint(cream, 0.23 + 0.15 * sin(u * 3 + j), 2 + (y - 1100) / 155),
            )


def phone(c, k, u):
    im = screens[k - 1]
    e = out(u / 0.95)
    push = smooth((u - 2.1) / 1.45)
    w = 724 + u * 10 + push * 206
    height = w * im.height() / im.width()
    c.save()
    c.translate(540, 519 + 620 * (1 - e) - u * 17 - push * 18)
    c.rotate((1 - e) * (-9 if k != 2 else 9))

    def box(d):
        return sk.Rect.MakeXYWH(-w / 2 - d, -d, w + d * 2, height + d * 2)

    shadow = paint("05091b", 0.48)
    shadow.setMaskFilter(sk.MaskFilter.MakeBlur(sk.kNormal_BlurStyle, 33))
    c.drawRoundRect(box(21), 90, 90, shadow)
    for d, h in [(21, "15181c"), (18, "afb5b8"), (15, "494d53"), (13, "050508")]:
        c.drawRoundRect(box(d), 72 + d, 72 + d, paint(h))
    c.clipRRect(sk.RRect.MakeRectXY(box(0), 72, 72), True)
    c.drawImageRect(im, box(0), sample)
    c.drawCircle(0, 32, 13, paint("060709"))
    c.restore()


def scene(c, k, u):
    sky(c, k, u)
    for i in range(4):
        layer(c, k, i, u)
    if k in (1, 2, 3):
        phone(c, k, u)
    layer(c, k, 4, u)
    if k < 4:
        label = [
            "TRAIL SENSE   /   OFFLINE",
            "01   /   COMPASS",
            "02   /   TIDES",
            "03   /   ASTRONOMY",
        ][k]
        words(c, label, 176, 31, cream, 1, 7)
        lines = [
            ["Where the", "signal ends."],
            ["Find north."],
            ["Time the tides."],
            ["Catch sunrise."],
        ][k]
        for j, line in enumerate(lines):
            e = out((u + (0.22 if not k else -0.05) - j * 0.13) / 0.66)
            words(
                c,
                line,
                (333 if not k else 352) + j * 136 + 70 * (1 - e),
                149 if not k else 123,
                cream,
                e,
            )
    else:
        e = out(u / 0.85)
        y = 350 + 90 * (1 - e)
        c.drawCircle(540, y, 119, paint("212121"))
        needle(c, 540, y, 83, 135 * (1 - out(u / 1.25)))
        words(c, "Trail Sense", 658, 166)
        words(
            c,
            "Your offline hiking toolkit",
            754,
            57,
            cream,
            out((u - 0.25) / 0.6),
            face=regular,
        )
        words(c, "Free on Android", 1450, 68, cream, out((u - 0.42) / 0.6))
        words(
            c, "GOOGLE PLAY   /   F-DROID", 1530, 29, "ffb779", out((u - 0.55) / 0.6), 5
        )


# A diagonal sweep moves the landscape and handset together.
cuts = [0, 4, 9, 14, 19]


def frame(t):
    surface = sk.Surface(W, H)
    c = surface.getCanvas()
    k = sum(t >= start for start in cuts) - 1
    u = t - cuts[k]
    if k and u < 0.47:
        scene(c, k - 1, t - cuts[k - 1])
        x = 1450 - 1490 * smooth(u / 0.47)
        path = sk.Path()
        path.addPoly([(x, 0), (1500, 0), (1500, 1920), (x - 350, 1920)], True)
        c.save()
        c.clipPath(path, True)
        scene(c, k, u)
        c.restore()
        c.drawLine(x, 0, x - 350, 1920, paint("ffb467", 0.9, 12))
    else:
        scene(c, k, u)
    return surface.makeImageSnapshot()


def cover():
    surface = sk.Surface(W, H)
    c = surface.getCanvas()
    sky(c, 0, 1.5)
    for i in range(5):
        layer(c, 0, i, 1.5)
    words(c, "Trail Sense", 435, 170)
    words(c, "OFFLINE HIKING TOOLS", 1450, 38, cream, 1, 6)
    surface.makeImageSnapshot().save(str(ROOT / "Cover.png"), sk.kPNG)


if __name__ == "__main__":
    cover()
    if "preview" in sys.argv:
        for i, t in enumerate([0, 4.23, 8.8, 13.8, 18.8, 22]):
            frame(t).resize(
                324, 576, sk.SamplingOptions(sk.CubicResampler.Mitchell())
            ).save(str(ROOT / f"preview-{i}.png"), sk.kPNG)
    else:
        with subprocess.Popen(
            [
                "ffmpeg",
                "-loglevel",
                "error",
                "-y",
                "-f",
                "rawvideo",
                "-pix_fmt",
                "rgba",
                "-s",
                "1080x1920",
                "-r",
                "30",
                "-i",
                "-",
                "-i",
                str(ROOT / "score.wav"),
                "-c:v",
                "libx264",
                "-crf",
                "16",
                "-preset",
                "fast",
                "-pix_fmt",
                "yuv420p",
                "-c:a",
                "aac",
                "-b:a",
                "256k",
                "-movflags",
                "+faststart",
                str(ROOT / "Trail-Sense.mp4"),
            ],
            stdin=subprocess.PIPE,
        ) as proc:
            for i in range(24 * FPS):
                proc.stdin.write(
                    frame(i / FPS).convert(sk.kRGBA_8888_ColorType).tobytes()
                )
            proc.stdin.close()
            if proc.wait():
                raise SystemExit(proc.returncode)
