"""Lista as Art Cards (Art Series) dos sets recentes de Magic para o banner da tela principal.

Gera forge-gui/res/rogue/ui/brand/art-cards.txt, uma Art Card por linha:
    set|número|nome|artista|endereço da imagem (frente, tamanho "large")|giro
O jogo sorteia uma a cada abertura e baixa a imagem do Scryfall na primeira vez.

Giro: a maioria das Art Cards traz a arte deitada (paisagem impressa de lado na carta). Para saber
para que lado, o script compara a Art Card, em pé e virada para os dois lados, com o recorte de
arte da carta normal que usa a mesma ilustração. O giro (0, 90 ou 270 graus, no sentido anti-horário)
é o que deixa a arte em pé. Cartas sem carta normal correspondente ou com resultado duvidoso ficam
de fora, assim como as que já vêm em pé: o banner usa só as de arte deitada, que ocupam a largura
toda. Ficam de fora também os sets Universes Beyond (o banner segue a fantasia de Magic).

Uso: python3 tools/marca-rogue/listar-art-cards.py   (precisa de Pillow e numpy)
"""
import io
import json
import os
import time
import urllib.error
import urllib.parse
import urllib.request

import numpy as np
from numpy.lib.stride_tricks import sliding_window_view
from PIL import Image

SETS = ["aecl", "aeoe", "atdm", "adft", "afdn", "adsk", "ablb", "aotj", "amkm", "alci", "awoe"]
HEADERS = {"User-Agent": "RoguePlaneswalker/1.0", "Accept": "application/json"}
OUT = os.path.join(os.path.dirname(__file__), "..", "..", "forge-gui", "res", "rogue", "ui", "brand", "art-cards.txt")
MARGIN = 0.08  # the best turn must beat the others by this much, or the card is left out


def get(url, as_json=True):
    for attempt in range(4):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers=HEADERS), timeout=30) as r:
                data = r.read()
            time.sleep(0.1)
            return json.loads(data) if as_json else data
        except urllib.error.HTTPError as e:
            if e.code == 404:
                return None
            time.sleep(1 + attempt)
    return None


def gray(img, w, h):
    return np.asarray(img.convert("L").resize((w, h), Image.BILINEAR)).astype(np.float32)


def match(card, crop):
    """How well the regular art crop fits the Art Card, upright and turned each way (0, 90, 270)."""
    scores = {}
    for turn in (0, 90, 270):
        c = card.rotate(turn, expand=True)
        scale = 96 / max(c.size)
        w, h = int(c.width * scale), int(c.height * scale)
        a = gray(c, w, h)
        best = -1.0
        for k in np.linspace(0.45, 1.0, 12):
            tw = int(w * k)
            th = int(tw * crop.height / crop.width)
            if th > h:
                th = h
                tw = int(th * crop.width / crop.height)
            if tw < 12 or th < 8 or tw > w:
                continue
            t = gray(crop, tw, th)
            t = (t - t.mean()) / (t.std() + 1e-6)
            win = sliding_window_view(a, (th, tw))
            ncc = (win * t).mean(axis=(-1, -2)) / (win.std(axis=(-1, -2)) + 1e-6)
            best = max(best, float(ncc.max()))
        scores[turn] = best
    return scores


def turn_of(card_json):
    face = card_json["card_faces"][0]
    ill = face.get("illustration_id")
    if not ill:
        return None
    q = urllib.parse.urlencode({"q": f"illustrationid:{ill} -layout:art_series", "unique": "art"})
    found = get("https://api.scryfall.com/cards/search?" + q)
    if not found or not found.get("data"):
        return None
    regular = found["data"][0]
    crop_url = (regular.get("image_uris") or regular["card_faces"][0]["image_uris"])["art_crop"]
    for f in regular.get("card_faces") or []:
        if f.get("illustration_id") == ill and f.get("image_uris"):
            crop_url = f["image_uris"]["art_crop"]
    crop = get(crop_url, as_json=False)
    small = get(face["image_uris"]["small"], as_json=False)
    if not crop or not small:
        return None
    scores = match(Image.open(io.BytesIO(small)), Image.open(io.BytesIO(crop)))
    ranked = sorted(scores.values())
    if ranked[-1] - ranked[-2] < MARGIN:
        return None
    return max(scores, key=scores.get)


def main():
    lines = []
    left_out = 0
    for code in SETS:
        url = f"https://api.scryfall.com/cards/search?q=set%3A{code}&unique=prints&order=set"
        while url:
            page = get(url)
            for card in page["data"]:
                face = (card.get("card_faces") or [card])[0]
                image = (face.get("image_uris") or {}).get("large")
                turn = turn_of(card) if image else None
                if turn is None or turn == 0:  # só as de arte deitada (André, 20/12)
                    left_out += 1
                    continue
                name = face.get("name", card["name"]).replace("|", "/")
                artist = (face.get("artist") or card.get("artist") or "").replace("|", "/")
                lines.append("|".join([code, card["collector_number"], name, artist, image.split("?")[0], str(turn)]))
            url = page.get("next_page")
        print(code, len(lines), flush=True)
    with open(OUT, "w", encoding="utf-8") as f:
        f.write("# Art Cards (Art Series) do banner da tela principal. Gerado por tools/marca-rogue/listar-art-cards.py\n")
        f.write("# set|número|nome|artista|imagem|giro anti-horário que deixa a arte em pé\n")
        f.write("\n".join(lines) + "\n")
    print(len(lines), "Art Cards,", left_out, "deixadas de fora, em", os.path.normpath(OUT))


if __name__ == "__main__":
    main()
