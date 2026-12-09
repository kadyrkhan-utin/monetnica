"""Иконки нижнего меню Монетницы: главная, смена, заправки, настройки.

Белые фигуры на прозрачном фоне; цвет задаётся в коде через colorFilter,
поэтому одна картинка работает и в тёмной, и в светлой теме.

Запуск: python tools/make_tab_icons.py
"""

from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "app" / "src" / "main" / "res" / "drawable-nodpi"
SIZE = 96
S = SIZE * 4  # рисуем крупно и уменьшаем


def canvas() -> tuple[Image.Image, ImageDraw.ImageDraw]:
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    return img, ImageDraw.Draw(img)


def home() -> Image.Image:
    img, d = canvas()
    d.polygon([(S * 0.5, S * 0.14), (S * 0.9, S * 0.46), (S * 0.1, S * 0.46)], fill="white")
    d.rounded_rectangle([S * 0.24, S * 0.44, S * 0.76, S * 0.86], radius=S * 0.04, fill="white")
    d.rectangle([S * 0.44, S * 0.6, S * 0.56, S * 0.86], fill=(0, 0, 0, 0))
    return img.resize((SIZE, SIZE), Image.LANCZOS)


def clock() -> Image.Image:
    img, d = canvas()
    d.ellipse([S * 0.1, S * 0.1, S * 0.9, S * 0.9], outline="white", width=int(S * 0.09))
    d.line([(S * 0.5, S * 0.5), (S * 0.5, S * 0.24)], fill="white", width=int(S * 0.08))
    d.line([(S * 0.5, S * 0.5), (S * 0.7, S * 0.6)], fill="white", width=int(S * 0.08))
    return img.resize((SIZE, SIZE), Image.LANCZOS)


def fuel() -> Image.Image:
    img, d = canvas()
    # корпус колонки
    d.rounded_rectangle([S * 0.18, S * 0.14, S * 0.56, S * 0.88], radius=S * 0.05, fill="white")
    # окошко
    d.rectangle([S * 0.26, S * 0.24, S * 0.48, S * 0.42], fill=(0, 0, 0, 0))
    # шланг и пистолет
    d.line([(S * 0.56, S * 0.34), (S * 0.74, S * 0.34), (S * 0.78, S * 0.6)],
           fill="white", width=int(S * 0.09), joint="curve")
    d.rounded_rectangle([S * 0.7, S * 0.6, S * 0.88, S * 0.76], radius=S * 0.04, fill="white")
    return img.resize((SIZE, SIZE), Image.LANCZOS)


def gear() -> Image.Image:
    img, d = canvas()
    cx, cy = S * 0.5, S * 0.5
    import math

    # тело шестерни
    d.ellipse([cx - S * 0.34, cy - S * 0.34, cx + S * 0.34, cy + S * 0.34], fill="white")
    # зубцы
    for i in range(8):
        a = math.pi * i / 4
        r1, r2 = S * 0.30, S * 0.44
        w = S * 0.10
        x1, y1 = cx + r1 * math.cos(a), cy + r1 * math.sin(a)
        x2, y2 = cx + r2 * math.cos(a), cy + r2 * math.sin(a)
        d.line([(x1, y1), (x2, y2)], fill="white", width=int(w))
    # отверстие
    d.ellipse([cx - S * 0.14, cy - S * 0.14, cx + S * 0.14, cy + S * 0.14], fill=(0, 0, 0, 0))
    return img.resize((SIZE, SIZE), Image.LANCZOS)


def main() -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    for name, fn in (("ic_tab_home", home), ("ic_tab_shift", clock),
                     ("ic_tab_fuel", fuel), ("ic_tab_settings", gear)):
        path = OUT / f"{name}.png"
        fn().save(path)
        print(f"{path.relative_to(ROOT)} — {SIZE}x{SIZE}")


if __name__ == "__main__":
    main()
