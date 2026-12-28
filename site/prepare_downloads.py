#!/usr/bin/env python3
"""Prepara o APK versionado e os redirects do Downloader (codigo 2899285).

O Downloader guarda o arquivo baixado pelo nome. Quando o link termina sempre
em Raptor-FireTV.apk, ele pode reaproveitar o APK antico (1.3.3) do cache.
Por isso o link fixo do codigo 2899285 (/download/Raptor-FireTV.apk) passa a
redirecionar para um arquivo com o versionCode no nome: a cada build o nome
muda, o Downloader baixa um arquivo novo e nunca fica preso numa versao velha.
"""

import argparse
import hashlib
import json
import re
import shutil
from pathlib import Path

SITE = Path(__file__).resolve().parent
GRADLE = SITE.parent / "app" / "build.gradle.kts"
PUBLIC = SITE / "public"
DOWNLOAD = PUBLIC / "download"


def read_version():
    text = GRADLE.read_text(encoding="utf-8")
    code = re.search(r"^\s*versionCode\s*=\s*(\d+)", text, re.M)
    name = re.search(r'^\s*versionName\s*=\s*"([^"]+)"', text, re.M)
    if not code or not name:
        raise SystemExit("Nao foi possivel ler versionCode/versionName do build.gradle.kts")
    return int(code.group(1)), name.group(1)


def sha256(path):
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(1024 * 1024), b""):
            h.update(chunk)
    return h.hexdigest()


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--firetv", type=Path, default=SITE.parent / "Raptor-FireTV.apk")
    ap.add_argument("--release", type=Path, default=SITE.parent / "Raptor-release.apk")
    args = ap.parse_args()

    code, name = read_version()
    DOWNLOAD.mkdir(parents=True, exist_ok=True)
    redirects = []
    info = {
        "versionCode": code,
        "versionName": name,
        "base": "https://raptor-player.netlify.app",
    }

    variants = [
        ("firetv", args.firetv, "Raptor-FireTV", "Raptor-FireTV.apk", "/f"),
        ("release", args.release, "Raptor-release", "Raptor-release.apk", "/a"),
    ]
    for key, src, base, stable, short in variants:
        if src.is_file():
            target = f"{base}-v{code}.apk"
            for old in DOWNLOAD.glob(f"{base}-v*.apk"):
                if old.name != target:
                    old.unlink()
            dest_path = DOWNLOAD / target
            shutil.copyfile(src, dest_path)
            dest = f"/download/{target}"
            redirects.append(f"{short}   {dest}   302")
            redirects.append(f"/download/{stable}   {dest}   302!")
            info[key] = {
                "url": f"https://raptor-player.netlify.app{dest}",
                "sha256": sha256(dest_path),
            }
            print(f"{key}: /download/{stable} -> {dest} ({dest_path.stat().st_size} bytes)")
        else:
            redirects.append(f"{short}   /download/{stable}   302")
            print(f"{key}: arquivo ausente ({src}), mantendo /download/{stable}")

    (PUBLIC / "_redirects").write_text("\n".join(redirects) + "\n", encoding="utf-8")
    (DOWNLOAD / "version.json").write_text(
        json.dumps(info, indent=2, ensure_ascii=False) + "\n", encoding="utf-8"
    )
    print(f"versao {name} (code {code}) pronta para o Downloader 2899285")


if __name__ == "__main__":
    main()
