# Owner test

Nothing here was tested on a device by the bot.

Use a real Android phone and a real Mac on the same Wi-Fi. Use the APK from the latest green CI run, not a GitHub release. Use the Mac disk image from that same run if CI built one. If CI did not upload a disk image, build is not your job: say so in the notes.

After each section, write Pass, Fail, or a note.

## 0. Install

1. Download the APK from the green CI artifacts. Tap it and allow install from that source.
   You should see: BridgeLink opens. You should not see a Play Store page.
2. On the Mac, open the disk image. Drag BridgeLink to Applications. Right-click the app and choose Open, then Open.
   You should see: the setup window. macOS 15 may also ask for Open Anyway in Privacy and Security.
3. Leave both apps open.
   You should see: the phone says it is not connected. The Mac menu bar shows BridgeLink.

Pass / Fail / Notes:

## 1. Setup guide

1. On a fresh phone install, read the first setup page. Tap Skip.
   You should see: the next page. Nothing is asked until you tap Allow.
2. Tap Allow on notifications, or Skip if this phone does not show that page.
   You should see: Android's permission question, only after the tap.
3. Finish or skip until the last page. Tap I'm ready.
   You should see: "You can change these any time in Settings > Permissions."
4. Open Settings. Read Permissions.
   You should see: each item says On, Off, or Not needed on this phone.
5. Tap Show setup again.
   You should see: the first setup page returns.

Pass / Fail / Notes:

## 2. Pairing

1. On the Mac, read the QR and the PIN.
   You should see: a QR code and a short PIN.
2. On the phone, tap Scan the Mac QR and scan it.
   You should see: both screens show the same match code.
3. Tap Codes match on both.
   You should see: both say they are paired.
4. On the phone, tap Forget this Mac. Pair again with the QR.
   You should see: the old pair is gone, and the new pair works.
5. If this phone was paired by an older BridgeLink, open the app.
   You should see: "This Mac was paired with an older BridgeLink. Tap Forget this Mac, then pair again with the QR code." It should not keep reconnecting by itself.

Pass / Fail / Notes:

## 3. Kept features

### 3.1 Files, links, and text

1. Send a short note from the phone.
   You should see: the note on the Mac.
2. Send an https link from the phone.
   You should see: the Mac asks before it opens, unless Always open links is on.
3. Send a small file from the phone.
   You should see: the file in Downloads/BridgeLink on the Mac.

Pass / Fail / Notes:

### 3.2 Share sheet and drag-drop

1. Share a file to BridgeLink from another phone app and tap Send.
   You should see: the file arrive on the Mac.
2. Share one photo. You should see: the photo arrive on the Mac.
3. Drop a file on the Mac menu-bar icon.
   You should see: the file arrive on the phone.

Pass / Fail / Notes:

### 3.3 Notification mirroring

1. Turn notification mirroring on and allow notification access.
   You should see: a phone notification appear as a Mac banner.

Pass / Fail / Notes:

### 3.4 Media control

1. Play music on the phone. Use the Mac menu buttons.
   You should see: play, pause, or next change the phone.

Pass / Fail / Notes:

### 3.5 Battery

1. Look at the Mac menu bar panel.
   You should see: the phone battery percent, and whether it is charging.

Pass / Fail / Notes:

### 3.6 Find phone and Mac

1. On the Mac, tap Ring phone. Then Stop ring.
   You should see: the phone rings, then stops.
2. On the phone, tap Find my Mac, then stop it.
   You should see: the Mac makes a sound, then stops.

Pass / Fail / Notes:

### 3.7 OTP

1. Turn on code copy. Receive a text with a one-time code.
   You should see: the Mac copies the code. It should clear after about a minute.

Pass / Fail / Notes:

### 3.8 Open a link

1. Send an https link from the Mac to the phone.
   You should see: the phone asks before it opens the link.

Pass / Fail / Notes:

### 3.9 Trackpad and keyboard

1. Turn the phone trackpad on. Move a finger on the trackpad page.
   You should see: the Mac pointer move, after Accessibility is allowed.

Pass / Fail / Notes:

### 3.10 Clipboard

1. Turn clipboard sync on. Copy plain text on the phone.
   You should see: the same text on the Mac. A password should not be sent.

Pass / Fail / Notes:

### 3.11 Texts

1. Turn texts on and allow SMS.
   You should see: recent texts on the Mac. A reply should send from the phone.

Pass / Fail / Notes:

### 3.12 Screen mirror

1. Open Settings. Leave "Let the Mac show this phone's screen" off.
   You should see: the switch is off. Starting a mirror from the Mac does not ask and does not show the screen.
2. Turn screen sharing on. On the Mac, start the mirror. Tap Allow on the phone.
   You should see: the phone screen in the Mac window. You still tap Allow each time.
3. Close the Mac window.
   You should see: the mirror stop.

Pass / Fail / Notes:

### 3.13 Control the phone

1. Leave "Let the Mac control this phone" off. Start a mirror.
   You should see: a tap in the mirror window does nothing on the phone.
2. Turn phone control on, while the mirror is running. Turn on the accessibility service. Tap inside the mirror window.
   You should see: the phone react. The Mac should not unlock the phone.

Pass / Fail / Notes:

### 3.14 Webcam

1. Leave "Let the Mac use this phone's camera" off. Start the webcam from the Mac.
   You should see: the camera does not start.
