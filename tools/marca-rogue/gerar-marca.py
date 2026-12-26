"""Gera a marca do Rogue Planeswalker: emblema, nome, tela de abertura, fundo e icone do .exe.

Arte original, desenhada em codigo (sem imagens de terceiros), seguindo a direcao de arte do
André (20/12/2026): fantasia sombria e epica. Base em cinza-carvao, preto e marrom escuro;
destaques em dourado envelhecido e bronze; brasas laranja; pontos focais azul-violeta neon.

Uso: python3 tools/marca-rogue/gerar-marca.py  (a partir da raiz do repositorio)
Precisa do Pillow. As letras sao da fonte de titulos do modo (tools/fontes-rogue).
"""
import math
import os
import random

from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
BRAND = os.path.join(ROOT, "forge-gui", "res", "rogue", "ui", "brand")
ICO = os.path.join(ROOT, "forge-gui-desktop", "src", "main", "config", "rogue-planeswalker.ico")
FONT = os.path.join(ROOT, "forge-gui", "res", "rogue", "ui", "fonts", "RogueTitle-Bold.ttf")

CHARCOAL = (20, 18, 17)
BROWN = (38, 28, 21)
GOLD = (214, 172, 98)       # dourado envelhecido
GOLD_LIGHT = (246, 214, 150)
BRONZE = (138, 92, 50)
EMBER = (255, 132, 36)      # laranja incandescente
ARCANE = (128, 112, 255)    # azul-violeta neon
ARCANE_LIGHT = (205, 200, 255)


def noise(w, h, scale, seed):
    """Ruido suave: pontos aleatorios pequenos ampliados com interpolacao."""
    rnd = random.Random(seed)
    sw, sh = max(2, int(w / scale)), max(2, int(h / scale))
    small = Image.frombytes("L", (sw, sh), bytes(rnd.randrange(256) for _ in range(sw * sh)))
    return small.resize((w, h), Image.BICUBIC)


