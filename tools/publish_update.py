"""Публикация обновления Монетницы в git-репозиторий.

Что делает:
1. берёт собранный release-APK из app/build/outputs/apk/release/Monetnica-<версия>.apk;
2. копирует его в apk/ (эта папка попадает в git, для неё сделано исключение в .gitignore);
3. считает SHA-256;
4. пишет update.json, который программа читает при проверке обновлений.

После запуска остаётся только закоммитить и отправить в GitHub:

    git add apk update.json
    git commit -m "release: 0.5"
    git push

Запуск: python tools/publish_update.py --notes "что нового"
"""

from __future__ import annotations

import argparse
import hashlib
import json
import re
import shutil
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
RAW = "https://raw.githubusercontent.com/kadyrkhan-utin/monetnica/main"


def read_version() -> tuple[int, str]:
    text = (ROOT / "app" / "build.gradle").read_text(encoding="utf-8")
    code = re.search(r"versionCode\s+(\d+)", text)
    name = re.search(r"versionName\s+'([^']+)'", text)
    if not code or not name:
        sys.exit("не нашёл versionCode/versionName в app/build.gradle")
    return int(code.group(1)), name.group(1)


def sha256(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(1 << 16), b""):
            h.update(chunk)
    return h.hexdigest()


def main() -> None:
    parser = argparse.ArgumentParser(description="Публикация обновления Монетницы")
    parser.add_argument("--notes", default="", help="что нового, одной строкой")
    args = parser.parse_args()

    code, name = read_version()
    src = ROOT / "app" / "build" / "outputs" / "apk" / "release" / f"Monetnica-{name}.apk"
    if not src.exists():
        sys.exit(f"нет файла сборки: {src}\nсначала: gradle assembleRelease")

    apk_dir = ROOT / "apk"
    apk_dir.mkdir(exist_ok=True)
    dst = apk_dir / f"Monetnica-{name}.apk"
    shutil.copy2(src, dst)

    digest = sha256(dst)
    url = f"{RAW}/apk/{dst.name}"
    data = {
        "versionCode": code,
        "versionName": name,
        "url": url,
        "sha256": digest,
        "notes": args.notes.strip(),
        "sizeBytes": dst.stat().st_size,
    }
    (ROOT / "update.json").write_text(
        json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8"
    )

    print(f"APK:      {dst.relative_to(ROOT)}  ({dst.stat().st_size} байт)")
    print(f"SHA-256:  {digest}")
    print(f"Адрес:    {url}")
    print()
    print("Дальше:")
    print("  git add apk update.json")
    print(f'  git commit -m "release: {name}"')
    print("  git push")


if __name__ == "__main__":
    main()
