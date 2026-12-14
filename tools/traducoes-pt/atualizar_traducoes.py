#!/usr/bin/env python3
"""
Adds the Portuguese names, type lines and rules text of the Standard cards that Forge's
translation file does not have yet (forge-gui/res/languages/cardnames-pt-BR.txt).

The texts come from the cards printed in Portuguese, as Scryfall lists them
(https://scryfall.com/docs/api). Lines already in the file are never changed; new ones
are added at the end. Cards with no Portuguese print stay in English.

Usage, from the repository root:
    python3 tools/traducoes-pt/atualizar_traducoes.py            # all Standard sets
    python3 tools/traducoes-pt/atualizar_traducoes.py FDN BLB    # only these sets
    python3 tools/traducoes-pt/atualizar_traducoes.py --self-test
"""
import json
import os
import re
import sys
import time
import urllib.parse
import urllib.request

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
TRANSLATIONS = os.path.join(ROOT, "forge-gui", "res", "languages", "cardnames-pt-BR.txt")
STANDARD = os.path.join(ROOT, "forge-gui", "res", "formats", "Sanctioned", "Standard.txt")
EDITIONS = os.path.join(ROOT, "forge-gui", "res", "editions")
API = "https://api.scryfall.com/cards/search"
HEADERS = {"User-Agent": "RoguePlaneswalker-translations/1.0", "Accept": "application/json"}


def standard_sets():
    text = open(STANDARD, encoding="utf-8").read()
    return [s.strip() for s in re.search(r"^Sets:(.*)$", text, re.M).group(1).split(",") if s.strip()]


def scryfall_code(forge_code):
    """Forge and Scryfall mostly share set codes; an edition file can name Scryfall's own."""
    for name in os.listdir(EDITIONS):
        if not name.endswith(".txt"):
            continue
        text = open(os.path.join(EDITIONS, name), encoding="utf-8", errors="replace").read()
        if re.search(r"^Code=" + re.escape(forge_code) + r"\s*$", text, re.M):
            m = re.search(r"^ScryfallCode=(\S+)", text, re.M)
            return (m.group(1) if m else forge_code).lower()
    return forge_code.lower()


def clean(value):
    """One field of the translation file: no field separator, line breaks written as \\n."""
    value = (value or "").replace("|", "/").replace("\r", "")
    return value.replace("\n", "\\n").strip()


def lines_for(card):
    """Translation lines (English name -> Portuguese) for one Scryfall card, one per face."""
    faces = card.get("card_faces") if card.get("card_faces") else [card]
    out = []
    for face in faces:
        english = face.get("name")
        printed = face.get("printed_name") or (card.get("printed_name") if len(faces) == 1 else None)
        if not english or not printed:
            continue
        type_line = face.get("printed_type_line") or (card.get("printed_type_line") if len(faces) == 1 else "")
        text = face.get("printed_text") or (card.get("printed_text") if len(faces) == 1 else "")
        out.append((english, "|".join([clean(english), clean(printed), clean(type_line), clean(text)])))
    return out


def fetch_set(code):
    query = urllib.parse.urlencode({"q": "set:%s lang:pt" % code, "unique": "prints"})
    url = API + "?" + query
    cards = []
    while url:
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers=HEADERS), timeout=60) as response:
                page = json.load(response)
        except urllib.error.HTTPError as e:
            if e.code == 404:  # no Portuguese print in this set
                return cards
            raise
        cards.extend(page.get("data", []))
        url = page.get("next_page") if page.get("has_more") else None
        time.sleep(0.12)  # Scryfall asks for at most 10 requests a second
    return cards


def merge(existing_lines, cards):
    """The lines to add: one per face whose English name the file does not have yet."""
    known = {line.split("|", 1)[0] for line in existing_lines if line}
    added = []
    for card in cards:
        for english, line in lines_for(card):
            if english not in known:
                known.add(english)
                added.append(line)
    return added


def main(args):
    sets = [a.upper() for a in args] or standard_sets()
    existing = open(TRANSLATIONS, encoding="utf-8").read().split("\n")
    added = []
    for code in sets:
        cards = fetch_set(scryfall_code(code))
        new = merge(existing + added, cards)
        added.extend(new)
        print("%s: %d cards in Portuguese, %d new translations" % (code, len(cards), len(new)))
    if added:
        text = open(TRANSLATIONS, encoding="utf-8").read()
        if not text.endswith("\n"):
            text += "\n"
        with open(TRANSLATIONS, "w", encoding="utf-8", newline="\n") as f:
            f.write(text + "\n".join(added) + "\n")
    print("Total: %d new lines in %s" % (len(added), os.path.relpath(TRANSLATIONS, ROOT)))


def self_test():
    single = {"name": "Fiendish Panda", "printed_name": "Panda Demoníaco",
              "printed_type_line": "Criatura — Urso Demônio",
              "printed_text": "Sempre que você ganhar vida, coloque um marcador +1/+1 nesta criatura.\nQuando esta criatura morrer, faça algo|outro."}
    double = {"name": "A // B", "card_faces": [
        {"name": "A", "printed_name": "Á", "printed_type_line": "Mágica", "printed_text": "x"},
        {"name": "B", "printed_name": "Bê", "printed_type_line": "Terreno", "printed_text": ""}]}
    untranslated = {"name": "Nothing Here"}
    lines = merge(["Fiendish Panda|old|old|old"], [single])
    assert lines == [], lines
    lines = merge([], [single, double, untranslated, single])
    assert len(lines) == 3, lines
    assert lines[0].split("|") == ["Fiendish Panda", "Panda Demoníaco", "Criatura — Urso Demônio",
        "Sempre que você ganhar vida, coloque um marcador +1/+1 nesta criatura.\\nQuando esta criatura morrer, faça algo/outro."], lines[0]
    assert lines[1] == "A|Á|Mágica|x" and lines[2] == "B|Bê|Terreno|", lines
    assert all(l.count("|") == 3 for l in lines)
    assert "FDN" in standard_sets() and scryfall_code("FDN") == "fdn"
    print("self-test ok")


if __name__ == "__main__":
    if sys.argv[1:] == ["--self-test"]:
        self_test()
    else:
        main(sys.argv[1:])
