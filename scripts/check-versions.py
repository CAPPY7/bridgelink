#!/usr/bin/env python3
"""Fail if the Android, Mac, and package versions drift apart."""
import re
import pathlib
import sys

root = pathlib.Path(__file__).resolve().parents[1]
gradle = (root / "android/app/build.gradle").read_text()
plist = (root / "macos/Info.plist").read_text()
package = (root / "package.json").read_text()
about = "\n".join(path.read_text() for path in (root / "macos/Sources").rglob("*.swift"))
readme = (root / "README.md").read_text()

name = re.search(r'versionName "([^"]+)"', gradle).group(1)
code = re.search(r'versionCode (\d+)', gradle).group(1)
short = re.search(r"CFBundleShortVersionString</key>\s*<string>([^<]+)</string>", plist).group(1)
bundle = re.search(r"CFBundleVersion</key>\s*<string>([^<]+)</string>", plist).group(1)
pkg = re.search(r'"version": "([^"]+)"', package).group(1)

errors = []
if not (name == short == pkg):
    errors.append(f"version name mismatch android={name} mac={short} package={pkg}")
if code != bundle:
    errors.append(f"version code mismatch android={code} mac={bundle}")
if f"BridgeLink {name}" not in about:
    errors.append(f"Mac About sheet does not say BridgeLink {name}")
if not re.search(rf"Version {re.escape(name)}(?:\s|\.|$)", readme):
    errors.append(f"README does not say Version {name}")
demo = (root / "src/lib/bridgelink/protocol.ts").read_text()
mac_demo = (root / "src/components/bridgelink/mac.tsx").read_text()
phone_demo = (root / "src/components/bridgelink/phone.tsx").read_text()
if f'APP_VERSION = "{name}"' not in demo:
    errors.append(f"demo protocol version is not {name}")
if f"BridgeLink {name}" not in mac_demo or f"BridgeLink {name}" not in phone_demo:
    errors.append(f"demo screens do not say BridgeLink {name}")
if len(sys.argv) > 1 and sys.argv[1] != "v" + name:
    errors.append(f"tag {sys.argv[1]} is not v{name}")

# Production apps must not fetch an update list. The web demo is not scanned.
banned = (
    "appcast.xml",
    "sparkle:",
    "SHA256SUMS",
    "Check for update",
    "checkForUpdate",
    "releases/latest/download",
)
for folder in ("android/app/src/main", "macos/Sources"):
    for path in (root / folder).rglob("*"):
        if path.suffix not in {".java", ".kt", ".swift"}:
            continue
        text = path.read_text(errors="replace")
        for needle in banned:
            if needle in text:
                errors.append(f"{path.relative_to(root)} contains {needle}")

release = (root / ".github/workflows/release.yml").read_text()
publish_at = release.find("\n  publish:")
publish = release[publish_at:] if publish_at >= 0 else ""
run_at = publish.find("run: |")
script = publish[run_at:] if run_at >= 0 else ""
if "BridgeLink-android.apk" not in script or "BridgeLink.dmg" not in script:
    errors.append("publish step does not attach the APK and the DMG")
if "-ne 2" not in script:
    errors.append("publish step does not require exactly the APK and the DMG")
for needle in ("appcast.xml", "BridgeLink-mac.zip", "SHA256SUMS", "make-appcast.py"):
    if needle in script:
        errors.append(f"publish step mentions {needle}")

if errors:
    print("\n".join(errors))
    sys.exit(1)
print(f"versions ok {name} ({code})")