2. Turn camera sharing on. Start the webcam in BridgeLink. Tap Allow.
   You should see: the phone camera inside the BridgeLink window. It should not appear as a Zoom camera.

Pass / Fail / Notes:

### 3.15 Shared folder

1. Turn the shared folder on. Put a small file in it.
   You should see: the file show up on the other side.

Pass / Fail / Notes:

### 3.16 Leave-lock

1. After a fresh install, do not tap the leave-lock switch.
   You should see: it is off.
2. Turn it on. Walk away until the signal is weak, then wait.
   You should see: the Mac lock. Coming back should not unlock it.

Pass / Fail / Notes:

### 3.19 Clipboard history

1. Turn clipboard history on. Copy two plain notes. Search them.
   You should see: both notes. A password should not be stored.

Pass / Fail / Notes:

### 3.20 Scan to Mac

1. Scan a page, or pick a photo if the scanner is missing.
   You should see: the scan saved on the Mac.

Pass / Fail / Notes:

### 3.22 Quick drop

1. Use the phone Quick Settings tile, or drop a file on the Mac icon.
   You should see: the file go to the other device.

Pass / Fail / Notes:

### 3.23 Pairing extras

1. Pair, forget, and pair a second time. If you have two Macs, switch.
   You should see: each Mac keeps its own trust. Forget drops only that one.

Pass / Fail / Notes:

### 3.24 Encrypted local link

1. Pair on Wi-Fi. Turn the Mac Wi-Fi off.
   You should see: the link drop. It should not switch to a remote server.

Pass / Fail / Notes:

### 3.25 Key pin

1. Pair once. Quit the Mac app and open it again. Connect from the phone.
   You should see: it connects without a new PIN. If you delete the Mac app and install a new copy, the phone should refuse the new key until you forget and scan again.

Pass / Fail / Notes:

## 4. New features

### 4.1 Call alerts

1. Turn call alerts on. Allow phone state, and Decline if Android asks.
   You should see: the call-alerts switch stay on. Android asks only after that tap.
2. Call this phone from another phone.
   You should see: a Mac banner that says Call from the name or number, or Incoming call.
3. Tap Decline on the Mac.
   You should see: the call end on the phone, or a plain sentence if the phone refused.
4. Let a call end by itself.
   You should see: the Mac banner go away.

Pass / Fail / Notes:

### 4.2 Transfer history

1. Send a file, a link, and a note. Open History. Search for the file name.
   You should see: the row. Resend sends it again. Open opens a file, a link, or copies text. Delete removes that row. Clear history empties the list.

Pass / Fail / Notes:

### 4.3 Phone photos

1. Turn phone photos on. On Android 14, choose Selected photos if Android offers it.
   You should see: only those photos, plus Choose more photos.
2. On the Mac, open Photos. Tap Load more if it is there.
   You should see: newest photos first, about 30 at a time.
3. Select two and tap Save.
   You should see: the files in Downloads/BridgeLink.
4. Turn phone photos off.
   You should see: the Mac stop listing photos.

Pass / Fail / Notes:

### 4.4 Mirror quality

1. Start a mirror. Rotate the phone.
   You should see: the Mac window change shape to match the phone.
2. Hold the phone still for a few seconds.
   You should see: the picture stay up without the phone getting hot from a tight loop. This is a look, not a lab measurement.

Pass / Fail / Notes:

### 4.5 Menu-bar status

1. Open the Mac menu bar panel while paired.
   You should see: battery, signal bars, and the latest notification title.
2. There is no home-screen widget. That is expected on a free sideload.
   You should see: no widget to add.

Pass / Fail / Notes:

### 4.6 Pause phone notifications

1. In the Mac menu, turn on Pause phone notifications before allowing Do Not Disturb access.
   You should see: "Allow Do Not Disturb access on the phone."
2. Allow it on the phone. Turn the Mac switch on, then off.
   You should see: the phone's Do Not Disturb follow the switch. The switch should match the phone, not stay on if the phone refused.

Pass / Fail / Notes:

### 4.7 Text from a photo

1. Turn on airplane mode. On the phone, tap Text from photo and pick a picture with words.
   You should see: the words, with no network needed.
2. If the words look like a password, read the warning. Tap Send to Mac clipboard, or Cancel.
   You should see: the words on the Mac clipboard only if you sent them.

Pass / Fail / Notes:

### 4.8 Finder Send to phone

1. Put BridgeLink in Applications. Open it once.
   You should see: the menu-bar icon, and a setup page that says Send to phone.
2. In Finder, right-click a file. Choose Quick Actions or Services, then Send to phone.
   You should see: the file on the phone.
3. If the item is missing, open Settings, Keyboard Shortcuts, and turn Send to phone on.
   You should see: the same steps work on macOS 13, 14, and 15.

Pass / Fail / Notes:

## 5. Errors

1. Turn Wi-Fi off on the Mac. Try to connect from the phone.
   You should see: a plain sentence about Wi-Fi and what to do next. You should not see a stack trace or a Java class name.

Pass / Fail / Notes:

## 6. Removed features

1. Look through the phone and the Mac.
   You should see: no away page, no combined list, and no when-this-then-that rules.

Pass / Fail / Notes:

## 7. Battery

