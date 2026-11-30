#!/usr/bin/env python3
"""Side-by-side check of the Mac design shots. Fails only on a missing file or a size mismatch."""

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
    "Settings",
]


def main() -> int:
    failed = False
    shots = ROOT / "docs" / "screenshots"
    shots.mkdir(parents=True, exist_ok=True)
    for name in NAMES:
        ref_path = ROOT / "docs" / "design" / f"{name}.png"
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
