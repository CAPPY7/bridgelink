#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
swift test
rm -rf build BridgeLink.app
mkdir -p build
swift build -c release --triple arm64-apple-macosx13.0 --product BridgeLink
swift build -c release --triple x86_64-apple-macosx13.0 --product BridgeLink
ARM="$(find .build -type f -path '*arm64*release/BridgeLink' ! -path '*.dSYM*' | head -1)"
X64="$(find .build -type f -path '*x86_64*release/BridgeLink' ! -path '*.dSYM*' | head -1)"
if [ -z "$ARM" ] || [ -z "$X64" ]; then
  echo "Universal build failed. Refusing to ship an arm64-only app."
  find .build -type f -name BridgeLink -print
  exit 1
fi
lipo -create -output build/BridgeLink "$ARM" "$X64"
mkdir -p BridgeLink.app/Contents/MacOS BridgeLink.app/Contents/Resources
cp build/BridgeLink BridgeLink.app/Contents/MacOS/BridgeLink
cp Info.plist BridgeLink.app/Contents/Info.plist
chmod +x BridgeLink.app/Contents/MacOS/BridgeLink
if [ -d AppIcon.iconset ]; then
  # Pixel-art icon: every size is pre-drawn with nearest-neighbour scaling by
  # scripts/make-icons.py. sips would smooth (blur) it, so it is not used here.
  iconutil -c icns AppIcon.iconset -o build/AppIcon.icns
  cp build/AppIcon.icns BridgeLink.app/Contents/Resources/AppIcon.icns
elif [ -f AppIcon.png ]; then
  ICONSET=build/AppIcon.iconset
  rm -rf "$ICONSET"
  mkdir -p "$ICONSET"
  for size in 16 32 64 128 256 512; do
    sips -z "$size" "$size" AppIcon.png --out "$ICONSET/icon_${size}x${size}.png" >/dev/null
  done
  cp "$ICONSET/icon_32x32.png" "$ICONSET/icon_16x16@2x.png"
  cp "$ICONSET/icon_64x64.png" "$ICONSET/icon_32x32@2x.png"
  cp "$ICONSET/icon_256x256.png" "$ICONSET/icon_128x128@2x.png"
  cp "$ICONSET/icon_512x512.png" "$ICONSET/icon_256x256@2x.png"
  sips -z 1024 1024 AppIcon.png --out "$ICONSET/icon_512x512@2x.png" >/dev/null
  iconutil -c icns "$ICONSET" -o build/AppIcon.icns
  cp build/AppIcon.icns BridgeLink.app/Contents/Resources/AppIcon.icns
fi
# Plus Jakarta Sans (SIL OFL 1.1), the same files as the Android app. Theme.swift registers them at start-up
# with CTFontManagerRegisterFontsForURL and falls back to the system font if they are missing.
mkdir -p BridgeLink.app/Contents/Resources/Fonts
for weight in regular medium semibold bold; do
  cp "../android/app/src/main/res/font/plus_jakarta_sans_${weight}.ttf" BridgeLink.app/Contents/Resources/Fonts/
done
cp ../docs/licenses/OFL-PlusJakartaSans.txt BridgeLink.app/Contents/Resources/Fonts/
# The share menu is not bundled. A dylib is not an app extension, and a free
# extension cannot write Application Support. Use Finder Services, the Dock
# drop, or the drop zone instead.
bash sign.sh BridgeLink.app
bash make-dmg.sh
SHOTS="$(cd .. && pwd)/docs/screenshots"
mkdir -p "$SHOTS"
export SHOTS
python3 - << 'PY'
import os, subprocess, sys
env = os.environ.copy()
env["BRIDGELINK_SHOTS"] = env["SHOTS"]
try:
    result = subprocess.run(["./BridgeLink.app/Contents/MacOS/BridgeLink"], env=env, timeout=120)
except subprocess.TimeoutExpired:
    print("screenshot app hung")
    sys.exit(1)
if result.returncode != 0:
    sys.exit(result.returncode)
print("screenshots ok")
PY
echo "Built universal BridgeLink.dmg"
if [ -n "${APPLE_TEAM_ID:-}" ]; then
  echo "APPLE_TEAM_ID is set, but the camera extension is not built into this app. Zoom needs a paid Apple Developer ID."
else
  echo "Camera Extension left off. The phone camera shows inside BridgeLink. Zoom needs a paid Apple Developer ID."
fi