1. Leave the phone and the Mac paired for one hour with the phone screen off. Do not mirror, and do not turn on leave-lock or call alerts unless you want to measure those too.
   You should see: both apps stay linked while the phone screen is off.
2. Open Android Settings, Battery, BridgeLink.
   You should see: the battery number Android shows. Write that number in the notes.

Pass / Fail / Notes:

## 8. What to send back

1. Send the failed step numbers.
   You should see: a short note with only those step numbers. If nothing failed, the note can say none.
2. On the phone, tap Send diagnostics. Send that file.
   You should see: a text file with no messages, no photos, and no keys.
3. Do not send screenshots of passwords, texts, or photos of people.
   You should see: nothing private in what you send back.

Pass / Fail / Notes:

## 9. Sleep, files, mirror, webcam, auto-stop, trackpad

1. Pair once. Close the MacBook lid for 2 minutes. Open it and unlock it. Within 1 minute the phone Home card must say Connected, with no scanning. Do it again with 10 minutes. If it does not reconnect: on the Mac, Settings → Send diagnostics; on the phone, Settings → Save diagnostics. Keep both files for the next check.
2. Send a PDF and a photo from the Mac. The phone pops up "File from the Mac". Tap it: it opens. Open BridgeLink: Home shows both under Received from the Mac.
3. Phone Settings: turn on "Let the Mac show this phone's screen". Mac: open Mirror, press Start mirror. Phone: tap the BridgeLink notification, then Start now (choose Entire screen). Within 5 seconds the Mac shows the phone screen and the line "Picture is live". If it stays black, copy the exact sentence under the picture and press Settings → Send diagnostics on the Mac.
4. Start the webcam from the Mac. Press Front camera, Zoom +, Flash on, Mic on, one at a time. Each one changes the picture or sound within 2 seconds, and the line under the picture says what the phone did.
5. Mac Settings → Auto-stop → 5 minutes. Start the mirror and leave the Mac alone. After about 4 minutes a "stops in 1 minute" banner shows. After 5 minutes the mirror is off on both the Mac and the phone. Do the same with the trackpad. Then set it back to 10 minutes.
6. Phone Home: turn the trackpad on. The Mac shows "Your phone wants to use the trackpad": click Allow. If the phone says Mac Accessibility: No, follow the line on the phone. Then drag on the phone: the Mac pointer moves; a short tap clicks.

Pass / Fail / Notes:


## 12. Version 1.1.5 device checks

Nothing in 1.1.5 was tried on a real phone or Mac yet. After each step write Pass or Fail.

1. Mic. Start the camera with the microphone on. Turn the mic off, then on. Sound comes back. Press Stop. The Android microphone indicator goes off.
2. Sleep. Turn the Mac trackpad switch ON. Lock the Mac. The phone says: "The Mac is asleep or locked. BridgeLink reconnects by itself when it wakes." Unlock the Mac. That sentence goes away. The Mac Settings trackpad switch is still ON.
3. Received. Send a file from the Mac. Phone Home shows Received from the Mac with the file name, size, and time. Open and Share work. Show all opens the list.
4. Mirror. Press Start mirror. The Mac says Starting… until a picture is on screen, then Picture is live. If no picture comes within 5 seconds it says: No picture yet. Waiting for the phone.
5. Photos. Open Photos on the Mac. With phone photos on, the page is a thumbnail grid. Tap a tile (check badge). Select all / Clear selection. Save N to Downloads. Load more.
6. Auto-stop. In Mac Settings, set Auto-stop to 5 min. Leave mirror idle. A banner says Mirror stops in 1 minute, with Keep on. If you do not press Keep on, mirror stops.
7. Trackpad allow. On the phone press Turn trackpad on. The Mac shows "Your phone wants to use the trackpad." with Allow and Not now. Allow turns the saved switch on. If Accessibility is off, Open Accessibility settings is shown. A slow drag moves the Mac pointer.
8. Devices. The live phone row says Connected now.

## 13. Version 1.1.6 device checks

Not tested on a real device. After each step write Pass or Fail.

1. Lock the Mac with the trackpad switch ON. Unlock it. The switch is still ON, and the pointer works again.
2. Phone Home shows Received from the Mac after a file arrives.
3. Settings shows Auto-stop: 5 min, 10 min, 30 min, Never. With mirror off and the trackpad on, leaving it idle pauses the trackpad only.
4. Devices shows Connected now for the live phone.
5. Turning the trackpad on from the phone shows Allow / Not now.
6. Photos is a thumbnail grid.

## 14. Version 1.1.7 device checks

Not tested on a real device. After each step write Pass or Fail.

1. Send a large file from the Mac. While it sends, the card shows a percent, a speed such as MB/s, a size, and time left, next to Cancel. The phone Files or Send page shows the same kind of line.
2. Open Photos with the phone unpaired, or with phone photos off. The page says something went wrong and shows Try again.
3. Open Messages with no phone paired. The page says something went wrong and shows Try again.
4. Switch Home, Messages, Photos, and Settings. A page you are not looking at should not redraw the one you are on.
5. On the phone, open Home and look at Received from the Mac. If the list is still loading it says Loading…. If it fails it says to try again.

## 15. Version 1.1.8 device checks

Not tested on a real device. After each step write Pass or Fail.

