#!/usr/bin/env python3
"""Monta o APK do Rogue Planeswalker: a versao web do jogo dentro de um app de Android.

Uso: python3 tools/pacote-android/montar.py --web forge-gui-web-...-jar-with-dependencies.jar \
         --res pasta/res --saida RoguePlaneswalker.apk [--versao 7] [--chave chave.jks] [--teste]

--res e a pasta res ja enxuta por tools/pacote-windows/enxugar.py (cardsfolder.zip unico).
A senha da chave vem da variavel ROGUE_ANDROID_SENHA. Sem --chave, o APK sai com uma chave de teste.
Precisa de ANDROID_HOME com platforms;android-35 e build-tools;35.0.0, e de um JDK 17 ou mais novo.

1. Do jar da web saem a janela do servidor (Swing) e o que so existe em computador.
2. As classes do Forge que desenham com java.awt passam a usar rogue-android/src/forge/droid/awt.
3. O D8 converte tudo para Android, com as partes do Java que celulares antigos nao tem.
"""
import argparse
import datetime
import os
import shutil
import subprocess
import sys
import tempfile
import urllib.request
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / "rogue-android"
MAVEN = "https://dl.google.com/dl/android/maven2/com/android/tools/"
TOOLS = {"r8": "r8/8.9.35/r8-8.9.35.jar",
         "libs": "desugar_jdk_libs_nio/2.1.5/desugar_jdk_libs_nio-2.1.5.jar",
         "conf": "desugar_jdk_libs_configuration_nio/2.1.5/desugar_jdk_libs_configuration_nio-2.1.5.jar"}
MIN_API = "26"
# Bibliotecas de outros modos do Forge, ou so de computador, que a versao web em um celular nunca chama
LEFT_OUT = ("forge/web/console/", "META-INF/native", "META-INF/maven/", "META-INF/versions/", "META-INF/proguard/", "META-INF/com.android",
            "META-INF/INDEX.LIST", "META-INF/MANIFEST.MF", "OSGI-INF/", "module-info.class", "net/jpountz/util/darwin/", "net/jpountz/util/linux/",
            "net/jpountz/util/windows/", "about", "javax/annotation/",
            "com/twelvemonkeys/", "META-INF/services/javax.imageio.")