def stone(w, h, seed):
    """Pedra escura com fumaca: varias escalas de ruido tingidas de carvao e marrom."""
    n = Image.blend(noise(w, h, 3, seed), noise(w, h, 18, seed + 1), 0.5)
    n = Image.blend(n, noise(w, h, 90, seed + 2), 0.45)
    lo = Image.new("RGB", (w, h), (10, 9, 9))
    hi = Image.new("RGB", (w, h), (56, 46, 38))
    base = Image.composite(hi, lo, n.point(lambda v: max(0, min(255, (v - 70) * 2))))
    base = Image.blend(base, Image.new("RGB", (w, h), BROWN), 0.25)
    smoke = noise(w, h, 260, seed + 3).filter(ImageFilter.GaussianBlur(w / 40))
    smoke = smoke.point(lambda v: max(0, (v - 120)) * 2)
    base = Image.composite(Image.new("RGB", (w, h), (92, 84, 80)), base, smoke.point(lambda v: v // 4))
    return base.convert("RGBA")


def vignette(img, strength=235):
    w, h = img.size
    m = Image.new("L", (w, h), 0)
    d = ImageDraw.Draw(m)
    for i in range(40):
        t = i / 40
        d.ellipse([-w * 0.3 + t * w * 0.25, -h * 0.35 + t * h * 0.25,
                   w * 1.3 - t * w * 0.25, h * 1.35 - t * h * 0.25], fill=int(255 * t))
    m = m.filter(ImageFilter.GaussianBlur(min(w, h) / 8))
    dark = Image.new("RGBA", (w, h), (4, 3, 3, 255))
    mask = m.point(lambda v: 255 - int((255 - v) * strength / 255))
    return Image.composite(img, dark, mask)


def glow(img, xy, radius, color, alpha):
    layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
    x, y = xy
    ImageDraw.Draw(layer).ellipse([x - radius, y - radius, x + radius, y + radius], fill=color + (alpha,))
    return Image.alpha_composite(img, layer.filter(ImageFilter.GaussianBlur(radius * 0.5)))


def embers(img, count, seed, region):
    rnd = random.Random(seed)
    x0, y0, x1, y1 = region
    layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    for _ in range(count):
        x, y = rnd.uniform(x0, x1), rnd.uniform(y0, y1)
        r = rnd.choice([0.7, 1.0, 1.4, 2.0])
        col = rnd.choice([EMBER, (255, 180, 80), (255, 96, 30)])
        d.ellipse([x - r, y - r, x + r, y + r], fill=col + (rnd.randrange(90, 230),))
    soft = layer.filter(ImageFilter.GaussianBlur(2.5))
    return Image.alpha_composite(Image.alpha_composite(img, soft), layer)


def star(cx, cy, r_long, r_short, points=4, rot=-math.pi / 2):
    pts = []
    for i in range(points * 2):
        r = r_long if i % 2 == 0 else r_short
        a = rot + math.pi * i / points
        pts.append((cx + r * math.cos(a), cy + r * math.sin(a)))
    return pts


def emblem(size):
    """Medalhao de bronze e ouro velho, heptagrama e centelha azul-violeta no centro."""
    s = size * 4
    c = s / 2
    img = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    disc = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    ImageDraw.Draw(disc).ellipse([s * 0.05, s * 0.05, s * 0.95, s * 0.95], fill=CHARCOAL + (245,))
    img = Image.alpha_composite(img, disc)

    lines = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    d = ImageDraw.Draw(lines)
    w = max(2, s // 110)
    outer, ring, inner = s * 0.46, s * 0.42, s * 0.355
    d.ellipse([c - outer, c - outer, c + outer, c + outer], outline=BRONZE + (255,), width=w * 3)
    d.ellipse([c - ring, c - ring, c + ring, c + ring], outline=GOLD + (255,), width=w * 2)
    for i in range(56):
        a = 2 * math.pi * i / 56
        r2 = ring - (s * 0.035 if i % 7 == 0 else s * 0.014)
        d.line([(c + ring * math.cos(a), c + ring * math.sin(a)),
                (c + r2 * math.cos(a), c + r2 * math.sin(a))], fill=GOLD + (230,), width=w)
    for i in range(7):  # sete cravos de bronze no aro
        a = 2 * math.pi * i / 7 - math.pi / 2
        x, y = c + (outer + ring) / 2 * math.cos(a), c + (outer + ring) / 2 * math.sin(a)
        r = s * 0.016
        d.ellipse([x - r, y - r, x + r, y + r], fill=GOLD_LIGHT + (255,))
    pts = [(c + inner * math.cos(2 * math.pi * i / 7 - math.pi / 2),
            c + inner * math.sin(2 * math.pi * i / 7 - math.pi / 2)) for i in range(7)]
    for i in range(7):
        d.line([pts[i], pts[(i + 3) % 7]], fill=ARCANE + (150,), width=w)
    img = Image.alpha_composite(img, lines.filter(ImageFilter.GaussianBlur(w * 0.6)))
    img = Image.alpha_composite(img, lines)

    img = glow(img, (c, c), s * 0.24, ARCANE, 150)
    spark = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    sd = ImageDraw.Draw(spark)
    sd.polygon(star(c, c, s * 0.13, s * 0.035, rot=-math.pi / 4), fill=ARCANE + (210,))
    sd.polygon(star(c, c, s * 0.31, s * 0.055), fill=GOLD + (255,))
    sd.polygon(star(c, c, s * 0.25, s * 0.035), fill=ARCANE_LIGHT + (255,))
    sd.ellipse([c - s * 0.028, c - s * 0.028, c + s * 0.028, c + s * 0.028], fill=(255, 255, 255, 255))
    img = Image.alpha_composite(img, spark)
    return img.resize((size, size), Image.LANCZOS)


def tracked(draw, xy, text, font, fill, spacing):
    x, y = xy
    for ch in text:
        draw.text((x, y), ch, font=font, fill=fill)
        x += draw.textlength(ch, font=font) + spacing


def text_width(draw, text, font, spacing):
    return sum(draw.textlength(ch, font=font) for ch in text) + spacing * (len(text) - 1)


def wordmark(width):
    """'ROGUE' pequeno e espaçado sobre 'PLANESWALKER' em ouro velho, com contorno de bronze."""
    s = 4
    W = width * s
    big = ImageFont.truetype(FONT, 36 * s)
    small = ImageFont.truetype(FONT, 19 * s)
    probe = ImageDraw.Draw(Image.new("RGBA", (1, 1)))
    big_sp = 1 * s
    while text_width(probe, "PLANESWALKER", big, big_sp) > W * 0.96:
        big = ImageFont.truetype(FONT, big.size - s)
    H = int((big.size + small.size) * 1.45)
    mask = Image.new("L", (W, H), 0)
    d = ImageDraw.Draw(mask)
    small_sp = 12 * s
    sw = text_width(d, "ROGUE", small, small_sp)
    tracked(d, ((W - sw) / 2, 0), "ROGUE", small, 255, small_sp)
    bw = text_width(d, "PLANESWALKER", big, big_sp)
    tracked(d, ((W - bw) / 2, small.size * 1.35), "PLANESWALKER", big, 255, big_sp)
    ly = small.size * 0.62
    d.line([(W * 0.05, ly), ((W - sw) / 2 - 10 * s, ly)], fill=200, width=s)
    d.line([((W + sw) / 2 + 10 * s, ly), (W * 0.95, ly)], fill=200, width=s)
    # metal: degrade vertical do ouro claro ao bronze
    grad = Image.new("RGBA", (W, H))
    gd = ImageDraw.Draw(grad)
    for y in range(H):
        t = y / H
        k = 0.5 + 0.5 * math.cos(t * math.pi * 2.2)
        col = tuple(int(GOLD_LIGHT[i] * k + BRONZE[i] * (1 - k)) for i in range(3))
        gd.line([(0, y), (W, y)], fill=col + (255,))
    letters = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    letters.paste(grad, (0, 0), mask)
    outline = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    outline.paste(Image.new("RGBA", (W, H), (30, 18, 8, 255)), (0, 0), mask.filter(ImageFilter.MaxFilter(5)))
    halo = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    halo.paste(Image.new("RGBA", (W, H), EMBER + (255,)), (0, 0),
               mask.filter(ImageFilter.GaussianBlur(6 * s)).point(lambda v: v * 2 // 3))
    img = Image.alpha_composite(halo, outline)
    img = Image.alpha_composite(img, letters)
    return img.resize((width, H // s), Image.LANCZOS)


def ornate_frame(img, inset, color_outer=BRONZE, color_inner=GOLD):
    """Moldura dupla com cantos chanfrados e losangos, no espirito art deco."""
    w, h = img.size
    layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    a, b = inset, inset + 6
    d.rectangle([a, a, w - 1 - a, h - 1 - a], outline=color_outer + (255,), width=3)
    d.rectangle([b, b, w - 1 - b, h - 1 - b], outline=color_inner + (200,), width=1)
    k = 16
    for (x, y, sx, sy) in [(b, b, 1, 1), (w - 1 - b, b, -1, 1), (b, h - 1 - b, 1, -1), (w - 1 - b, h - 1 - b, -1, -1)]:
        d.line([(x, y + sy * k), (x + sx * k, y)], fill=color_inner + (255,), width=2)
        cx, cy = x + sx * 4, y + sy * 4
        d.polygon([(cx, cy - 4), (cx + 4, cy), (cx, cy + 4), (cx - 4, cy)], fill=GOLD_LIGHT + (255,))
    for (x, y) in [(w / 2, a), (w / 2, h - 1 - a)]:
        d.polygon([(x - 8, y), (x, y - 5), (x + 8, y), (x, y + 5)], fill=GOLD + (255,))
    return Image.alpha_composite(img, layer)


def splash():
    """450x450, no mesmo desenho da tela de abertura do Forge: a barra fica em y 373-430."""
    W = H = 450
    img = stone(W, H, 21)
    img = glow(img, (W / 2, 128), 120, ARCANE, 60)
    img = embers(img, 70, 5, (0, H * 0.55, W, H))
    img = glow(img, (W / 2, H + 40), 180, EMBER, 70)
    img = vignette(img, 200)
    e = emblem(190)
    img.alpha_composite(e, ((W - 190) // 2, 34))
    wm = wordmark(370)
    img.alpha_composite(wm, ((W - wm.width) // 2, 236))
    img = ornate_frame(img, 4)
    return img.convert("RGB")


def home_background():
    """Fundo da tela inicial: pedra escura, fumaca, brilho azul-violeta no alto e brasas embaixo."""
    W, H = 1920, 1080
    img = stone(W, H, 7)
    img = glow(img, (W * 0.55, H * 0.25), 520, ARCANE, 38)
    img = glow(img, (W * 0.5, H * 1.15), 700, EMBER, 60)
    img = embers(img, 260, 9, (0, H * 0.55, W, H))
    img = vignette(img, 245)
    return img.convert("RGB")


def main():
    os.makedirs(BRAND, exist_ok=True)
    emblem(256).save(os.path.join(BRAND, "emblem.png"))
    wordmark(190).save(os.path.join(BRAND, "wordmark.png"))
    splash().save(os.path.join(BRAND, "splash.png"))
    home_background().save(os.path.join(BRAND, "bg_home.jpg"), quality=88)
    emblem(256).save(ICO, sizes=[(16, 16), (24, 24), (32, 32), (48, 48), (64, 64), (128, 128), (256, 256)])
    print("ok:", BRAND, ICO)


if __name__ == "__main__":
    main()
