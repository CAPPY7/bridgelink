#!/usr/bin/env python3
"""Build the BridgeLink app icons from the owner's pixel-art mascot.

Pixel art rules: hard edges only. Colours are snapped to a small palette, the
white background is removed with a flood fill from the border (white pixels
inside the art, like the laptop logo, stay), and every resize is either
nearest-neighbour (up) or a majority vote of palette colours (down). Nothing
is blended, so nothing is blurred.

Needs Pillow and numpy. Run from the repo root:
    python3 scripts/make-icons.py [--bg cream|teal] [--preview DIR]
Writes:
    docs/design/icon/mascot.png                         clean transparent sprite
    android/app/src/main/res/mipmap-*/ic_launcher*.png   legacy and adaptive layers
    android/app/src/main/res/drawable-nodpi/brand_mark.png  in-app logo (Home header)
    macos/AppIcon.png and macos/AppIcon.iconset/          Mac icon (build.sh runs iconutil)
"""
import argparse
from collections import deque
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
SOURCE = ROOT / "docs/design/icon/mascot-source.jpg"
CLEAN = ROOT / "docs/design/icon/mascot.png"
RES = ROOT / "android/app/src/main/res"
MAC = ROOT / "macos"

# Palette picked from the source art (k-means, then merged by hand).
PALETTE = np.array([
    [254, 132, 85],   # 0 orange body
    [213, 95, 61],    # 1 body shade
    [176, 80, 54],    # 2 deep shade
    [30, 28, 31],     # 3 laptop
    [11, 7, 7],       # 4 eyes
    [76, 66, 65],     # 5 laptop edge / coffee
    [252, 238, 214],  # 6 cup
    [239, 200, 159],  # 7 cup shade / steam
    [205, 172, 135],  # 8 cup outline
    [255, 255, 255],  # 9 laptop logo
])
BACKGROUNDS = {"cream": (255, 243, 224), "teal": (12, 107, 103)}


def clean_source() -> np.ndarray:
    """Palette index per pixel, -1 for background."""
    src = np.asarray(Image.open(SOURCE).convert("RGB")).astype(int)
    h, w, _ = src.shape
    near_white = src.min(2) > 228
    bg = np.zeros((h, w), bool)
    queue = deque()
    for x in range(w):
        for y in (0, h - 1):
            if near_white[y, x] and not bg[y, x]:
                bg[y, x] = True
                queue.append((y, x))
    for y in range(h):
        for x in (0, w - 1):
            if near_white[y, x] and not bg[y, x]:
                bg[y, x] = True
                queue.append((y, x))
    while queue:
        y, x = queue.popleft()
        for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            ny, nx = y + dy, x + dx
            if 0 <= ny < h and 0 <= nx < w and near_white[ny, nx] and not bg[ny, nx]:
                bg[ny, nx] = True
                queue.append((ny, nx))
    dist = ((src[:, :, None, :] - PALETTE[None, None]) ** 2).sum(3)
    idx = dist.argmin(2)
    idx[bg] = -1
    idx = mode_filter(idx, 2)  # removes JPEG specks, keeps edges hard
    ys, xs = np.where(idx >= 0)
    return idx[ys.min():ys.max() + 1, xs.min():xs.max() + 1]


def mode_filter(idx: np.ndarray, r: int) -> np.ndarray:
    best = np.full(idx.shape, -1)
    best_count = np.zeros(idx.shape)
    for k in range(-1, len(PALETTE)):
        m = (idx == k).astype(float)
        c = np.pad(m, ((r + 1, r), (r + 1, r))).cumsum(0).cumsum(1)
        s = c[2 * r + 1:, 2 * r + 1:] - c[:-2 * r - 1, 2 * r + 1:] - c[2 * r + 1:, :-2 * r - 1] + c[:-2 * r - 1, :-2 * r - 1]
        win = s > best_count
        best[win] = k
        best_count[win] = s[win]
    return best


def resize_index(idx: np.ndarray, w: int, h: int) -> np.ndarray:
    """Nearest-neighbour up, majority vote down. Output stays on the palette."""
    sh, sw = idx.shape
    ys = np.linspace(0, sh, h + 1)
    xs = np.linspace(0, sw, w + 1)
    out = np.full((h, w), -1)
    for j in range(h):
        y0, y1 = int(ys[j]), max(int(ys[j]) + 1, int(ys[j + 1]))
        for i in range(w):
            x0, x1 = int(xs[i]), max(int(xs[i]) + 1, int(xs[i + 1]))
            block = idx[y0:y1, x0:x1].ravel()
            values, counts = np.unique(block, return_counts=True)
            # Transparent only wins a clear majority, so thin dark details survive.
            order = np.argsort(-counts)
            pick = values[order[0]]
            if pick == -1 and len(values) > 1 and counts[order[0]] < 0.6 * block.size:
                pick = values[order[1]]
            out[j, i] = pick
    return out


