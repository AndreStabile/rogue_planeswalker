"""Gera o fundo do mapa em torre do Rogue Planeswalker (res/rogue/ui/bg_tower.jpg).

Arte original, feita em código: o interior de uma torre de pedra escura, com paredes de blocos
nas laterais, janelas em arco com brasas, uma névoa azul-violeta no centro e fagulhas laranja.
A imagem se repete na vertical sem emenda, para o mapa empilhar quantos andares quiser.
Uso: python3 gerar-torre.py <saida.jpg>
"""
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

W, H = 1100, 1400
rng = np.random.default_rng(26122026)


def periodic_blur(img, radius):
    """Desfoca repetindo a imagem acima e abaixo, para a emenda vertical sumir."""
    w, h = img.size
    tall = Image.new(img.mode, (w, h * 3))
    for i in range(3):
        tall.paste(img, (0, h * i))
    tall = tall.filter(ImageFilter.GaussianBlur(radius))
    return tall.crop((0, h, w, 2 * h))


def noise(scale, radius):
    small = rng.random((H // scale, W // scale)).astype(np.float32)
    img = Image.fromarray((small * 255).astype(np.uint8), "L").resize((W, H), Image.BICUBIC)
    return np.asarray(periodic_blur(img, radius), dtype=np.float32) / 255.0


# base: carvão e marrom, mais escuro nas bordas
x = np.linspace(-1, 1, W)[None, :]
center = 1 - np.clip(np.abs(x), 0, 1) ** 1.6
base = np.zeros((H, W, 3), np.float32)
base[..., 0] = 16 + 18 * center
base[..., 1] = 13 + 13 * center
base[..., 2] = 12 + 10 * center
grain = noise(4, 2) * 0.6 + noise(25, 12) * 0.4
base *= (0.75 + 0.5 * grain)[..., None]

img = Image.fromarray(np.clip(base, 0, 255).astype(np.uint8), "RGB")
draw = ImageDraw.Draw(img, "RGBA")

# paredes de blocos nas laterais
WALL = 250
COURSE = 70
for side in (0, 1):
    x0, x1 = (0, WALL) if side == 0 else (W - WALL, W)
    for row in range(H // COURSE):
        y0 = row * COURSE
        offset = (row % 2) * 60
        bx = x0 - offset
        while bx < x1:
            bw = int(rng.integers(90, 140))
            shade = int(rng.integers(26, 44))
            warm = int(rng.integers(0, 8))
            left, right = max(x0, bx + 3), min(x1, bx + bw - 3)
            if right > left:
                draw.rectangle([left, y0 + 3, right, y0 + COURSE - 3],
                               fill=(shade + warm, shade, shade - 4, 255))
            bx += bw
        draw.line([(x0, y0), (x1, y0)], fill=(8, 7, 6, 255), width=3)
    # sombra da parede para o centro
    for i in range(60):
        a = int(150 * (1 - i / 60) ** 2)
        xx = x1 + i if side == 0 else x0 - i
        draw.line([(xx, 0), (xx, H)], fill=(0, 0, 0, a))
    # borda de bronze na quina da parede
    edge = x1 - 4 if side == 0 else x0 + 1
    draw.rectangle([edge, 0, edge + 3, H], fill=(120, 86, 46, 200))

# janelas em arco com brasa, duas por repetição, alternando os lados
for k, (side, wy) in enumerate([(0, 250), (1, 950)]):
    cx = WALL // 2 if side == 0 else W - WALL // 2
    ww, wh = 92, 210
    glow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.ellipse([cx - 160, wy - 120, cx + 160, wy + wh + 60], fill=(255, 110, 30, 70))
    glow = glow.filter(ImageFilter.GaussianBlur(50))
    img.paste(glow, (0, 0), glow)
    draw = ImageDraw.Draw(img, "RGBA")
    draw.rectangle([cx - ww // 2, wy + ww // 2, cx + ww // 2, wy + wh], fill=(30, 14, 8, 255))
    draw.pieslice([cx - ww // 2, wy, cx + ww // 2, wy + ww], 180, 360, fill=(30, 14, 8, 255))
    inner = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    idr = ImageDraw.Draw(inner)
    idr.rectangle([cx - ww // 2 + 10, wy + ww // 2, cx + ww // 2 - 10, wy + wh - 8], fill=(255, 140, 50, 150))
    idr.pieslice([cx - ww // 2 + 10, wy + 10, cx + ww // 2 - 10, wy + ww - 10], 180, 360, fill=(255, 150, 60, 150))
    inner = inner.filter(ImageFilter.GaussianBlur(6))
    img.paste(inner, (0, 0), inner)
    draw = ImageDraw.Draw(img, "RGBA")
    draw.arc([cx - ww // 2 - 6, wy - 6, cx + ww // 2 + 6, wy + ww + 6], 180, 360, fill=(150, 108, 58, 255), width=6)
    draw.line([(cx - ww // 2 - 3, wy + ww // 2), (cx - ww // 2 - 3, wy + wh)], fill=(150, 108, 58, 255), width=6)
    draw.line([(cx + ww // 2 + 3, wy + ww // 2), (cx + ww // 2 + 3, wy + wh)], fill=(150, 108, 58, 255), width=6)
    draw.line([(cx, wy + 4), (cx, wy + wh)], fill=(40, 30, 22, 255), width=5)

# névoa azul-violeta no poço central, repetindo na vertical
mist = np.zeros((H, W), np.float32)
m = noise(40, 40)
mist = np.clip((m - 0.35) * 2.2, 0, 1) * (center[0] ** 2.5)[None, :]
arr = np.asarray(img, dtype=np.float32)
arr[..., 0] += mist * 40
arr[..., 1] += mist * 34
arr[..., 2] += mist * 90
img = Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGB")

# fagulhas: pontinhos laranja, repetidos acima e abaixo para a emenda
sparks = Image.new("RGBA", (W, H), (0, 0, 0, 0))
sd = ImageDraw.Draw(sparks)
for _ in range(170):
    sx = float(rng.normal(W / 2, W / 5))
    sy = float(rng.uniform(0, H))
    r = float(rng.uniform(0.8, 2.6))
    a = int(rng.uniform(90, 230))
    for dy in (-H, 0, H):
        sd.ellipse([sx - r, sy + dy - r, sx + r, sy + dy + r], fill=(255, int(rng.uniform(120, 190)), 60, a))
glow = periodic_blur(sparks, 3)
img.paste(glow, (0, 0), glow)
img.paste(sparks, (0, 0), sparks)

img.save(sys.argv[1] if len(sys.argv) > 1 else "bg_tower.jpg", quality=88)