def run(*command) -> None:
    done = subprocess.run([str(c) for c in command], stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
    if done.returncode:
        sys.exit(f"{done.stdout[-6000:]}\nFalhou: {Path(str(command[0])).name}")


def fetch(cache: Path) -> dict:
    cache.mkdir(parents=True, exist_ok=True)
    found = {}
    for name, path in TOOLS.items():
        found[name] = cache / Path(path).name
        if not found[name].exists():
            urllib.request.urlretrieve(MAVEN + path, found[name])
    return found


def split(web: Path, forge: Path, others: Path, resources: Path) -> None:
    """As classes do Forge, as das bibliotecas e os arquivos que o jogo le de dentro do jar."""
    with zipfile.ZipFile(web) as jar, zipfile.ZipFile(forge, "w") as ours, zipfile.ZipFile(others, "w") as theirs, \
            zipfile.ZipFile(resources, "w", zipfile.ZIP_DEFLATED) as files:
        for entry in jar.infolist():
            name = entry.filename
            if entry.is_dir() or name.startswith(LEFT_OUT) or name.endswith((".so", ".dll", ".dylib", ".jnilib", ".RSA", ".SF", ".DSA")):
                continue
            target = files if not name.endswith(".class") else ours if name.startswith("forge/") else theirs
            target.writestr(zipfile.ZipInfo(name), jar.read(entry), compress_type=target.compression)


def pack_res(res: Path, out: Path) -> int:
    files = sorted(p for p in res.rglob("*") if p.is_file())
    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as zipped:
        for file in files:
            zipped.write(file, "res/" + file.relative_to(res).as_posix())
    return len(files)


def icons(work: Path) -> None:
    from PIL import Image
    emblem = Image.open(ROOT / "forge-gui/res/rogue/ui/brand/emblem.png").convert("RGBA")
    (work / "drawable").mkdir(parents=True)
    emblem.save(work / "drawable" / "emblem.png")
    for folder, size in {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}.items():
        place = work / f"mipmap-{folder}"
        place.mkdir()
        emblem.resize((size, size), Image.LANCZOS).save(place / "ic_launcher.png")
        # O icone adaptavel tem 108 partes, das quais as 66 do meio nunca sao cortadas
        whole = size * 108 // 48
        inner = whole * 66 // 108
        front = Image.new("RGBA", (whole, whole))
        front.paste(emblem.resize((inner, inner), Image.LANCZOS), ((whole - inner) // 2,) * 2)
        front.save(place / "ic_front.png")
    (work / "mipmap-anydpi-v26").mkdir()
    (work / "mipmap-anydpi-v26" / "ic_launcher.xml").write_text(
        '<?xml version="1.0" encoding="utf-8"?>\n<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
        '    <background android:drawable="@color/ground" />\n    <foreground android:drawable="@mipmap/ic_front" />\n</adaptive-icon>\n')


def main() -> None:
    ask = argparse.ArgumentParser()
    ask.add_argument("--web", type=Path, required=True)
    ask.add_argument("--res", type=Path, required=True)
    ask.add_argument("--saida", type=Path, required=True)
    ask.add_argument("--versao", type=int, default=1)
    ask.add_argument("--chave", type=Path)
    ask.add_argument("--teste", action="store_true", help="deixa os testes automaticos mexerem na pagina; nao publique")
    ask.add_argument("--ferramentas", type=Path, default=Path.home() / ".cache/rogue-android")
    args = ask.parse_args()
    sdk = Path(os.environ["ANDROID_HOME"])
    tools = sdk / "build-tools/35.0.0"
    android = sdk / "platforms/android-35/android.jar"
    got = fetch(args.ferramentas)
    config = args.ferramentas / "desugar.json"
    with zipfile.ZipFile(got["conf"]) as jar:
        config.write_bytes(jar.read("META-INF/desugar/d8/desugar.json"))

    with tempfile.TemporaryDirectory(prefix="rogue-apk") as folder:
        work = Path(folder)
        split(args.web, work / "forge.jar", work / "others.jar", work / "files.zip")
        icons(work / "res")
        run(tools / "aapt2", "compile", "--dir", work / "res", "-o", work / "made.flata")
        run(tools / "aapt2", "compile", "--dir", APP / "res", "-o", work / "ours.flata")
        assets = work / "assets"
        assets.mkdir()
        (assets / "res.count").write_text(str(pack_res(args.res, assets / "res.zip")))
        shutil.copy(ROOT / "forge-gui/res/rogue/ui/fonts/RogueTitle-Bold.ttf", assets / "title.ttf")
        # Licencas, creditos e o endereco do codigo-fonte (GPLv3), como no pacote do Windows
        notices = shutil.copytree(ROOT / "windows/licencas", assets / "licencas")
        commit = subprocess.run(["git", "-C", ROOT, "rev-parse", "HEAD"], stdout=subprocess.PIPE, text=True, check=True).stdout.strip()
        credits = (ROOT / "windows/CREDITOS-E-LICENCAS.txt").read_text(encoding="utf-8").replace("@COMMIT@", commit)
        java = "  Eclipse Temurin (Java 17): avisos em licencas/java.zip\n"
        if java not in credits:
            sys.exit("CREDITOS-E-LICENCAS.txt mudou: confira o trecho sobre o Java")
        credits = credits.replace(java, "  desugar_jdk_libs, partes do OpenJDK para Android (GPLv2 com Classpath Exception)\n"
                                        "    https://github.com/google/desugar_jdk_libs\n")
        (notices / "CREDITOS-E-LICENCAS.txt").write_text(credits, encoding="utf-8")
        shutil.copy(ROOT / "LICENSE", notices / "LICENSE.txt")
        shutil.copy(ROOT / "docs/Credit-and-Thanks.md", notices / "Forge-creditos.md")
        now = datetime.date.today()
        run(tools / "aapt2", "link", "-o", work / "app.apk", "-I", android, "--manifest", APP / "AndroidManifest.xml",
            "-A", assets, "--java", work / "gen", "--auto-add-overlay", "--min-sdk-version", MIN_API, "--target-sdk-version", "35",
            "--version-code", str(args.versao), "--version-name", f"{now:%Y.%m.%d}.{args.versao}",
            *(["--debug-mode"] if args.teste else []), work / "made.flata", work / "ours.flata")

        (work / "tool").mkdir()
        run("javac", "-nowarn", "-cp", got["r8"], "-d", work / "tool", ROOT / "tools/pacote-android/Mover.java")
        run("java", "-cp", f"{got['r8']}{os.pathsep}{work / 'tool'}", "Mover", "--input", work / "forge.jar",
            "--output", work / "moved.jar", "--map", "java.awt.**->forge.droid.awt", "--map", "javax.imageio.**->forge.droid.imageio")
        sources = [*(APP / "src").rglob("*.java"), *(work / "gen").rglob("*.java")]
        run("javac", "-nowarn", "--release", "17", "-encoding", "UTF-8", "-cp", os.pathsep.join(map(str, (android, work / "moved.jar", work / "others.jar"))),
            "-d", work / "app", *sources)
        run("jar", "cf", work / "app.jar", "-C", work / "app", ".")

        dex = work / "dex"
        dex.mkdir()
        common = ("--release", "--lib", android, "--min-api", MIN_API)
        run("java", "-Xmx3g", "-cp", got["r8"], "com.android.tools.r8.D8", *common, "--desugared-lib", config, "--output", dex,
            work / "app.jar", work / "moved.jar", work / "others.jar")
        later = work / "later"
        later.mkdir()
        run("java", "-Xmx2g", "-cp", got["r8"], "com.android.tools.r8.L8", *common, "--desugared-lib", config, "--output", later,
            got["libs"], got["conf"])

        unsigned = work / "unsigned.apk"
        shutil.copy(work / "app.apk", unsigned)
        with zipfile.ZipFile(unsigned, "a", zipfile.ZIP_DEFLATED, compresslevel=9) as apk, zipfile.ZipFile(work / "files.zip") as files:
            count = 0
            for part in [*sorted(dex.glob("*.dex"), key=lambda p: (len(p.name), p.name)), *sorted(later.glob("*.dex"))]:
                count += 1
                apk.write(part, "classes.dex" if count == 1 else f"classes{count}.dex")
            taken = set(apk.namelist())
            for name in files.namelist():
                if name not in taken:
                    apk.writestr(name, files.read(name))
        run(tools / "zipalign", "-f", "-p", "4", unsigned, work / "aligned.apk")
        key = args.chave
        if key is None:
            key = args.ferramentas / "teste.jks"
            os.environ["ROGUE_ANDROID_SENHA"] = "rogue-teste"
            if not key.exists():
                run("keytool", "-genkeypair", "-keystore", key, "-storepass", "rogue-teste", "-alias", "rogue", "-keyalg", "RSA",
                    "-keysize", "2048", "-validity", "10000", "-dname", "CN=Rogue Planeswalker (teste)")
        run(tools / "apksigner", "sign", "--ks", key, "--ks-pass", "env:ROGUE_ANDROID_SENHA", "--out", args.saida, work / "aligned.apk")
        run(tools / "apksigner", "verify", args.saida)
        print(f"{args.saida}: {args.saida.stat().st_size / 1e6:.0f} MB, {count} arquivos dex")


if __name__ == "__main__":
    main()