1. Mac window: open Notifications or Settings, scroll down, and wait while the phone sends things. The page stays where you scrolled. Each button works on the first click, also when the window was in the background.
2. Phone: swipe BridgeLink away, open it again. Within about 20 seconds Home says Connected, with no tap.
3. Phone Home never shows "Connected to the Mac" and "Not connected" together.
4. Quit both apps, open both. Phone Home shows the Mac battery.
5. Mac Notifications: press Allow notifications and Dismiss on the phone. A short pop-up says what happened. Phone: turn on notification mirror, come back. A pop-up says on or off.
6. History older than 24 hours is gone on both apps. Phone History rows say Sent to the Mac or From the Mac, with a time.
7. Mac menu-bar panel: move the phone volume slider, press − and +. The phone volume changes. Phone Remote: the Mac volume slider changes the Mac volume.
8. Shared folder: turn it on on the Mac. On the phone tap Turn shared folder on and pick Documents/BridgeLink Shared. Put a small file in it. It shows up on the Mac within about a minute. A file put in the Mac BridgeLink Shared folder shows up on the phone.
9. Mac Photos: open it with phone photos on (both the phone switch and the Mac switch). Thumbnails stay on screen. Select two and Save.

## 16. Version 1.2.0 device checks

Not tested on a real device. After each step write Pass or Fail.

1. Open the Mac window. The sidebar groups are Phone, Media, Files, Messages, and Settings. Home is under Phone. Mirror, Webcam, and Photos are under Media. Files, Clipboard, and Shared Folder are under Files.
2. Resize the window down toward a small size. It does not go under 800×500. Resize it large. It does not go over 1920×1200. Quit and open the window again. It comes back at the size you left.
3. Collapse the sidebar from the toolbar button, then show it again. The page is still the one you had open.
4. Click Home, then Messages, then Settings. The first click works. On Messages and Photos, Refresh is in the toolbar.
5. Switch the Mac between light and dark. BridgeLink follows, with its own colours, not the wallpaper.
6. Open the menu-bar panel. Link status is at the top. Open BridgeLink is at the bottom. The panel is still a short panel, not the big window.

## 17. Version 1.2.1 device checks

Not tested on a real device. After each step write Pass or Fail.

The web demo is gone. There is nothing to open in a browser.

1. Mac Home, Now playing: press − and + and drag the slider. The phone volume changes. Settings no longer has a box you type a volume into.
2. Mac: phone asks for the trackpad, press Allow. A short pop-up says the trackpad is on. Press Not now on a later ask. A pop-up says it stays off. Phone: dismiss a mirrored notification. A snackbar says it was dismissed.
3. Phone Home and phone Settings never show a line that is only an IP address. Pair on Wi-Fi, then turn the Mac's Wi-Fi off. The link drops. It does not switch to a remote server.
4. Shared folder on both sides. Put a small file in the phone folder. It shows up in the Mac's BridgeLink Shared folder. A file put on the Mac shows up on the phone.
5. Mac Photos: turn photos on, open the page, thumbnails stay, select two, save them. Turn photos off. The list clears.
6. Swipe the phone app away, or force-stop it, then open it. Home says connected with no tap. The Mac battery is on that card, and the card does not also say not connected.
7. Mac Home Recent activity and the menu-bar recent list: a received file shows its name, that it came from the phone, a size when we know it, and a time. No "in" or "out" code.
8. Leave-lock stays off until you turn it on. After it locks, coming back does not unlock the Mac. Quick Settings tile or a drop on the Mac icon sends the file. History search, resend, open, delete, and clear still do what they say.

## 19. Version 1.2.3 device checks

Not tested on a real device. Notes:

1. Phone: the bottom bar shows Home, Send, Alerts, Texts, Files, and More. More opens Remote, Mirror, History, and Settings. Turn the phone sideways or use a wide window. The destinations move to a rail. The top bar names the page and the link.
2. Phone History, Texts, and Received: with nothing there, a sentence. While loading, a loading sentence. After a failure, the failure sentence and Try again.
3. Phone: turn call alerts on. The row is a switch, and the line under it stays. Send a file. The row shows a word and an icon, not only a colour. A very long file name keeps the start and the end.
4. Phone and Mac, same moment: connecting, connected, disconnected, and failed each show an icon, a short label, and one line. A failure shows the reason. Retry is the existing connect or refresh control.
5. Mac Home, Recent activity: Delete removes that row. Clear empties the list. Search, resend, and open stay as they were.
6. Mac: Command-1 through Command-9 change pages. Command-F focuses search. Command-Return sends the note. Command-comma opens Settings. Command-W closes the window. The window will not go under 800×500 or over 1920×1200.
7. Turn on the system setting that reduces motion. The phone does not fade between pages. The Mac toast does not slide.
8. TalkBack on the phone and VoiceOver on the Mac: icon buttons have names. The link change is spoken. A finished or failed transfer is spoken on the phone.
9. Owner rows still open from 1.2.2: volume, shared folder with the system picker, Wi-Fi drop, history wording, photos, battery and the menu bar, Home not saying connected and not connected together, auto-connect, 24 hour history, leave-lock walk, Quick Settings tile, and a real drag.

## 20. Version 1.3.0 redesign checks

Not tested on a real device. After each step write Pass or Fail.

