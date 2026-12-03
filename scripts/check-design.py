#!/usr/bin/env python3
"""Fail when the design record, tokens, or Mac page isolation regress.

Exceptions (the only places a raw spacing, font size, or colour may appear):
- macos/Sources/BridgeLink/Theme.swift (Mac tokens and the components that read them)
- macos/Sources/BridgeLinkCore/ThemeTokens.swift (hex strings the Mac token file wraps)
- android/.../ui/BridgeTheme.kt (Android tokens and the fixed light/dark schemes)
- macos/Sources/BridgeLink/ShotBook.swift (screenshot fixture, not a page)
- test sources (not scanned)
System semantic colours the token file wraps (Color.clear, MaterialTheme.colorScheme,
SwiftUI .primary / .secondary) are not matched.
"""
import pathlib
import re
import sys

root = pathlib.Path(__file__).resolve().parents[1]
errors = []

matrix = (root / "docs/FEATURE_MATRIX.md").read_text()
removed = {17, 18, 21}
names = []
for line in matrix.splitlines():
    if not line.startswith("|"):
        continue
    cells = [cell.strip() for cell in line.strip().strip("|").split("|")]
    if not cells or not cells[0].isdigit():
        continue
    if int(cells[0]) in removed:
        continue
    names.append(cells[1])

design_path = root / "docs/DESIGN.md"
if not design_path.is_file():
    errors.append("docs/DESIGN.md is missing")
    design = ""
else:
    design = design_path.read_text()
    for name in names:
        if name not in design:
            errors.append(f"DESIGN.md missing feature {name}")
    for extra in ("Auto-stop", "Received from the Mac", "trackpad Allow"):
        if extra not in design:
            errors.append(f"DESIGN.md missing {extra}")

mac_root = root / "macos/Sources/BridgeLink"
mac_exempt = {"Theme.swift", "ShotBook.swift"}
spacing = re.compile(r"spacing:\s*\d")
padding = re.compile(r"\.padding\(\s*\d")
padding_edge = re.compile(
    r"\.padding\(\s*\.(?:horizontal|vertical|top|bottom|leading|trailing)\s*,\s*\d"
)
font = re.compile(r"(?:\.system\(\s*size:\s*\d|systemFont\(ofSize:\s*\d)")
colour = re.compile(r"Color\(\s*(?:\.sRGB|red:|0x)|NSColor\(\s*(?:calibrated|srgb)|#[0-9A-Fa-f]{6}")

if mac_root.is_dir():
    for path in sorted(mac_root.rglob("*.swift")):
        if path.name in mac_exempt:
            continue
        text = path.read_text(errors="replace")
        rel = path.relative_to(root)
        for index, line in enumerate(text.splitlines(), 1):
            if spacing.search(line) or padding.search(line) or padding_edge.search(line):
                errors.append(f"{rel}:{index} hard-coded spacing")
            if font.search(line):
                errors.append(f"{rel}:{index} hard-coded font size")
            if colour.search(line):
                errors.append(f"{rel}:{index} hard-coded colour")

page_files = {
    "DeskPages.swift",
    "EasyPages.swift",
    "FivePages.swift",
    "SixPages.swift",
    "PhotosPane.swift",
    "PopoverView.swift",
    "TrackpadAskBanner.swift",
    "Polish.swift",
    "PhoneVolume.swift",
    "ToastView.swift",
    "Chrome.swift",
}
env_model = re.compile(r"@EnvironmentObject\s+(?:private\s+)?var\s+model\s*:\s*LinkModel")
for path in sorted(mac_root.rglob("*.swift")):
    if path.name in {"StatusBar.swift", "ShotBook.swift"}:
        continue
    text = path.read_text(errors="replace")
    if env_model.search(text):
        errors.append(f"{path.relative_to(root)} page declares @EnvironmentObject LinkModel")
    if path.name in page_files and "GeometryReader" in text:
        errors.append(f"{path.relative_to(root)} has GeometryReader inside a page")

desk = (mac_root / "DeskWindow.swift").read_text(errors="replace") if mac_root.is_dir() else ""
if "NavigationSplitView" not in desk:
    errors.append("DeskWindow is not a NavigationSplitView")
if "contentShape(Rectangle())" not in desk:
    errors.append("DeskWindow sidebar row has no contentShape")
if "Phone" not in desk or "Media" not in desk or "Files" not in desk or "Messages" not in desk or "Settings" not in desk:
    errors.append("DeskWindow sidebar is missing a section")

lazy_needles = {
    "FivePages.swift": "LazyVStack",
    "EasyPages.swift": "LazyVStack",
    "DeskPages.swift": "LazyVStack",
}
for name, needle in lazy_needles.items():
    path = mac_root / name
    if path.is_file() and needle not in path.read_text(errors="replace"):
        errors.append(f"macos/Sources/BridgeLink/{name} long list is not {needle}")

for name in ("DeskPages.swift", "EasyPages.swift", "PopoverView.swift"):
    path = mac_root / name
    text = path.read_text(errors="replace") if path.is_file() else ""
    if "PhoneVolume(model:" not in text:
        errors.append(f"macos/Sources/BridgeLink/{name} does not build PhoneVolume(model:)")
banner = mac_root / "TrackpadAskBanner.swift"
banner_text = banner.read_text(errors="replace") if banner.is_file() else ""
if "TrackpadAskBanner.allow(model)" not in banner_text:
    errors.append("TrackpadAskBanner Allow does not call TrackpadAskBanner.allow(model)")
if "TrackpadAskBanner.notNow(model)" not in banner_text:
    errors.append("TrackpadAskBanner Not now does not call TrackpadAskBanner.notNow(model)")
popover = (mac_root / "PopoverView.swift").read_text(errors="replace") if mac_root.is_dir() else ""
for needle in ("MenuPanelCopy.battery(", "MenuPanelCopy.signal(", "MenuPanelCopy.latest("):
    if needle not in popover:
        errors.append(f"PopoverView does not use {needle}")
if mac_root.is_dir():
    for path in sorted(mac_root.rglob("*.swift")):
        text = path.read_text(errors="replace")
        if "TextField" in text and "volumeText" in text:
            errors.append(f"{path.relative_to(root)} has a typed volume TextField bound to volumeText")

android_ui = root / "android/app/src/main/java/app/bridgelink/android/ui"
android_exempt = {"BridgeTheme.kt"}
dp = re.compile(r"\d+(?:\.\d+)?\s*\.dp")
sp = re.compile(r"\d+(?:\.\d+)?\s*\.sp")
hex_colour = re.compile(r"Color\(\s*0x")
if android_ui.is_dir():
    for path in sorted(android_ui.rglob("*.kt")):
        if path.name in android_exempt:
            continue
        text = path.read_text(errors="replace")
        rel = path.relative_to(root)
        for index, line in enumerate(text.splitlines(), 1):
            if dp.search(line) or sp.search(line):
                errors.append(f"{rel}:{index} hard-coded spacing or font size")
            if hex_colour.search(line):
                errors.append(f"{rel}:{index} hard-coded colour")

if errors:
    print("\n".join(errors))
    sys.exit(1)
print("design ok")
