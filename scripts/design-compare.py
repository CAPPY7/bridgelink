#!/usr/bin/env python3
"""Side-by-side check of the Mac design shots.

Fails on a missing file, a size mismatch, or a blank page (only the sidebar drew)."""

import sys
from pathlib import Path

from PIL import Image, ImageChops, ImageStat

ROOT = Path(__file__).resolve().parent.parent
NAMES = [
    "Home",
    "Notifications",
    "Messages",
    "Files",
    "Clipboard",
    "Devices",
    "Mirror",
    "Photos",
    "Settings",
]


# The page starts right of the sidebar (232 pt of 1280 pt). 30% of the width is safely past it.
PAGE_START = 0.30
MIN_SPREAD = 4.0
MIN_LEVELS = 16


def page_is_blank(image: Image.Image) -> bool:
    """True when the page area right of the sidebar is (nearly) one flat color."""
    gray = image.convert("L")
    width, height = gray.size
    if width == 0 or height == 0:
        return True
    page = gray.crop((int(width * PAGE_START), 0, width, height))
    spread = ImageStat.Stat(page).stddev[0]
    levels = len(page.getcolors(256) or [])
    return spread < MIN_SPREAD or levels < MIN_LEVELS


def main(root: Path = ROOT, names=NAMES) -> int:
    failed = False
    shots = root / "docs" / "screenshots"
    shots.mkdir(parents=True, exist_ok=True)
    for name in names:
        ref_path = root / "docs" / "design" / f"{name}.png"
        app_path = shots / f"mac-design-{name}.png"
        if not ref_path.is_file() or not app_path.is_file():
            print(f"missing {name}: design={ref_path.is_file()} app={app_path.is_file()}", file=sys.stderr)
            failed = True
            continue
        ref = Image.open(ref_path).convert("RGB")
        app = Image.open(app_path).convert("RGB")
        if ref.size != app.size:
            print(f"size mismatch {name}: design {ref.size[0]}x{ref.size[1]} app {app.size[0]}x{app.size[1]}", file=sys.stderr)
            failed = True
            continue
        if page_is_blank(app):
            print(f"blank page {name}: only the sidebar drew in mac-design-{name}.png", file=sys.stderr)
            failed = True
        overlay = Image.blend(ref, app, 0.5)
        width, height = ref.size
        canvas = Image.new("RGB", (width * 2, height * 2), (20, 21, 26))
        canvas.paste(ref, (0, 0))
        canvas.paste(app, (width, 0))
        canvas.paste(overlay, (width // 2, height))
        canvas.save(shots / f"compare-{name}.png")
        diff = ImageChops.difference(ref, app)
        stat = ImageStat.Stat(diff)
        mean = sum(stat.mean) / len(stat.mean)
        print(f"{name}: mean absolute color difference {mean:.2f}")
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main())