1. Phone and Mac, light and dark: page `#E8F0F0` / dark `#0B1216`, teal buttons, the new mascot icon. Text is easy to read everywhere, also the small grey lines.
2. Mac sidebar: brand at the top, groups Phone, Media, Files, Messages, Settings, a mint pill on the open page, the link line at the bottom. Up and Down arrows change the page. Command-1 to Command-9, Command-F, Command-Return, Command-comma, and Command-W still work.
3. Mac Home hero: unpaired it says Connecting and shows Pair a phone; paired it shows the phone name, the batteries, and Devices. The four tiles send a file, send the clipboard, ring, and stop the ring. Recent activity: the trash button deletes a row, Clear empties the list. Now playing: Previous, Play/Pause, Next, and the volume reach the phone.
4. Mac Messages: texts are grouped by number. Click a conversation, type, press Send text. It goes to that number. New text still lets you type any number.
5. Mac Files: drop a file on the dashed card and on the window. All / Received / Sent filter the list. Cancel send stops a send.
6. Mac Clipboard, Shared Folder, Mirror, Webcam, Photos, Devices, Settings: every switch and button does what it did in 1.2.3 (only the look changed). Settings shows the keyboard shortcuts card.
7. Mac fonts: the window uses Plus Jakarta Sans. If the app shows the system font instead, note it; the fallback is on purpose when the font files are missing.
8. Menu-bar panel: battery and signal pills, the action tiles, the two switches, media and volume, Recent, Open BridgeLink, Quit.
9. Phone pages from rounds A and B: Home, Send, Alerts, Texts, Files, More, Remote, Mirror, History, Settings.

## 18. Version 1.2.2 device checks

Not tested on a real device. Notes:

After each step write Pass or Fail. The bot did not run these on a phone or a Mac.

1. Mac Home, Now playing: press − and +. The phone volume changes. Do the same on Mac Settings and in the menu-bar panel. There is no box to type a volume.
2. Phone asks for the trackpad. Press Allow. A pop-up says the trackpad is on. Ask again and press Not now. A pop-up says it stays off.
3. Dismiss a mirrored notification on the phone. A snackbar says "Notification dismissed". A shared-folder permission line also shows as a snackbar.
4. Turn the shared folder on. Put a small file in the phone's default BridgeLink folder (no system picker). It shows up on the Mac within 35 seconds. Then pick a folder with the system picker and repeat. That picker step has no CI test.
5. Mac Photos: newest photos first, about 30. Select two and save. Both files are in Downloads/BridgeLink. Turn photos off. The list clears.
6. Pair on Wi-Fi. Turn the Mac's Wi-Fi off. The link drops. The status is not only an IP address. It does not switch to a remote server.
7. Leave-lock: leave it off after install. Turn it on, walk away, the Mac locks. Coming back does not unlock it. No CI test for the walk; the decision functions are tested.
8. Quick Settings tile opens the app. It does not send a file by itself. Drop a file on the Mac window or menu-bar icon. It is sent. No CI test for a real drag or a tile click.
9. History: search, resend, open, delete one row, clear the list. Rows read as a name, direction in words, size, and time.
10. Menu-bar panel while paired: battery, signal, and the latest notification title. Phone Home shows the Mac battery and does not say connected and not connected together.
11. Swipe the phone app away and open it. It connects again with no tap.
12. History older than 24 hours is gone on both apps.

Owner re-test list from 1.1.7 (none of these is marked passed):

- 3.4 volume. Mac `PhoneVolume` in `macos/Sources/BridgeLink/PhoneVolume.swift`. Tests `testHomeVolumeControlSendsVolume`, `testSettingsVolumeControlSendsVolume`, `testMenuVolumeControlSendsVolume`. Owner re-test needed.
- 3.15 shared folder. Phone `PhoneFolder` index at 10 seconds (`INDEX_PUSH_MS` in `PhoneFolder.java`). Emulator test `folderIndexWithTheNewFileLeavesWithin35Seconds`. Owner re-test needed. System folder picker is not in CI.
- 3.24 Wi-Fi off. Mac `LinkListen.networkPath` and phone `LinkReconnect.onWifiLost`. Tests `testWifiOffDropsTheLiveLink` and `wifiLossDialsOnlyTheSavedMacAndBonjour`. Owner re-test needed.
- 4.2 history wording, resend, open, delete, clear. Mac `HistoryFile.delete` / `clear`. Phone `HistoryDatabase.delete` / `clear` and `HistoryResend`. Tests `testActivityDeleteAndClearRemoveTheRow`, `historyDeleteAndClearRemoveTheRowAndResendKeepsTheItem`, `testActivityRowTheUserSeesHasATimeAndNoDirectionCode`. Owner re-test needed.
- 4.3 photos. Phone `PhotoShelf.listed` (page size 30 in `PhotoRules.java`). Mac save is `photo_get` then a file write in `MacFiles.finish`. Tests `listedIsNewestFirstAtMostThirtyAndOffIsEmpty` and `testTwoPhotosLandInTheBridgeLinkFolder`. Owner re-test needed.
- 4.5 battery on Android, and the Mac menu-bar panel. Mac sends battery from `LinkExtras` (the `battery` message). Menu panel text is `MenuPanelCopy`. Test `testMenuPanelShowsBatterySignalAndNotification`. The phone showing the Mac battery still needs an owner re-test.
- Home said connected and not connected together. Phone Home uses `StatusText` and `HomePage`. Test `homeNeverSaysConnectedAndNotConnectedTogether`. Owner re-test needed.
- Auto-connect after reopening the phone app. `PhoneWork` calls `AutoConnect.should` before it starts the link. Existing reconnect tests cover the decision. Owner re-test needed.
- History 24 h auto-delete. Mac `HistoryFile` keeps 24 hours. Phone `HistoryDatabase.prune`. Existing tests `testHistoryOlderThanADayDeletesItself`. Owner re-test needed.

