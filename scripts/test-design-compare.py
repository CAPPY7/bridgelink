#!/usr/bin/env python3
"""Proves design-compare.py fails on a blank page and passes a drawn one."""

import importlib.util
import sys
import tempfile
from pathlib import Path

from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
spec = importlib.util.spec_from_file_location("design_compare", HERE / "design-compare.py")
dc = importlib.util.module_from_spec(spec)
spec.loader.exec_module(dc)

SIZE = (400, 270)


def sidebar_only() -> Image.Image:
    img = Image.new("RGB", SIZE, (22, 23, 28))
    draw = ImageDraw.Draw(img)
    for y in range(10, 260, 24):
        draw.rectangle((8, y, 80, y + 14), fill=(60 + y % 120, 70, 90))
    return img


def drawn_page() -> Image.Image:
    img = sidebar_only()
    draw = ImageDraw.Draw(img)
    for i, y in enumerate(range(20, 250, 30)):
        draw.rounded_rectangle((140, y, 380, y + 22), radius=6, fill=(40 + i * 18, 44 + i * 9, 60))
        draw.text((150, y + 5), f"Row {i} text", fill=(230, 230, 235))
    return img


def run(app: Image.Image) -> int:
    with tempfile.TemporaryDirectory() as tmp:
        root = Path(tmp)
        (root / "docs" / "design").mkdir(parents=True)
        (root / "docs" / "screenshots").mkdir(parents=True)
        drawn_page().save(root / "docs" / "design" / "Home.png")
        app.save(root / "docs" / "screenshots" / "mac-design-Home.png")
        return dc.main(root, ["Home"])


def main() -> int:
    errors = []
    if not dc.page_is_blank(sidebar_only()):
        errors.append("page_is_blank missed a sidebar-only shot")
    if dc.page_is_blank(drawn_page()):
        errors.append("page_is_blank flagged a drawn page")
    if run(sidebar_only()) == 0:
        errors.append("design-compare passed a blank page")
    if run(drawn_page()) != 0:
        errors.append("design-compare failed a drawn page")
    for e in errors:
        print(e, file=sys.stderr)
    print("design-compare self-test ok" if not errors else "design-compare self-test FAILED")
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(main())
