"""Иконка запуска «Монетницы»: стопка монет.

Векторной иконки мало: на Android 7 (API 24-25) часть лаунчеров вектор не рисует,
поэтому для них кладём обычные PNG во все плотности.

Запуск: python apps/monetnica/tools/make_icons.py
"""

from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "app" / "src" / "main" / "res"

GREEN = (14, 124, 74, 255)
GREEN_DARK = (8, 90, 54, 255)
GOLD = (245, 197, 66, 255)
GOLD_DARK = (217, 167, 43, 255)

SIZES = {
    "mipmap-mdpi": 48,
    "mipmap-hdpi": 72,
    "mipmap-xhdpi": 96,
    "mipmap-xxhdpi": 144,
    "mipmap-xxxhdpi": 192,
}


def draw_icon(size: int) -> Image.Image:
    # Рисуем в 8x и уменьшаем — так края получаются гладкими без сложной логики.
    scale = 8
    s = size * scale
    img = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)

    radius = int(s * 0.22)
    d.rounded_rectangle([0, 0, s - 1, s - 1], radius=radius, fill=GREEN)

    # Три монеты стопкой: торцом вниз, чтобы стопка читалась, а не сливалась в бокал.
    cx = s * 0.5
    coin_w = s * 0.54
    coin_h = s * 0.13
    step = s * 0.155
    top_y = s * 0.33

    for i in range(2, -1, -1):
        cy = top_y + i * step
        left, right = cx - coin_w / 2, cx + coin_w / 2
        # торец монеты
        d.rounded_rectangle(
            [left, cy, right, cy + coin_h * 0.55],
            radius=coin_h * 0.3,
            fill=GOLD_DARK,
        )
        # лицевая сторона
        d.ellipse([left, cy - coin_h / 2, right, cy + coin_h / 2], fill=GOLD)
        d.ellipse(
            [left, cy - coin_h / 2, right, cy + coin_h / 2],
            outline=GREEN_DARK,
            width=max(2, int(s * 0.011)),
        )

    return img.resize((size, size), Image.LANCZOS)


def main() -> None:
    for folder, size in SIZES.items():
        out_dir = RES / folder
        out_dir.mkdir(parents=True, exist_ok=True)
        icon = draw_icon(size)
        path = out_dir / "ic_launcher.png"
        icon.save(path)
        print(f"{path.relative_to(ROOT)} — {size}x{size}")


if __name__ == "__main__":
    main()