What 3.16, 3.22, 4.2, and 4.5 mean in this build:

- 3.16 Leave-lock means the Mac locks after the phone has been gone, and coming back does not unlock it. Decision: `MacLeave.shouldLock` in `macos/Sources/BridgeLinkCore/MacLeave.swift` (it never unlocks) and `StageFour.shouldLock` / `StageFour.lockRequest("unlock")` which is false. Tests: `testMacLocksAfterTheLinkIsGone` and `CoreTests` stage-four lock. The walk itself is owner device step 7. Not described as fixed.
- 3.22 Quick drop means the phone tile or a Mac drop sends a file. `QuickTile.onClick` only opens the app (`QuickTile.java`). Mac drop is `Chrome.bridgeDrop`, which calls `model.sendFile`. No CI test for a real drag or a tile click. Owner device step 8. Not described as fixed.
- 4.2 Transfer history means search, resend, open, delete, clear, and a readable row. Production: `HistoryFile.delete` / `clear`, `LinkModel.deleteActivity` / `clearActivity`, `HistoryDatabase.delete` / `clear`, `PhoneWork.resendHistory` via `HistoryResend`. Tests named above. Owner device step 9. Not described as fixed.
- 4.5 Menu-bar status means battery, signal bars, and the latest notification title. Production: `MenuPanelCopy` used by `PopoverView`. Test `testMenuPanelShowsBatterySignalAndNotification`. The Android home-screen battery is the Mac `battery` message, not this panel. Owner device step 10. Not described as fixed.

Pass / Fail / Notes:

## 21. Version 1.3.2 checks (the five fixes)

Install the new phone app and the new Mac app first. Connect them as usual.

1. Send to Mac finishes cleanly.
   1. On the phone, open Send, tap Choose file, and pick a small photo.
   2. Wait for it to reach 100%.
   3. Pass if the In progress row and the Cancel send button disappear.
2. Big file (over 1 GB) from the phone.
   1. On the phone, send a video bigger than 1 GB.
   2. On the Mac, open the BridgeLink window. Home and Files should show "Receiving (name)" with a percent, speed, and time left. A Mac notification should say it is arriving.
   3. Press Cancel on the Mac card. Pass if the phone row also goes away and says "The Mac stopped the file."
   4. Send the big file again and this time tap Cancel send on the phone. Pass if the row and button go away on both sides.
   5. Send it a third time and let it finish. Pass if the file is in Downloads/BridgeLink on the Mac and both rows go away.
3. Webcam, Mirror, Photos tell the other side.
   1. On the phone, in Settings, turn OFF the camera switch. On the Mac, press Start camera.
   2. Pass if the phone shows a notification ("The camera is off") and the Mac says the camera is off on your phone.
   3. Turn the camera switch ON. On the Mac, press Start camera. The phone should ask Allow / Don't allow, and the Mac should say "Tap Allow on your phone". Tap Don't allow. Pass if the Mac says the phone said no.
   4. Do the same for Mirror (screen share). Closing Android's screen-share box should also tell the Mac.
   5. On the phone, start the camera from the phone itself. Pass if the Mac shows a notification that the phone turned on its camera.
   6. Turn Phone photos OFF on the phone, then open Photos on the Mac. Pass if the Mac says photos are off on the phone.
4. Settings name.
   1. While connected, open Settings on the phone.
   2. Pass if the top of the Connection card shows your Mac's name (or "Your Mac"), not "No Mac paired yet".
5. Shared folder.
   1. On the phone, open Files, then Shared folder, and pick a folder that has a few files.
   2. Turn the shared folder on.
   3. Pass if those files appear in the Mac shared folder, and a file you add on the Mac appears in the phone folder you picked.
6. Shared folder never loses a file (use copies of files, not your only copy).
   1. With the shared folder on, edit the same small text file on the phone and on the Mac before they sync (for example with Wi-Fi off on the phone, then turn it back on).
   2. Wait about one minute. Pass if both versions are kept on both sides. The extra one has "conflict" in its name. Do it once more with another edit: the new copy gets a number, like "(conflict 1)", and no copy is replaced.
   3. Edit a file only on the Mac. Pass if, within about a minute, the phone gets the new version and no conflict copy appears.
   4. Delete one file on the phone. Pass if it is deleted on the Mac too, and it does not come back.
   5. On the phone, pick a different folder in Shared folder. Pass if no file is deleted on the Mac, and files with the same name are kept as conflict copies instead of being replaced.
7. Shared folder with many files.
   1. Put more than 200 files in the shared folder.
   2. Pass if you see a note that only the first 200 files sync, and no file is deleted on the other side.
8. Screen share stops cleanly.
   1. Start Mirror from the Mac. On the phone, pull down the notification shade and stop the screen share there.
   2. Pass if the Mac says "Screen sharing stopped on the phone." and taps on the Mac picture no longer move anything on the phone.
