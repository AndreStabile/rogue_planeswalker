#!/usr/bin/env python3
"""Draws the textures of the mode's buttons (29/12/2026): the liquid light inside the main button and the thread and halo
around it, orange for the game and blue for the deck screens. They follow the look of MTG Arena's buttons and are drawn
here from noise: no picture of Wizards' is used.

    python3 tools/botoes-rogue/gerar-texturas.py        (needs numpy and Pillow)

The browser gets WebP files and the windowed version JPEG and PNG, since Java reads no WebP. The windowed version also has
"tight" halos, for buttons that can only paint inside their own bounds.
"""
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
WEB = ROOT / "forge-gui-web/src/main/resources/web/buttons"
WINDOW = ROOT / "forge-gui/res/rogue/ui/buttons"


def noise(h, w, sx, sy, seed):
    """Smooth noise with mean 0 and deviation 1, sx and sy pixels wide."""
    r = np.random.default_rng(seed).standard_normal((h, w))
    fy = np.fft.fftfreq(h)[:, None]
    fx = np.fft.rfftfreq(w)[None]
    n = np.fft.irfft2(np.fft.rfft2(r) * np.exp(-2 * np.pi ** 2 * ((fx * sx) ** 2 + (fy * sy) ** 2)), (h, w))
    return n / n.std()


def sample(a, y, x):
    h, w = a.shape
    y = np.clip(y, 0, h - 1.001)
    x = np.clip(x, 0, w - 1.001)
    i, j = y.astype(int), x.astype(int)
    u, v = y - i, x - j
    return (a[i, j] * (1 - v) + a[i, j + 1] * v) * (1 - u) + (a[i + 1, j] * (1 - v) + a[i + 1, j + 1] * v) * u


def rgb(h):
    return np.array([int(h[i:i + 2], 16) for i in (1, 3, 5)], float)


def ramp(t, stops):
    t = np.clip(t, 0, 1)
    colors = np.array([rgb(c) for _, c in stops])
    return np.stack([np.interp(t, [p for p, _ in stops], colors[:, k]) for k in range(3)], -1)


def plasma(stops, seed, calm=0., w=960, h=160):
    """Long bent veils of light over a cloudy base, brighter along the lower edge. The white words have no shadow, so calm
    (0 to 1) dims the light behind them, in the middle of the height."""
    y, x = np.mgrid[0:h, 0:w].astype(float)
    dx = noise(h, w, 90, 30, seed) * 46
    dy = noise(h, w, 110, 34, seed + 1) * 20
    n = sample(noise(h, w, 120, 16, seed + 2), y + dy - .05 * (x - w / 2) + dx * .2, x + dx)
    n = (n - n.mean()) / n.std()
    veil = np.exp(-np.abs(n - .35) * np.where(n > .35, 2.6, 1.3)) * np.clip(.55 + .5 * noise(h, w, 130, 60, seed + 3), 0, 1.25)
    v = y / h
    bow = .055 * noise(1, w, 150, 1, seed + 4)[0][None]
    low = np.clip((v - .60 + bow) / .40, 0, 1) ** 1.7 * np.clip(.66 + .2 * noise(h, w, 95, 200, seed + 5), .3, .95)
    high = np.clip((.13 - v + bow * .7) / .13, 0, 1) ** 2 * .55 * np.clip(.6 + .5 * noise(h, w, 80, 200, seed + 6), 0, 1.1)
    t = .26 + .10 * noise(h, w, 70, 26, seed + 7) + .36 * veil + .50 * low + high * .8
    t = np.where(t > .72, .72 + (t - .72) * .55, t)
    words = np.clip(1.5 - np.abs(v - .5) / .20, 0, 1)
    t = np.where(t > .30, .30 + (t - .30) * (1 - calm * words), t)
    a = ramp(t, stops)
    a += np.random.default_rng(1).normal(0, 1.2, a.shape)
    return Image.fromarray(np.clip(a, 0, 255).astype("uint8"))


def halo(rim, near, far, seed, glow=1., margin=48, pill=100, length=560):
    """An uneven bright thread on a pill's edge and flames outside it, to be stretched by its middle (nine slices)."""
    h, w = pill + 2 * margin, length + 2 * margin
    y, x = np.mgrid[0:h, 0:w].astype(float)
    r = pill / 2
    d = np.hypot(x - np.clip(x, margin + r, w - margin - r), y - h / 2) - r
    lum = np.clip(.62 + .42 * noise(h, w, 60, 30, seed + 1), .18, 1.25)
    line = np.exp(-((d + noise(h, w, 42, 42, seed) * .88 + 1.5) / 1.7) ** 2) * lum
    inner = np.exp(np.minimum(d, 0) / 7) * (d <= 0) * .38 * lum
    fl = np.clip(.62 + .55 * noise(h, w, 52, 30, seed + 2), .12, 1.5)
    out = np.maximum(d, 0)
    fade = np.clip((margin - 3 - d) / min(12, margin * .45), 0, 1)
    close = np.where(d > -2.5, np.exp(-out / 3.2), 0) * .72 * fade
    reach = (9 + 15 * fl) * margin / 48
    wide = np.where(d > -1, np.exp(-(out / reach) ** 1.35), 0) * np.clip(fl, .15, 1) * .62 * glow * fade
    color = np.zeros((h, w, 3))
    alpha = np.zeros((h, w))
    for a, c in ((wide, far), (close, near), (inner, rim), (line, rim)):
        a = np.clip(a, 0, 1)
        total = a + alpha * (1 - a)
        color = (rgb(c) * a[..., None] + color * (alpha * (1 - a))[..., None]) / np.maximum(total, 1e-6)[..., None]
        alpha = total
    return Image.fromarray(np.dstack([np.clip(color, 0, 255), alpha * 255]).astype("uint8"), "RGBA")


FILLS = {
    "orange": ([(0, "#e03a00"), (.18, "#f24808"), (.36, "#fb5a12"), (.55, "#ff8a3c"), (.75, "#ffb163"), (.92, "#ffd98a"),
                (1, "#fff3cf")], 7, .8),
    "blue": ([(0, "#1c22c8"), (.18, "#2b35ee"), (.36, "#3a4aff"), (.55, "#5a7bff"), (.75, "#86aeff"), (.92, "#b4dcff"),
              (1, "#eefcff")], 21, .5),
}
HALOS = {
    "orange": ("#ffe3bd", "#ff2f6d", "#a10052", 5, 1.),
    "blue": ("#dcecff", "#5030e8", "#2a12b8", 9, .75),
}

if __name__ == "__main__":
    WEB.mkdir(parents=True, exist_ok=True)
    WINDOW.mkdir(parents=True, exist_ok=True)
    for name, spec in FILLS.items():
        im = plasma(*spec)
        im.save(WEB / f"{name}.webp", quality=90)
        im.save(WINDOW / f"{name}.jpg", quality=92)
    for name, spec in HALOS.items():
        im = halo(*spec)
        im.save(WEB / f"{name}-halo.webp", quality=92)
        im.save(WINDOW / f"{name}-halo.png", optimize=True)
        halo(*spec, margin=20).save(WINDOW / f"{name}-halo-tight.png", optimize=True)
