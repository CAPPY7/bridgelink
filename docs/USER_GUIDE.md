# User guide

BridgeLink 1.1.6 links one or more Android phones to a Mac on the menu bar. The browser page is a simulation. It is not connected to your devices.

## First open

On the Mac, a setup window walks through notifications, the local network, launch at login, and pairing. You can open it again from Settings, Show setup again.

On the phone, the first open is one page per permission. Each page has Allow and Skip. Nothing is asked until you tap Allow. At the end, Settings, Permissions, shows On, Off, or Not needed on this phone. Show setup again is in Settings.

On the Mac, the setup window also explains Finder. Right-click a file, then Quick Actions or Services, then Send to phone. The same steps are used on macOS 13, 14, and 15. BridgeLink must be in Applications. Open Keyboard Shortcuts from the setup window or from Settings if the item is missing. The app refreshes Services when it opens, so you do not need to log out.

## Day to day

- Pair on the same Wi-Fi. On the Mac, open Devices and press Pair new phone. The QR code shows for 2 minutes. Scan it on the phone. That is the first button on the phone. Pairing closes after one phone pairs, after 2 minutes, or when you press Cancel. While it is closed, the Mac ignores phones that are not paired.
- The phone shows the Mac address and the whole Mac key before you pair. Only pair with a Mac you are looking at right now.
- After Forget phone or Forget all phones, the Devices card says "No phone paired". Press Pair new phone to add one again. A paired phone that is away shows "Waiting for phone" and reconnects by itself.
- When a new phone pairs, the Mac shows a notification. If it was not you, click Remove this phone. Forget all phones, under the phone list on the Mac, removes every phone after you confirm.
- Send a note, a link, or files either way. Drop files on the Mac window or the menu-bar icon.
- Clipboard stays off until you turn it on. A mode you already chose is kept. Passwords and card numbers are skipped. Clipboard history is a separate switch, off until you turn it on.
- Notifications can mirror, with reply when the phone app allows it. Texts can be read and sent from the Mac after you allow SMS. Files stay with files. There is no combined list.
- The phone can be a trackpad, keyboard, and slide remote. Turn the trackpad on from the phone. The Mac asks you to click Allow. The Mac also needs Accessibility.
- Mirror shows the phone screen in a Mac window only after you turn on "Let the Mac show this phone's screen" in the phone's Settings. You still tap Allow each time. Closing the window stops the picture. The line under the picture says when it is live, or what went wrong.
- Webcam buttons for front or back, zoom, flash, and the mic work while the camera is already on.
- Files from the Mac pop up on the phone. Home lists the latest ones under Received from the Mac.
- Settings, Auto-stop, turns off mirror, webcam, phone control, and the trackpad when they are not used. They also stop when the Mac sleeps or the link drops.
- After the Mac sleeps or locks, the phone reconnects by itself. You do not pair again.
- Clicks in that window need "Let the Mac control this phone", and they work only while screen share is running. The Mac never unlocks the phone.
- Webcam shows the phone camera inside BridgeLink only after you turn on "Let the Mac use this phone's camera". You still tap Allow each time. It does not appear in Zoom unless you have a paid Apple Developer ID.
- If the phone was paired with an older BridgeLink, the phone asks you to tap Forget this Mac and pair again with the QR code.
- If you turn it on, a weak Bluetooth signal locks the Mac. The phone never unlocks it. It is off after a fresh install.
- A ringing call can show on the Mac, with Decline, after you turn call alerts on.
- History on the phone searches files, links, and notes. Secrets are not stored.
- Photos on the Mac shows recent phone pictures, 30 at a time, after you turn phone photos on.
- The menu bar shows phone battery, signal bars, and the latest notification title. It is a panel, not a home-screen widget.
- Pause phone notifications is separate from quiet Mac banners while the phone is in Do Not Disturb.
- Text from photo reads words on the phone and can send them to the Mac clipboard. It does not use the network.
- A scan opens on the Mac only when Open scans automatically is on and the phone marked that file as a scan. The switch stays off until you turn it on.
- The apps link only on the same Wi-Fi. There is no remote path.

## Updates and reset

There is no Check for update button. Download the APK or the DMG from the GitHub release and install it yourself. The apps do not fetch an update list.

Reset BridgeLink forgets paired devices and saved history. On the Mac it also drops the Mac key. Quit, open BridgeLink again, then pair. Dragging the Mac app to the Trash is enough to uninstall. Reset does not remove the app.

## What still needs you

- macOS 15 shows Open Anyway once. The install page has the steps.
- Android 13 and newer may need Allow restricted settings before notification access, texts, or screen control.
- Leave-lock needs Bluetooth on the phone.
- Shared folder files up to 4 GB sync. Bigger files are skipped and you see a short note.
- If the same file changed on both sides, both copies are kept. The extra copy has "conflict" in its name.
- A file is deleted on the other side only when BridgeLink is sure you deleted it. If the folder could not be read, nothing is deleted.