9. Camera lost.
   1. Start the camera from the Mac. On the phone, open another camera app.
   2. Pass if the Mac says the camera stopped on the phone, instead of showing a frozen picture.
   3. Start the camera with the microphone on, after denying the phone's microphone permission. Pass if the picture still works without sound.
10. Photos on the Mac.
   1. On a phone with many photos, open Photos on the Mac and scroll down a lot.
   2. Pass if the newest photos stay at the top, and after 400 photos the Mac says "Showing the newest 400 photos." and stops loading.

11. Two sends in a row.
   1. Start sending a big file (a long video) from the phone to the Mac.
   2. While it is still going, share a photo to BridgeLink from the Gallery.
   3. Pass if the video keeps its percent and Cancel until it finishes, and then the photo is sent. Both arrive on the Mac.
12. Forget on one phone does not touch another phone (only if two phones are paired with the Mac).
   1. On phone A, tap Forget this Mac.
   2. Pass if phone B still connects to the Mac without pairing again.

## 22. Version 1.3.3 checks (pairing mode)

Install the new phone app and the new Mac app first.

1. Pairing is closed at first.
   1. On the Mac, open BridgeLink, then Devices.
   2. Pass if there is no QR code and no PIN, the text says "Pairing is closed", and there is a Pair new phone button.
2. Already paired phone still connects.
   1. With pairing closed, open BridgeLink on a phone that was paired before.
   2. Pass if it connects without pairing again.
3. Pair a new phone.
   1. On the Mac, press Pair new phone. Pass if a QR code, a PIN, and "Pairing closes in ... seconds" appear.
   2. On the phone, scan the QR. Pass if the pair question shows the Mac address, a long key (64 letters and numbers), and "Only pair with a Mac you are looking at right now."
   3. Tap Pair. Pass if the phone connects, the QR code goes away on the Mac, and a Mac notification says "New phone paired".
4. Remove this phone.
   1. On that notification, click Remove this phone (hover over it, or open Options).
   2. Pass if the phone is no longer in the Mac phone list and has to pair again.
5. Pairing closes by itself.
   1. Press Pair new phone, then wait 2 minutes without pairing.
   2. Pass if the QR code goes away and the Mac says "Pairing closed after 2 minutes".
   3. Press Pair new phone again, then press Cancel. Pass if the QR code goes away at once.
6. Closed pairing ignores strangers.
   1. With pairing closed, on a second phone that is not paired, try to pair with an old QR link or a PIN.
   2. Pass if the Mac does not ask anything, does not pair, and shows "Pairing is closed".
7. Match code (no QR key).
   1. Press Pair new phone, and pair a phone with the match code instead of the QR.
   2. Pass if both screens show the same code and pairing works after you press Codes match on the Mac and the phone.
8. Forget all phones.
   1. Under the phone list on the Mac, press Forget all phones, then confirm.
   2. Pass if the list is empty and every phone has to pair again.

## 23. Version 1.3.4 checks (Devices page and History)

Install the new phone app and the new Mac app first. Pair the phone once (Pair new phone on the Mac, scan the QR).

1. Forget phone.
   1. On the Mac, open BridgeLink, then Devices. The card shows your phone's name and "Connected".
   2. Press Forget phone.
   3. Pass if the card now says "No phone paired" and "Not paired", there is a Pair new phone button, and there is no Forget phone button, no rename box and no "Connecting".
   4. Pass if the phone says the Mac forgot it, and it does not keep showing "Reconnecting".
2. History has one line.
   1. Open History on the Mac.
   2. Pass if there is one line "Forgot (phone name). No phones are paired now. Press Pair new phone to add one." and no repeats.
3. Forget all phones.
   1. Pair the phone again. Under Paired phones, press Forget all phones, then confirm.
   2. Pass if the card says "No phone paired", the Forget all phones button is gone, and History has one "Forgot all phones" line.
4. No pairing link while pairing is closed.
   1. With pairing closed, look at the Paired phones box on Devices.
   2. Pass if there is no "bridgelink://pair" text and no "pin=". The Mac key line may show.
   3. Press Pair new phone. Pass if the QR code and the PIN show. Press Cancel. Pass if they go away again.
5. Phone away.
   1. With a paired phone, turn off Wi-Fi on the phone and wait 1 minute.
   2. Pass if the Mac card says "Waiting for phone" (not "Connected"), the battery says "Not connected", and the menu bar no longer shows the old phone battery.
   3. Turn Wi-Fi back on. Pass if it says "Connected" again by itself.
6. Buttons with no phone.
   1. With the phone away, press Ring phone on Home, Start camera on Webcam and Start mirror on Mirror.
   2. Pass if the Mac says the phone is not connected, and nothing says "Sent", "Ringing" or "Asking the phone".
7. Window fits.
   1. Make the BridgeLink window big, quit BridgeLink, open it again.
   2. Pass if the whole window fits on the screen and no card is cut off at the right edge.
8. Phone screens.
   1. On the phone, with no Mac paired, open Settings. Pass if there is no Forget this Mac button.
   2. On Home, pass if it says to press Pair new phone on the Mac.

9. Reconnect words.
   1. Pair the phone. On the Mac open History. Pass if there is one "Paired with (phone)" line.
   2. Turn Wi-Fi off on the phone, wait 20 seconds, turn it on again. Pass if History says "(phone) connected again" and does not add another "Paired with" line.
