#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Генерация иконки приложения «Монетница» из исходной картинки.

Источник: design/icon/coin-source.png — монета с чёрным тенге на прозрачном фоне.
Если у картинки уже есть прозрачность, монета берётся как есть; если фон непрозрачный
(старый design/icon/coin-source.jpg), монета вырезается по кругу.
Скрипт собирает:
  * mipmap-*/ic_launcher.png         — обычная иконка (скруглённый квадрат);
  * mipmap-*/ic_launcher_round.png   — круглая иконка;
  * mipmap-*/ic_launcher_foreground.png — передний слой adaptive icon;
  * mipmap-anydpi-v26/ic_launcher*.xml   — adaptive icon (Android 8+);
  * design/icon/preview.png          — как выглядит на светлом и тёмном фоне.

Запуск из папки приложения:
    python tools/make_app_icon.py
"""
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "design", "icon", "coin-source.png")
RES = os.path.join(ROOT, "app", "src", "main", "res")

LEGACY = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
FOREGROUND = {"mdpi": 108, "hdpi": 162, "xhdpi": 216, "xxhdpi": 324, "xxxhdpi": 432}
BACKGROUND_TOP = (22, 34, 62)     # центр — чуть светлее
BACKGROUND_EDGE = (7, 12, 26)     # края — глубокая синева источника


def coin_image():
    """Монета с прозрачным фоном, квадратная."""
    im = Image.open(SRC)
    if im.mode in ("RGBA", "LA"):
        alpha = im.convert("RGBA").getchannel("A")
        if alpha.getextrema()[0] < 250:
            # готовая прозрачная картинка: обрезаем пустые поля (шумовые пиксели не считаем)
            visible = alpha.point(lambda v: 255 if v > 8 else 0)
            box = visible.getbbox()
            if box is None:
                raise SystemExit("прозрачная картинка пустая")
            crop = im.convert("RGBA").crop(box)
            side = max(crop.size)
            square = Image.new("RGBA", (side, side), (0, 0, 0, 0))
            square.alpha_composite(crop, ((side - crop.width) // 2, (side - crop.height) // 2))
            return square

    im = im.convert("RGB")
    px = np.asarray(im).astype(np.int16)
    r, g, b = px[..., 0], px[..., 1], px[..., 2]
    # золото: тёплые светлые пиксели; чёрные квадраты и знак тенге внутрь круга попадают сами
    gold = (r > 90) & (r > b + 18) & (g > 55)
    ys, xs = np.where(gold)
    if len(xs) == 0:
        raise SystemExit("не нашёл монету на исходной картинке")
    x0, x1, y0, y1 = xs.min(), xs.max(), ys.min(), ys.max()
    cx, cy = (x0 + x1) / 2.0, (y0 + y1) / 2.0
    rad = max(x1 - x0, y1 - y0) / 2.0 + 1.5

    w, h = im.size
    scale = 4
    mask = Image.new("L", (w * scale, h * scale), 0)
    ImageDraw.Draw(mask).ellipse(
        [(cx - rad) * scale, (cy - rad) * scale,
         (cx + rad) * scale, (cy + rad) * scale], fill=255)
    mask = mask.resize((w, h), Image.LANCZOS)

    out = im.convert("RGBA")
    out.putalpha(mask)
    box = (max(0, int(round(cx - rad)) - 2), max(0, int(round(cy - rad)) - 2),
           min(w, int(round(cx + rad)) + 3), min(h, int(round(cy + rad)) + 3))
    coin = out.crop(box)
    # квадрат по большей стороне, чтобы монета не смещалась при ресайзе
    side = max(coin.size)
    square = Image.new("RGBA", (side, side), (0, 0, 0, 0))
    square.paste(coin, ((side - coin.width) // 2, (side - coin.height) // 2), coin)
    return square


def background(size):
    """Тёмно-синий фон с лёгким светом в центре, как в источнике."""
    yy, xx = np.mgrid[0:size, 0:size]
    c = (size - 1) / 2.0
    d = np.sqrt((xx - c) ** 2 + (yy - c) ** 2) / (size * 0.62)
    d = np.clip(d, 0, 1)[..., None]
    inner = np.array(BACKGROUND_TOP, dtype=np.float32)
    outer = np.array(BACKGROUND_EDGE, dtype=np.float32)
    arr = inner * (1 - d) + outer * d
    return Image.fromarray(arr.astype(np.uint8), "RGB")


def rounded_mask(size, radius):
    scale = 4
    m = Image.new("L", (size * scale, size * scale), 0)
    ImageDraw.Draw(m).rounded_rectangle(
        [0, 0, size * scale - 1, size * scale - 1], radius=radius * scale, fill=255)
    return m.resize((size, size), Image.LANCZOS)


def circle_mask(size):
    scale = 4
    m = Image.new("L", (size * scale, size * scale), 0)
    ImageDraw.Draw(m).ellipse([0, 0, size * scale - 1, size * scale - 1], fill=255)
    return m.resize((size, size), Image.LANCZOS)


def shadow_under(size, x, y, d):
    """Мягкая тень под монетой, чтобы она не сливалась с фоном."""
    layer = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    ImageDraw.Draw(layer).ellipse(
        [x - d * 0.01, y + d * 0.04, x + d * 1.01, y + d * 1.06],
        fill=(0, 0, 0, 130))
    return layer.filter(ImageFilter.GaussianBlur(max(2, size * 0.018)))


def compose(size, coin, round_shape):
    bg = background(size).convert("RGBA")
    d = int(round(size * (0.78 if round_shape else 0.80)))
    c = coin.resize((d, d), Image.LANCZOS)
    x = (size - d) // 2
    y = (size - d) // 2
    bg = Image.alpha_composite(bg, shadow_under(size, x, y, d))
    bg.alpha_composite(c, (x, y))
    mask = circle_mask(size) if round_shape else rounded_mask(size, size * 0.22)
    bg.putalpha(mask)
    return bg


def foreground(size, coin):
    """Передний слой adaptive icon: только монета, без фона."""
    d = int(round(size * 0.60))
    c = coin.resize((d, d), Image.LANCZOS)
    canvas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    canvas.alpha_composite(c, ((size - d) // 2, (size - d) // 2))
    return canvas


def write_png(path, im):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    im.save(path, optimize=True)


def main():
    coin = coin_image()
    write_png(os.path.join(ROOT, "design", "icon", "coin-transparent.png"), coin)

    for dpi, size in LEGACY.items():
        folder = os.path.join(RES, "mipmap-" + dpi)
        write_png(os.path.join(folder, "ic_launcher.png"), compose(size, coin, False))
        write_png(os.path.join(folder, "ic_launcher_round.png"), compose(size, coin, True))

    for dpi, size in FOREGROUND.items():
        folder = os.path.join(RES, "mipmap-" + dpi)
        write_png(os.path.join(folder, "ic_launcher_foreground.png"), foreground(size, coin))

    anydpi = os.path.join(RES, "mipmap-anydpi-v26")
    os.makedirs(anydpi, exist_ok=True)
    xml = ("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
           "<adaptive-icon xmlns:android=\"http://schemas.android.com/apk/res/android\">\n"
           "    <background android:drawable=\"@drawable/ic_launcher_background\" />\n"
           "    <foreground android:drawable=\"@mipmap/ic_launcher_foreground\" />\n"
           "</adaptive-icon>\n")
    for name in ("ic_launcher.xml", "ic_launcher_round.xml"):
        with open(os.path.join(anydpi, name), "w", encoding="utf-8") as f:
            f.write(xml.replace("\n", "\r\n"))

    # Превью: как смотрится на светлом, сером и тёмном фоне.
    tile = 220
    pad = 24
    W = tile * 3 + pad * 4
    H = tile + pad * 2
    preview = Image.new("RGB", (W, H), (240, 240, 238))
    d = ImageDraw.Draw(preview)
    bgs = [(255, 255, 255), (120, 124, 130), (18, 18, 18)]
    for i, color in enumerate(bgs):
        d.rectangle([pad + i * (tile + pad), pad, pad + i * (tile + pad) + tile - 1,
                     pad + tile - 1], fill=color)
    ico = compose(tile, coin, False)
    rnd = compose(tile, coin, True)
    preview.paste(ico, (pad, pad), ico)
    preview.paste(rnd, (pad * 2 + tile, pad), rnd)

    # adaptive: лаунчер видит центральные 72 из 108 dp и обрезает маской
    full = foreground(432, coin)
    bg = background(432).convert("RGBA")
    bg.alpha_composite(full)
    crop = 432 * 72 // 108
    off = (432 - crop) // 2
    ad = bg.crop((off, off, off + crop, off + crop)).resize((tile, tile), Image.LANCZOS)
    ad.putalpha(circle_mask(tile))
    preview.paste(ad, (pad * 3 + tile * 2, pad), ad)
    write_png(os.path.join(ROOT, "design", "icon", "preview.png"), preview)

    print("готово:")
    for dpi, size in LEGACY.items():
        print("  mipmap-%s: %d px" % (dpi, size))
    print("  адаптивная иконка: mipmap-anydpi-v26/ic_launcher*.xml")
    print("  превью: design/icon/preview.png")


if __name__ == "__main__":
    main()
