#!/usr/bin/env python3
"""Gera as fontes do Rogue Planeswalker, para o programa (TTF) e para o navegador (WOFF2).

    python3 tools/fontes-rogue/gerar-fontes.py <pasta com as fontes originais>

A pasta precisa ter, sem alteracao:
    Grenze-Bold.ttf           github.com/Omnibus-Type/Grenze  (fonts/ttf)
    SourceSans3-Regular.ttf   github.com/adobe-fonts/source-sans, ramo release (TTF)
    SourceSans3-Bold.ttf      idem
    SourceSans3-Regular.woff2, SourceSans3-Bold.woff2   idem (WOFF2/TTF)

O texto usa a Source Sans 3 como a Adobe a publica. Os titulos usam a Grenze Bold com os algarismos
da Source Sans 3 Bold, porque os da Grenze sao de altura variavel e parecem pequenos em medalhas e
precos. Como a licenca (SIL OFL 1.1) pede, a fonte modificada tem outro nome: "Rogue Title".
Precisa do fontTools e do brotli.
"""
import shutil
import sys
from pathlib import Path

from fontTools.pens.recordingPen import DecomposingRecordingPen
from fontTools.pens.ttGlyphPen import TTGlyphPen
from fontTools.ttLib import TTFont

ROOT = Path(__file__).resolve().parents[2]
DESKTOP = ROOT / "forge-gui/res/rogue/ui/fonts"
WEB = ROOT / "forge-gui-web/src/main/resources/web/fonts"
FAMILY = "Rogue Title"
BORROWED = "0123456789\u2192"


def title_font(source):
    title = TTFont(source / "Grenze-Bold.ttf")
    text = TTFont(source / "SourceSans3-Bold.ttf")
    if title["head"].unitsPerEm != text["head"].unitsPerEm:
        raise SystemExit("as duas fontes precisam ter a mesma escala")
    glyphs, names = text.getGlyphSet(), text.getBestCmap()
    order = title.getGlyphOrder()
    for char in BORROWED:
        name = "rogue%04X" % ord(char)
        shape = DecomposingRecordingPen(glyphs)
        glyphs[names[ord(char)]].draw(shape)
        pen = TTGlyphPen(None)
        shape.replay(pen)
        order.append(name)
        title["glyf"].glyphs[name] = pen.glyph()
        title["hmtx"][name] = text["hmtx"][names[ord(char)]]
        for table in title["cmap"].tables:
            if table.isUnicode():
                table.cmap[ord(char)] = name
    title.setGlyphOrder(order)
    title["glyf"].glyphOrder = order
    records = title["name"]
    notice = "%s. Digits: %s" % (records.getDebugName(0), text["name"].getDebugName(0))
    names = {0: notice, 1: FAMILY, 2: "Bold", 3: FAMILY + " Bold", 4: FAMILY + " Bold", 6: "RogueTitle-Bold"}
    records.names = [r for r in records.names if r.nameID not in names and r.nameID not in (16, 17)]
    for name_id, value in names.items():
        records.setName(value, name_id, 3, 1, 0x409)
        records.setName(value, name_id, 1, 0, 0)
    return title


def main():
    source = Path(sys.argv[1])
    DESKTOP.mkdir(parents=True, exist_ok=True)
    WEB.mkdir(parents=True, exist_ok=True)
    for weight in ("Regular", "Bold"):
        shutil.copyfile(source / f"SourceSans3-{weight}.ttf", DESKTOP / f"SourceSans3-{weight}.ttf")
        shutil.copyfile(source / f"SourceSans3-{weight}.woff2", WEB / f"SourceSans3-{weight}.woff2")
    title_font(source).save(DESKTOP / "RogueTitle-Bold.ttf")
    web = title_font(source)
    web.flavor = "woff2"
    web.save(WEB / "RogueTitle-Bold.woff2")


if __name__ == "__main__":
    main()