def to_rgba(idx: np.ndarray) -> Image.Image:
    out = np.zeros(idx.shape + (4,), np.uint8)
    m = idx >= 0
    out[m, :3] = PALETTE[idx[m]]
    out[m, 3] = 255
    return Image.fromarray(out, "RGBA")


def sprite(idx: np.ndarray, width: int) -> Image.Image:
    sh, sw = idx.shape
    height = max(1, round(width * sh / sw))
    return to_rgba(resize_index(idx, width, height))


def mono(idx: np.ndarray) -> np.ndarray:
    """Silhouette for themed icons: eyes, coffee and the laptop logo are holes,
    and a gap separates the laptop from the body."""
    keep = idx >= 0
    keep &= ~np.isin(idx, [4, 9])
    h, w = idx.shape
    dark = np.isin(idx, [3, 5])
    # Coffee: dark pixels in the cup area (left fifth of the art).
    coffee = dark.copy()
    coffee[:, w // 5:] = False
    keep &= ~coffee
    # Gap between laptop and body.
    body = np.isin(idx, [0, 1, 2])
    r = max(2, w // 90)
    near_body = np.zeros_like(body)
    for dy in range(-r, r + 1):
        for dx in range(-r, r + 1):
            near_body |= np.roll(np.roll(body, dy, 0), dx, 1)
    keep &= ~(dark & near_body)
    return keep


def safe_width(idx: np.ndarray, radius_dp: float) -> float:
    """Widest art (in dp) whose farthest opaque pixel stays inside the safe circle."""
    ys, xs = np.where(idx >= 0)
    h, w = idx.shape
    far = np.sqrt(((xs + 0.5 - w / 2) / w) ** 2 + ((ys + 0.5 - h / 2) / w) ** 2).max()
    return radius_dp / far


def place(canvas: Image.Image, art: Image.Image) -> None:
    x = (canvas.width - art.width) // 2
    y = (canvas.height - art.height) // 2
    canvas.alpha_composite(art, (x, y))


def shape(size: int, colour, radius_frac: float | None) -> Image.Image:
    """Background tile. Only this plain shape gets smooth edges; the art never does."""
    big = size * 4
    mask = Image.new("L", (big, big), 0)
    d = ImageDraw.Draw(mask)
    if radius_frac is None:
        d.ellipse([0, 0, big - 1, big - 1], fill=255)
    else:
        d.rounded_rectangle([0, 0, big - 1, big - 1], radius=int(big * radius_frac), fill=255)
    img = Image.new("RGBA", (size, size), colour + (255,))
    img.putalpha(mask.resize((size, size), Image.LANCZOS))
    return img


def rounded(size: int, colour, radius_frac: float) -> Image.Image:
    return shape(size, colour, radius_frac)


def circle(size: int, colour) -> Image.Image:
    return shape(size, colour, None)


def build(bg_name: str, preview: Path | None) -> None:
    bg = BACKGROUNDS[bg_name]
    idx = clean_source()
    CLEAN.parent.mkdir(parents=True, exist_ok=True)
    to_rgba(idx).save(CLEAN)
    mono_idx = np.where(mono(idx), 0, -1)

    art_dp = safe_width(idx, 30.0)
    densities = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}
    for name, scale in densities.items():
        folder = RES / f"mipmap-{name}"
        folder.mkdir(parents=True, exist_ok=True)
        # Adaptive layers are 108 dp. The art fits a 60 dp circle, inside the 66 dp safe zone.
        full = round(108 * scale)
        fg = Image.new("RGBA", (full, full), (0, 0, 0, 0))
        place(fg, sprite(idx, round(art_dp * scale)))
        fg.save(folder / "ic_launcher_foreground.png")
        mo = Image.new("RGBA", (full, full), (0, 0, 0, 0))
        mono_img = to_rgba(resize_index(mono_idx, round(art_dp * scale), round(art_dp * scale * idx.shape[0] / idx.shape[1])))
        arr = np.asarray(mono_img).copy()
        arr[arr[:, :, 3] > 0, :3] = 255
        place(mo, Image.fromarray(arr, "RGBA"))
        mo.save(folder / "ic_launcher_monochrome.png")
        # Legacy 48 dp icons (minSdk 26 uses the adaptive icon; these are the fallback set).
        legacy = round(48 * scale)
        square = rounded(legacy, bg, 0.22)
        place(square, sprite(idx, round(38 * scale)))
        square.save(folder / "ic_launcher.png")
        roundi = circle(legacy, bg)
        place(roundi, sprite(idx, round(34 * scale)))
        roundi.save(folder / "ic_launcher_round.png")

    nodpi = RES / "drawable-nodpi"
    nodpi.mkdir(parents=True, exist_ok=True)
    mark = rounded(168, bg, 0.26)  # 28 dp at xxxhdpi-ish, scaled by Compose
    place(mark, sprite(idx, 136))
    mark.save(nodpi / "brand_mark.png")

    # Mac: macOS icons sit on a rounded square with a margin (Big Sur grid: 824 of 1024).
    def mac_icon(size: int) -> Image.Image:
        canvas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
        tile_size = max(1, round(size * 824 / 1024))
        tile = rounded(tile_size, bg, 0.225)
        place(tile, sprite(idx, max(4, round(tile_size * 0.80))))
        place(canvas, tile)
        return canvas

    iconset = MAC / "AppIcon.iconset"
    iconset.mkdir(parents=True, exist_ok=True)
    names = {
        "icon_16x16.png": 16, "icon_16x16@2x.png": 32, "icon_32x32.png": 32, "icon_32x32@2x.png": 64,
        "icon_128x128.png": 128, "icon_128x128@2x.png": 256, "icon_256x256.png": 256,
        "icon_256x256@2x.png": 512, "icon_512x512.png": 512, "icon_512x512@2x.png": 1024,
    }
    cache = {}
    for fname, size in names.items():
        if size not in cache:
            cache[size] = mac_icon(size)
        cache[size].save(iconset / fname)
    cache[1024].save(MAC / "AppIcon.png")

    if preview:
        preview.mkdir(parents=True, exist_ok=True)
        page = (232, 240, 240, 255)
        sheet = Image.new("RGBA", (1080, 560), page)
        draw = ImageDraw.Draw(sheet)
        draw.text((20, 8), f"Mac icon ({bg_name}): 1024 shown at 256, then 128, 64, 32, 16 at real size, then 32 and 16 zoomed x4", fill=(18, 32, 42, 255))
        sheet.alpha_composite(cache[1024].resize((256, 256), Image.NEAREST), (20, 30))
        x = 296
        for size in (128, 64, 32, 16):
            sheet.alpha_composite(cache[size], (x, 30 + (128 - size) // 2))
            x += size + 24
        for size in (32, 16):
            zoom = cache[size].resize((size * 4, size * 4), Image.NEAREST)
            sheet.alpha_composite(zoom, (x, 30))
            x += size * 4 + 24
        draw.text((20, 300), "Android: adaptive (circle mask), adaptive (squircle mask), themed monochrome, legacy square, legacy round", fill=(18, 32, 42, 255))
        layer = Image.new("RGBA", (432, 432), bg + (255,))
        layer.alpha_composite(Image.open(RES / "mipmap-xxxhdpi/ic_launcher_foreground.png"))
        def masked(img, shape):
            # The launcher shows the middle 72 of 108 dp, then applies its mask shape.
            view = img.crop((72, 72, 360, 360))
            mask = Image.new("L", view.size, 0)
            d = ImageDraw.Draw(mask)
            if shape == "circle":
                d.ellipse([0, 0, view.width - 1, view.height - 1], fill=255)
            else:
                d.rounded_rectangle([0, 0, view.width - 1, view.height - 1], radius=86, fill=255)
            out = Image.new("RGBA", view.size, (0, 0, 0, 0))
            out.paste(view, (0, 0), mask)
            return out.resize((192, 192), Image.NEAREST)
        sheet.alpha_composite(masked(layer, "circle"), (20, 330))
        sheet.alpha_composite(masked(layer, "squircle"), (232, 330))
        themed = Image.new("RGBA", (432, 432), (210, 230, 228, 255))
        mono_layer = Image.open(RES / "mipmap-xxxhdpi/ic_launcher_monochrome.png")
        themed.paste(Image.new("RGBA", (432, 432), (20, 60, 58, 255)), (0, 0), mono_layer.split()[3])
        sheet.alpha_composite(masked(themed, "circle"), (444, 330))
        sheet.alpha_composite(Image.open(RES / "mipmap-xxxhdpi/ic_launcher.png"), (656, 330))
        sheet.alpha_composite(Image.open(RES / "mipmap-xxxhdpi/ic_launcher_round.png"), (868, 330))
        sheet.save(preview / f"icon-{bg_name}.png")


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--bg", choices=sorted(BACKGROUNDS), default="teal")
    parser.add_argument("--preview", type=Path)
    args = parser.parse_args()
    build(args.bg, args.preview)


if __name__ == "__main__":
    main()
