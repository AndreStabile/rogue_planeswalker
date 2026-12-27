#!/usr/bin/env python3
"""Deixa a pasta "jogo" do pacote Windows mais leve, sem tirar nada do jogo.

Uso: python3 tools/pacote-windows/enxugar.py [--so-rogue] pacote/RoguePlaneswalker/jogo

1. As pastas de milhares de textos pequenos (cartas, fichas, edicoes e cartas do Rogue) viram um zip
   dentro de cada pasta, que o Forge le direto (ver PACKS). O zip fica sem compressao: assim o zip
   do pacote inteiro comprime tudo junto e o download diminui.
2. forge-web.jar perde os arquivos identicos aos de forge.jar e passa a le-los de la (Class-Path).
3. Com --so-rogue, saem os dados que so os outros modos do Forge usam e os nomes de cartas em
   linguas que nao sao portugues nem ingles.
"""
import shutil
import sys
import zipfile
from pathlib import Path


# Pasta e o nome do zip que quem le a pasta procura nela
PACKS = (("cardsfolder", "cardsfolder.zip"),  # CardStorageReader
         ("tokenscripts", "cardsfolder.zip"),  # CardStorageReader
         ("editions", "editions.zip"),  # CardEdition.Reader
         ("rogue/cards", "cards.zip"))  # RogueConfig


def pack_texts(folder: Path, name: str) -> None:
    scripts = sorted(folder.rglob("*.txt"))
    if not scripts:
        sys.exit(f"Nenhum texto em {folder}")
    target = folder / name
    with zipfile.ZipFile(target, "w", zipfile.ZIP_STORED) as out:
        for script in scripts:
            out.writestr(zipfile.ZipInfo(script.relative_to(folder).as_posix()), script.read_bytes())
    with zipfile.ZipFile(target) as check:
        if check.testzip() is not None or len(check.namelist()) != len(scripts):
            sys.exit(f"{target} saiu incompleto")
    for script in scripts:
        script.unlink()
    for sub in sorted((p for p in folder.rglob("*") if p.is_dir()), reverse=True):
        if not any(sub.iterdir()):
            sub.rmdir()
    print(f"{len(scripts)} textos em {folder.name}/{target.name}")


def share_classes(web: Path, main: Path) -> None:
    slim = web.with_suffix(".tmp")
    with zipfile.ZipFile(main) as a, zipfile.ZipFile(web) as b, \
            zipfile.ZipFile(slim, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as out:
        shared = {i.filename: (i.CRC, i.file_size) for i in a.infolist()}
        for entry in b.infolist():
            if entry.is_dir() or shared.get(entry.filename) == (entry.CRC, entry.file_size):
                continue
            data = b.read(entry)
            if entry.filename == "META-INF/MANIFEST.MF":
                data = data.rstrip() + f"\r\nClass-Path: {main.name}\r\n\r\n".encode()
            out.writestr(entry.filename, data)
    before = web.stat().st_size
    slim.replace(web)
    print(f"{web.name}: {before} -> {web.stat().st_size} bytes")


# Dados dos outros modos. O que falta aqui fica porque o Forge le ao abrir, em qualquer modo:
# quest/themes, quest/bazaar, quest/world/worlds.txt, conquest/planes/planes.txt. O Commander.dat fica
# porque um evento do Rogue sorteia um adversario com ele; o resto de deckgendecks o modo nao le.
OTHER_MODES = ("quest/duels", "quest/challenges", "quest/precons", "quest/commanderprecons",
               "puzzle", "geneticaidecks", "cube", "draft/rankings", "formats/Archived")
OTHER_MODES_BY_WORLD = ("quest/world", "conquest/planes")


def only_rogue(res: Path) -> None:
    for name in OTHER_MODES:
        shutil.rmtree(res / name)
        # O Forge reclama ao abrir se a pasta nao existe, e pastas vazias se perdem nos zips
        (res / name).mkdir()
        (res / name / ".gitkeep").touch()
    for name in OTHER_MODES_BY_WORLD:
        for world in (res / name).iterdir():
            if world.is_dir():
                shutil.rmtree(world)
    for data in (res / "deckgendecks").iterdir():
        if data.name != "Commander.dat":
            data.unlink()
    for archive in (res / "lists").glob("net-decks-archive-*.txt"):
        archive.unlink()
    for names in (res / "languages").glob("cardnames-*.txt"):
        if names.name != "cardnames-pt-BR.txt":
            names.unlink()


if __name__ == "__main__":
    game = Path(sys.argv[-1])
    if "--so-rogue" in sys.argv[1:-1]:
        only_rogue(game / "res")
    for pack in PACKS:
        pack_texts(game / "res" / pack[0], pack[1])
    share_classes(game / "forge-web.jar", game / "forge.jar")