10. Codes match row.
   1. On the phone open Settings when no match code is on screen. Pass if there is no "Codes match" row.
11. Menu bar words.
   1. On the Mac, with no phone connected, click the menu-bar icon. Pass if the pills say "No phone battery" and "No signal", not a dash.
12. Shared folder page.
   1. On the Mac, open Shared folder. Turn Wi-Fi off on the phone and on again. Pass if the page does not keep an old state.
13. Reset Mac, phone hint.
   1. On the Mac press Settings, Reset BridgeLink. Quit the Mac app and open it again. Do not press Pair new phone.
   2. Wait about 1 minute with the phone on the same Wi-Fi.
   3. Pass if the phone says "Can't reach your Mac. If the Mac app was reset or this phone was removed, press Pair new phone on the Mac and pair again."
   4. Press Pair new phone on the Mac and scan the QR on the phone. Pass if they connect.
Write Pass or Fail next to each number, with a short note if something looks wrong.

## 24. Next version checks (your feedback: files, pop-ups, Photos, lists, menu bar)

Install the new phone app and the new Mac app first. Pair the phone once. Use a file of about 50 MB or more so you can see it move.

1. Mac to phone: progress, then the save question.
   1. Keep BridgeLink open on the phone screen.
   2. On the Mac open Files and press Choose files. Pick the big file.
   3. Pass if the Mac shows a card with the file name, "To your phone", the percent, a bar and how much is left.
   4. Pass if the phone shows a card at the top of Home and Files with "Receiving (name) from the Mac", the percent, a bar and how much is left.
   5. When it finishes, pass if the phone opens a "save as" screen. Pick a folder and press Save.
   6. Pass if the phone says "Saved (name) in (folder)", and the file is in that folder.
2. Phone in the background.
   1. Send another file from the Mac, but press Home on the phone first so BridgeLink is not on screen.
   2. Pass if a notification says the file arrived and "Tap to choose where to save it". Tap it. Pass if the save screen opens.
3. Phone to Mac: progress and the save question.
   1. On the phone open Files, press Send files and pick the big file.
   2. Pass if the Mac asks where to save it (a normal Mac save window), while the file is still moving.
   3. Pass if both the phone and the Mac show the file name, direction, percent and how much is left.
   4. Pick a folder on the Mac. Pass if the Mac says "Saved (name) in (folder)" and the file is there.
   5. Do it again and press Cancel in the Mac save window. Pass if the file stays in Downloads/BridgeLink.
4. Cancel really stops.
   1. Send the big file from the Mac. At about 30%, press Cancel on the phone.
   2. Pass if both cards go away, the Mac says the phone stopped the file, and no half file is left in Downloads/BridgeLink on the phone.
   3. Send it from the phone. At about 30%, press Cancel on the Mac.
   4. Pass if both cards go away and no half file is left on the Mac.
5. Pop-ups for buttons.
   1. On the Mac press Ring phone, Stop ringing, a file send, and Cancel with nothing sending.
   2. Pass if each one shows a short pop-up at the bottom (for example "Ringing your phone", "Nothing is sending").
   3. On the phone press Clipboard sync, Cancel, and Send files with no Mac. Pass if each shows a short pop-up.
6. Mac Photos.
   1. Open Photos on the Mac and wait. Do not click anything.
   2. Pass if the pictures appear by themselves. Empty tiles show a small spinner until their picture arrives.
7. Notifications and lists do not pile up.
   1. Send 3 files. Open Notifications (History) on the Mac.
   2. Pass if each file has one line only, with no "— 10%", "— 20%" lines and no repeated "Cancelling" lines.
   3. Pass if the list, Messages and Home Recent scroll inside their box instead of making the page very long.
8. Files page.
   1. Open Files on the Mac. Pass if there is no "Drop files here" dashed box, only a Choose files button and the list.
9. Sidebar.
   1. Click around the Mac sidebar. Pass if there is no blue line or blue outline on it.
   2. Hold the mouse over Webcam. Pass if no second "Webcam" label pops up.
10. Shared folder hidden.
   1. Pass if Shared folder is not in the Mac sidebar, and the phone's Files page has no Shared tile.
11. Menu bar fits.
   1. Click the BridgeLink icon in the Mac menu bar.
   2. Pass if the panel fits on the 13 inch screen, shows about 3 Recent lines, and Open BridgeLink is visible at the bottom without scrolling.

More checks for this round:

12. Short menu-bar panel.
   1. Click the BridgeLink icon in the Mac menu bar.
   2. Pass if the panel is short: the 5 action buttons are in one row, the two switches are in one row, and the song, play buttons and volume are in one row.
   3. Pass if Recent shows at most 3 lines, none of them is hidden under Open BridgeLink, and the volume − / + buttons still change the phone volume.
13. Pop-ups on more buttons.
   1. On the Mac press Refresh on Messages and on Photos, Clear history on Clipboard, Pin and Delete on a clipboard row, and New PIN on Devices.
   2. Pass if each shows a short pop-up at the bottom.
   3. On the phone press Find my Mac, Connect, Delete on a History row, and Clear history.
   4. Pass if each shows a short pop-up.
14. Phone Recent lists.
   1. Send a few files. On the phone open Home, then Settings, then More, History.
   2. Pass if there are no "Sending … 40%" lines, no "Cancelling" lines, and no line repeated twice in a row.
