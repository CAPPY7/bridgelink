# Changelog

## 1.3.5 — 16 Dec 2026

Owner feedback round after the owner's 1.3.4 test. Not yet tested on a phone or a Mac.

- Files, both ways: the Mac asks where to save a file from the phone, and the phone asks where to save a file from the Mac. If the Mac save window is cancelled, the file stays in Downloads/BridgeLink. On the phone, the save screen opens by itself only while BridgeLink is on screen; otherwise tap the notification.
- Progress on both devices: the card shows the file name, where it is going, the percent and how much is left. The phone now shows progress while it receives.
- Cancel on both sides really stops the transfer and removes the partial file. A cancel on the phone now also stops a send on the Mac.
- Pop-ups: important buttons in both apps now answer with a short pop-up.
- Mac Photos: tiles redrew only after a click. They now show by themselves, with a spinner while loading.
- Mac Notifications, Messages, Files and Recent: no progress lines, no repeats, and long lists scroll inside a box. The phone Home Recent, Settings Recent and History drop old progress lines and repeats the same way.
- Mac Files: the "Drop files here" box is gone. There is a Choose files button and the list.
- Mac sidebar: no blue outline, and no second "Webcam" label.
- Shared Folder is hidden on the Mac and the phone by one switch. No code was deleted.
- Mac menu-bar panel: short and compact, about 510 points tall, with 3 Recent lines. Open BridgeLink stays visible. The switch label now says "Battery icon", so it is not cut off.

## 1.3.4 — 16 Dec 2026

UI round after the owner's 1.3.3 photos. Not yet tested on a phone or a Mac.

- Mac Devices: after Forget phone or Forget all phones the card now says "No phone paired" with a Pair new phone button. Before, it kept "Paired phone · Connecting" with Forget, Rename and Phone battery, because the card had no "no phone" state and the waiting state was called "Connecting". A paired phone that is away now says "Waiting for phone".
- Mac Devices redraws when the phone drops or its battery changes (the page watcher missed both).
- Forget phone and Forget all phones do nothing when there is nothing to forget, so History no longer fills with repeats. The words count what is left ("No phones are paired now" instead of "Other paired phones stay linked" when none are left). The same History line twice within 10 seconds is one row.
- The Mac tells the phone it was forgotten before closing the link. A forgotten phone that comes back gets a clear "not paired" answer (`bad_token`) and stops retrying; strangers are still dropped silently while pairing is closed.
- The pairing link shows only while pairing is open, never with an empty `pin=`. The help text points to Pair new phone.
- The BridgeLink window opens fitted to the screen and centred.
- Send note, link, clipboard, Ring phone, Start mirror and Start camera no longer say "Sent" or "Asking the phone" when no phone is connected.
- Phone battery, signal, camera and mirror states clear when the phone drops; Photos and Texts stop spinning and show Try again.
- Rename needs a name, and the card shows the new name at once. The "Linked" tag shows only while connected.
- Home, toolbar and menu bar say "Not paired" with no paired phone instead of "Connecting" / "Listening on port".
- Android: the old Mac name goes away when the Mac forgets this phone. Forget this Mac and Switch to this saved Mac show only when a Mac is saved. Home and messages say "press Pair new phone on the Mac" instead of "show the QR code".
- New tests: `UiRoundTests` (Mac), `UiRoundTest` and `UiRoundWiringTest` (Android).

Small fixes (the Low items from the UI audit):
- Mac History: "Paired with (phone)" is written only when a phone pairs for the first time. A reconnect writes "(phone) connected again".
- Android Settings: the "Codes match" row shows only while a match code is on screen.
- Mac Shared folder page redraws when the phone connects or drops (its redraw stamp now includes the link state).
- Android: if the Mac closes the link without answering 3 times in a row, the phone shows "Can't reach your Mac. If the Mac app was reset or this phone was removed, press Pair new phone on the Mac and pair again." The phone keeps trying. The Mac still never replies to unknown phones while pairing is closed.
- Mac menu bar: the pills say "No phone battery" and "No signal" instead of a dash when no phone is connected.
- Mac Reset BridgeLink also clears the list of forgotten phones.
- New tests: `LowRoundTests` (Mac), `LowRoundTest` and `LowRoundWiringTest` (Android).

## 1.3.3 — 16 Dec 2026

Security round. Not yet tested on a phone or a Mac.

- Mac pairing mode. Pairing is now closed by default. Press "Pair new phone" on the Mac to open it. It closes after 2 minutes, after one phone pairs, or when you press Cancel. While it is closed, the Mac shows no QR code or PIN, and it silently drops any connection that has no valid saved token (no PIN, no match code, no reply). The Mac shows "Pairing is closed". Phones that are already paired reconnect as before.
- A new connection can no longer push out a phone that is still saying hello. The Mac keeps every waiting connection by its own id, so a paired phone's token hello works even when other connections are open. At most 2 waiting connections per address (4 in total), still dropped after 10 seconds. Closed connections are always removed from the waiting list (this list used to leak).
- Match code: only one match-code pairing at a time (a second phone gets `pair_busy`). "Codes match" on the Mac now confirms that exact connection and the exact code on screen; if the code changes, the confirmation is cleared. The new phone is saved only after it is really connected.
- A Mac notification shows when a new phone pairs, with a "Remove this phone" button. A new "Forget all phones" button (with a confirm) is under the phone list.
- The Mac log line for a wrong token shows the address, never the token. A Mac notification shows when an address is blocked after 3 failures, once per block (and at most once per 30 minutes per address).
- Incoming files on the Mac: at most 4 at the same time. A repeated file id closes the old half-file first.
- Android: the pair question shows every Mac address in the link, the whole 64-character Mac key, and "Only pair with a Mac you are looking at right now."
- Android: the empty test-only screen in the release app is no longer open to other apps (`exported="false"`).
- New tests: `SecurityRoundTests` (Mac), `SecurityRoundTest` (Android).

## 1.3.2

Fixes for the five problems the owner found in 1.3.1. Build 31. Not yet tested on a phone or a Mac.

- Android Send to Mac: after 100% (or a failure, or Cancel) the In progress row and Cancel send stayed. `LinkDesk.deliver` and `sendPhoto` ended with `publish(status, null)`, which carries no transfer line, so the screen never cleared it. They now always send an empty transfer line (`TransferEnd.CLEAR`), and Cancel send shows only while a file is going. Cancel is reset after every send.
- Big files (over 1 GB) from the phone: the Mac had no incoming card at all, and a resumed partial over 32 KB rejected every chunk (`IncomingFile.seed` kept only the last piece instead of adding up). The Mac now shows a Receiving card on Home and Files with percent, speed, time left, and Cancel, plus one notification for files of 20 MB or more. A phone that starts again from byte 0 is accepted (the partial restarts). A refused file is reported once and the Mac sends `file_cancel`, which now stops the phone's send loop and clears its row ("The Mac stopped the file."). Cancel on the Mac card does the same.
- Webcam, Mirror, Photos: the other side now hears about it. When the Mac asks and the phone switch is off, the phone shows a notification that opens Settings, and the Mac shows the reason and a notification. When the switch is on, the Mac shows "Tap Allow on your phone" until the phone answers. Tapping Don't allow (camera now asks with Allow / Don't allow) or closing Android's screen-share dialog tells the Mac. Starting the camera or screen share from the phone shows a Mac notification. Photos off shows a card on the Mac Photos page.
- Android Settings said "No Mac paired yet" while connected: the name it read was never loaded. It now reads the saved name for the connected Mac, and says "Your Mac" when connected with no saved name. A reconnect no longer renames your saved Mac back to "Mac".
- Shared folder: picking a phone folder sent `folder_root` to the Mac instead of the phone's folder code, so the phone kept syncing its hidden app folder. `folder_root` is now handled on the phone and reloads the folder you picked.
- New tests: `OwnerBugsTest` and `OwnerBugsUiTest` (Android), `OwnerBugsTests` (Mac).

Deep review fixes (same build 31):

- Shared folder never deletes or replaces a file unless it is sure. Each side keeps the last agreed version of every file (`FolderSync`, `FolderMemory` on Android, `SharedBox` on the Mac), saved in app storage per pair of folders. A file is replaced only when the local copy is still the agreed version; a file changed on both sides keeps both copies, with numbered conflict names (`(conflict 1)` up to 99) and no repeat copies. Big files over 32 MB follow the same rule.
- Picking another phone folder no longer deletes or overwrites Mac files: the saved lists belong to one folder, and `folder_index` carries a new optional `root` id.
- A scan that fails, a lost folder permission, or a folder that suddenly looks empty sends no deletes, and you see "Could not read the whole shared folder. Nothing was deleted on the other device." The file list is sorted and capped at 200; files past the cap are never deleted, and you see a note.
- A file you deleted on one side is no longer downloaded back from the other side.
- Half-received shared files are deleted when the link drops or the app starts. Names that cannot sync (tab, colon, direction marks) are left out instead of looping. Shared files over 4 GB are skipped with a note.
- Android shared-folder work runs on one background thread instead of the network thread. The Mac pushes within 60 seconds of the first change even while files keep changing.
- Phone control stops the moment screen sharing stops on the phone (`MirrorGate` checks for a live session), and the Mac is told why (`mirror_stop` with `body`). A failed encoder ends the share instead of leaving a frozen picture.
- Camera: a camera lost to another app or refused by Android now tells the Mac (`cam_stop` with `body`), retries once when the camera is busy, and ignores late callbacks from an old session. A denied microphone no longer blocks the camera.
- Photos: the phone list is ordered by date and id, so no photo is skipped or shown twice between pages; one background thread sends thumbnails; a thumbnail that is still too big is retried smaller, or the name is sent alone. The Mac keeps the newest 400 photos and stops loading, a new thumbnail for the same photo is shown, and a name-only thumbnail keeps the old picture.
- The Mac mirror check timer stops when the mirror stops.
- A saved pairing token that can no longer be read now shows a clear message once, instead of failing silently.
- New tests: `FolderSyncTest`, `ReviewFixTest` (Android), `ReviewFixBoxTests`, `ReviewFixModelTests` (Mac).

Second check (same build 31):

- Mac: a phone's "forget" message could name another saved phone and unpair it. Now a phone can only forget itself (the phone app never sent a name, so nothing else changes).
- Android: sending a second file while one was still going ran both at once. The first to finish cleared the In progress row and Cancel, a new send reset a Cancel you had just pressed, and a stop from the Mac could be missed. Sends now wait in one line and go one at a time.
- Android 12 and newer: BridgeLink data (pairing, history, settings) is left out of cloud backup and of phone-to-phone transfer to a new phone (data extraction rules). Pair the new phone again instead.
- New tests: `AuditTwoTest` (Android), `AuditTwoTests` (Mac).

## 1.3.1

Mac test-suite crash fix. Build 30. No other behaviour change from 1.3.0.

- Mac: the shared-folder event stream (`startFolderWatch` in `MacModelFive.swift`) was given an unretained pointer to its callback box. A file event that ran after the box was freed would read freed memory. This is the suspected cause of `swift test` dying with signal 10 or 11 inside `RoundCTests` (CI run 47309204030, Release run 47325415194; tag v1.3.0 was never published). The stream now retains the box for as long as it lives. New test: `RoundCTests.testFolderEventStreamKeepsItsCallbackBoxAlive`.
- v1.3.0 was tagged but never released. 1.3.1 is the first release of the redesign.

## 1.3.0

The redesign from the approved mockups, on Android and on the Mac. Build 29.

- New app icon on Android and Mac: the owner's pixel-art mascot (orange creature with coffee and a laptop) on brand teal `#0C6B67`. The white background was removed with a border flood fill, colours were snapped to the art's palette, and every size is nearest-neighbour or a palette majority vote, so edges stay hard. `scripts/make-icons.py` rebuilds all of it from `docs/design/icon/mascot-source.jpg`.
- Android icon: adaptive icon with a PNG foreground in every mipmap density, the teal background colour, and a monochrome layer for Android 13 themed icons. Legacy square and round mipmaps are included. The Home header logo uses the same art.
- Mac icon: `macos/AppIcon.iconset` holds every size from 16 to 1024 pre-drawn with nearest-neighbour scaling. `macos/build.sh` now runs `iconutil` on that folder instead of resizing `AppIcon.png` with `sips` (which blurred the pixels). The menu-bar glyph stays the SF Symbol `link`: an 18 pt mascot silhouette was not recognisable.
- Android theme: new palette from the approved mockups (page `#E8F0F0`, ink `#12202A`, teal `#0C6B67`, hero gradient teal to indigo `#1B4060`; dark `#0B1216` with bright teal `#3ECFC4`). Plus Jakarta Sans is bundled (Regular, Medium, SemiBold, Bold). Icons are Lucide line icons as vector drawables, one stroke weight. Licences are in `THIRD_PARTY_NOTICES.md`.
- Android Home: one connection card with phone, lock, and Mac. It says one status word (Connected, Reconnecting…, Needs attention, or Not connected), never the same words twice. The line under it never repeats the word. Connected has one main button, Send to Mac. Not connected has Scan the Mac QR, a short help line, and How to connect steps. Quick actions are a 2×2 grid (Send file, Send note, Clipboard, Find my Mac). Recent activity lists files from the Mac with a file-type badge; tap opens, the share icon shares, See all opens History.
- Android Send: Choose file and Text from photo tiles, the note box and a Send note button, the link field, an In progress card with a percent bar and Cancel send, and the clipboard section.
- Android shell: top bar shows the logo and BridgeLink on Home; other pages show the title and one short link line (dot, Connected / Connecting / Disconnected / Failed, Mac name). The bottom bar keeps Home, Send, Alerts, Texts, Files, and More, restyled with a mint pill on the selected page.
- Round B: every other Android page now follows the mockups. Each page title shows once, in the top bar; pages under More get a back arrow.
- Android More: a link banner with the real Mac name and battery, rows for Remote, Mirror, History, and Settings, and the version line. Back from those pages returns to More.
- Android Alerts: a live banner, the notification mirror and Do Not Disturb rows, the block-an-app field, and the restricted-settings help. The phone keeps no notification list, so none is shown.
- Android Texts: a search box, conversations grouped by number with the latest line and time, a compose button, and the SMS settings. A thread shows the messages as bubbles with day pills and a composer that sends to that number. A new text has a To field and opens the thread after sending. Refresh is in the top bar.
- Android Files: search, All / Received / Sent / Photos chips, Send files / Scan / Shared folder tiles, the shared folder card, and one Recent list of sent and received files with direction badges. Upload is in the top bar.
- Android Remote: trackpad with a dot grid and an on/off switch, left and right click, a media card with real play, pause, skip, and volume, and Keyboard / Drag / Slides tiles.
- Android Mirror: a hero that follows the real sharing state, the target quality numbers, a Smooth / Balanced / Sharp switch, Share and Stop, the control steps, and the camera card.
- Android History: search, All / Files / Notes / Links chips, rows grouped by Last hour / Earlier today / Yesterday / Older with a status word and direction badge; tap a row for Open, Send again, and Delete. Clear is in the top bar.
- Android Settings: grouped cards (Connection, Pairing, Sharing, Notifications, What the Mac may ask, Leave lock, Phone, Permissions, About) with switches only where the app knows the state.
- Home Recent activity merges the latest sent and received items, newest first.
- Mac: the same palette as Android (light page `#E8F0F0`, ink `#12202A`, teal `#0C6B67`, teal-to-indigo hero; dark `#0B1216` with `#3ECFC4`), cards with 20 pt corners, mint wells, pill switches, segmented choices, and chips. Icons are SF Symbols picked to match the Lucide line look.
- Mac font: `macos/build.sh` copies the four Plus Jakarta Sans files (and the OFL licence) into `BridgeLink.app/Contents/Resources/Fonts`. `BridgeFonts` registers them with `CTFontManagerRegisterFontsForURL` on first use and falls back to the system font when they are missing (for example under `swift test`).
- Mac sidebar: brand row, upper-case groups (Phone, Media, Files, Messages, Settings), a mint pill on the chosen page, and the link line at the bottom (dot, Connected · phone name). Arrow keys still move between pages.
- Every Mac page shows the date over the title.
- Mac Home: a teal-to-indigo hero with the phone, the locked link, this Mac, the status, the real batteries, and Pair a phone or Devices. Four quick-action tiles, the note field, Recent activity with file badges and a trash button (Delete activity) plus Clear, and Now playing with song art, round Previous / Play-Pause / Next, and the phone volume.
- Mac Notifications: filter chips, search, the inbox with an icon per row, a Settings card with the three switches, and the reply card.
- Mac Messages: conversations grouped by number on the left (search, avatar, last line, time), the thread as bubbles on the right with a composer that sends to that number. New text opens the old To / Message card. The SIM picker stays.
- Mac Files: a dashed drop card (Choose files, Show drop zone), the transfer card, All / Received / Sent, and rows with coloured file badges and names cut in the middle.
- Mac Clipboard, Shared Folder, Mirror, Webcam, Photos, Devices, and Settings follow the mockups with the controls the app already has. Settings lists the real keyboard shortcuts. The menu-bar panel has a hero header with battery and signal pills, action tiles, the switches, media with volume, Recent, and Open BridgeLink.
- New Mac round-C screenshots: `mac-c-*.png` (every page, light, 1280×800 at 2x, paired), `mac-c-home-dark.png`, `mac-c-settings-dark.png`, `mac-c-popover.png`. The old screenshot names stay.
- Mac layouts use a two-column `SplitColumns` layout that stacks under 820 pt. No ViewThatFits, blur, or shadows were added, so the page-switch timings stay under their limits.
- Mac Home at the 800×500 minimum window hides the hero phone and Mac art and puts the four quick-action tiles in two rows, so the status line and tile captions stay whole. The menu-bar panel keeps the full “Play on phone” label (no icons on those three buttons) and a white ring around the status dot on the teal header.
- Not tested on a real device.

## 1.2.3

- Android uses a Material 3 NavigationBar (Home, Send, Alerts, Texts, Files, and More) and a NavigationRail at 600 dp and wider. Every page has a top bar. Colours stay the fixed BridgeLink light and dark schemes. Dynamic colour stays off (`BridgeScheme.DYNAMIC` is false).
- Empty, loading, and error sentences go through `PageStateCopy` on Android and `MacPageState` on Mac Photos. Try again stays on the existing load line. Call alerts and phone photos on Android Settings are switches with a supporting line.
- Android History and Messages scroll with LazyColumn. File rows truncate long names in the middle, show KB/MB/GB, and show Sending, Done, or Failed as an icon plus a word.
- The link state on the Android top bar and Settings, and on the Mac toolbar and Home connection stat, comes from one mapper each (`LinkFace`, `MacLinkFace`): Connecting, Connected, Disconnected, Failed.
- Mac Recent activity has Delete and Clear. Delete calls `deleteActivity` with the raw history line. Clear calls `clearActivity`.
- Mac menu shortcuts: Command-1 through Command-9, Command-F, Command-Return, Command-comma for Settings, and Command-W to close. They go through `ShortcutMap.command`.
- Reduced motion skips the Android page fade and the Mac toast slide. Buttons keep the focus ring. Contrast of the token pairs is computed by `Contrast.ratio`.
- Screenshot tests use Roborazzi on Android (light, dark, font scale 1.3) and the existing Mac screenshot script, including an 800×500 window and a 1920×1200 window.
- Build 28.
- Not tested on a real device.

## 1.2.2

- Mac Home, Mac Settings, and the menu-bar panel build one phone volume control, `PhoneVolume(model:)`. The − and + buttons call `PhoneVolumeActions.quieter` and `louder`, the same functions the tests call. There is no typed volume field.
- The trackpad banner's Allow and Not now buttons call `TrackpadAskBanner.allow` and `TrackpadAskBanner.notNow`.
- A phone link status goes through `PhoneModel.onStatus`. "Dismissed a notification" shows the snackbar "Notification dismissed". A "Turn on Shared folder…" status shows that same line.
- The shared-folder index is sent from the file watcher and from a poll, both at 10 seconds, including the app-private default folder. The protocol quiet time stays 60 seconds. Picking a folder with the system picker is an owner device step.
- Phone photo listing is newest first and at most 30 (`PhotoRules.PAGE`). Off returns an empty list. Saving selected photos on the Mac sends `photo_get` for each one. The photo bytes arrive as a normal file and are written under Downloads/BridgeLink. There is no `photo_data` message.
- When the Mac network path is unsatisfied, the live link is dropped and the status says the Wi-Fi link dropped. When the phone loses the network, it is not connected and the dial list is only the saved Mac host and a Bonjour host.
- Mac activity delete and clear remove that row from the history file. Phone history delete and clear remove the database row. Resend queues the same kind and body.
- The menu-bar panel takes battery, signal, and the latest notification title from `MenuPanelCopy`.
- Build 27.
- Not tested on a real device.

## 1.2.1

- Every Mac PERF row is within 20 percent of the 1.1.9 median of three samples, or under the 2 ms heartbeat limit. The numbers and job links are in docs/PERF.md.
- Mac window shell no longer rebuilds colour tokens, an environment object, eleven hidden shortcut buttons, or a window-wide animation. Command-1 to Command-9, Command-F, and Command-Return stay in the Pages menu.
- Mac Home and Mac Settings use the same phone volume control as the menu bar (quieter, slider, louder). The typed volume field is gone.
- Allow, Dismiss, On/Off, and Send actions show a short toast. That includes the trackpad Allow banner.
- A status line is never only an IP address. Finding the Mac says it is connecting on this Wi-Fi.
- The phone sends a shared-folder index that includes a new file. The Mac writes that file into BridgeLink Shared when the file bytes arrive.
- Mac Photos asks, stores a page, stores a thumbnail, and clears the list when photos are turned off. Each step is tested.
- Opening the phone app after the link service has stopped brings the link back without a tap.
- Mac activity rows show a name, where it came from, a size when the file note has one, and a clock time. They do not show in/out codes.
- The web demo, its npm project, and the web CI job are removed. The apps are the Android app and the Mac app. CI is android, mac, and emulator.
- Build 26.
- Not tested on a real device.

## 1.2.0

- The Mac window is a sidebar with Phone, Media, Files, Messages, and Settings, a detail page, and a toolbar. The window stays between 800×500 and 1920×1200 points and remembers its size. The menu-bar panel is unchanged in job: link status, quick actions, volume, then Open BridgeLink.
- Mac and Android share a fixed light and dark palette. Spacing is 4, 8, 12, 16, 24, 32. There is no wallpaper colour. The plan is docs/DESIGN.md.
- Mac pages read the area stores they need. They no longer take the whole link model as an environment object.
- Build 25. The prompt named build 24, which is already 1.1.9.
- Not tested on a real device.

## 1.1.9

- A GitHub release attaches only BridgeLink-android.apk and BridgeLink.dmg. The Mac zip, appcast.xml, and SHA256SUMS are no longer built.
- The Mac and the phone no longer have Check for update. Download the APK or the DMG from the GitHub release.
- Already published releases are left as they are.
- Not tested on a real device.

## 1.1.8

Fixes from the owner's device test of 1.1.7 (OnePlus phone and MacBook Air).

- Mac scrolling and clicks: pages were thrown away and rebuilt on every store change (`.id(stamp)` in PageWatch.swift), which reset the scroll to the top and swallowed clicks. Pages now keep their identity and only redraw. The windows and the menu-bar panel take the first click, sidebar rows and buttons are clickable on their whole area, and the panel activates the app before it opens.
- Mac Photos no longer reloads in a loop (the same rebuild re-ran onAppear, which asked for the list again and cleared the selection).
- Phone Home no longer says "Connected to the Mac" and "Not connected" at the same time. A stale line is replaced.
- Opening the phone app reconnects to the saved Mac when the link service was stopped (for example after the app was swiped away).
- A late Bonjour answer for the same address no longer drops a working link. The status says "Found the Mac on this Wi-Fi. Connecting…" instead of a bare IP address.
- The Mac battery shows on the phone again: the Mac sends it on every new link, and the phone saves it for Home instead of looking for it in the activity list.
- Tapping Allow, Dismiss, and the main switches shows a short pop-up (snackbar on the phone, toast on the Mac) that says On, Off, or what happened.
- History deletes itself after 24 hours on both apps (phone database and Mac activity file).
- Phone History rows say "Sent to the Mac · File · 1.2 MB · Today, 3:42 PM" instead of "out file · name".
- Volume: phone Remote page has a Mac volume slider with quieter and louder buttons. The Mac menu-bar panel has a phone volume slider with − and +.
- Shared folder: on Android 10 and newer the phone asks you to pick the folder (it opens at Documents/BridgeLink Shared), because the old default folder was hidden under Android/data. A picked folder is also checked every 30 seconds. If one side has Shared folder off, the other side now says so.
- Not tested on a real device.

## 1.1.7

- The Mac window state is split into small stores (connection, notes, notifications, media, clipboard, photos, trackpad, files, settings, texts). A mirror update does not publish the photo or message store.
- A file send shows percent, speed, size, and time left, with Cancel, on the Mac and the phone.
- Photos, Messages, Notifications, Files, and Received show a loading sentence, and a plain error with Try again when that load fails.
- Photo tiles decode a real image once and reuse it. A slow message publish is timed through the list update, not only the list math.
- The Mac link tick now runs every 20 seconds, same as the phone heartbeat. The tick itself is what the speed test times.
- Speed numbers in docs/PERF.md are the single printed PERF lines from CI run 46418512388 (commit 591f43a). The before column is not measured. Screenshot pixels from that run are not byte-identical to docs/screenshots; design-compare does not fail on a pixel difference, and those PNGs were not committed.
- Not tested on a real device.

## 1.1.6

- The phone clears the asleep line when the Mac accepts the hello (`hello_ok`), not only on `paired` and `mac_awake`.
- Lock and wake go through MacWake into pause and resume. The saved trackpad switch is not rewritten.
- Auto-stop treats phone control as its own state. Mirror being on does not count as phone control. Trackpad-only use still stops on the real timer.
- New texts update the message list at most 10 times a second. Photo tiles keep a thumbnail cache. The text list is its own object, so one text does not republish every page.
- Screenshots in docs/screenshots show Received from the Mac, Connected now, Auto-stop, the trackpad Allow banner, and the Photos grid. The emulator copy step overwrites old phone pictures.
- Not tested on a real device.

## 1.1.5

- Webcam mic can be turned off and on again. The new session sends sound, and Stop releases the microphone.
- Locking or sleeping the Mac pauses the trackpad without turning the saved switch off. Wake sends mac_awake and the phone drops the asleep sentence.
- Listener and phone reconnect waits grow 1, 2, 4, 8, then 15 seconds. The port still moves only when it is already in use.
- Phone Home shows Received from the Mac (last five files, Open, Share, Show all).
- Mirror says Starting… until the first frame, then Picture is live. No picture after 5 seconds says so. A decode problem is a plain sentence. The OSStatus stays in the log.
- Mac Photos is a thumbnail grid with select, clear, save, and load more.
- Settings has Auto-stop (5, 10, 30 minutes, or Never). The Mac timer stops mirror, camera, phone control, and pauses the trackpad. The phone stops mirror and camera if the Mac is gone.
- The Mac shows an Allow / Not now banner when the phone asks for the trackpad, plus Open Accessibility settings when that permission is off.
- Slow trackpad drags keep their fraction and move the pointer.
- Devices shows Connected now for the live phone.
- 1.1.4 was not released. The items it claimed and did not ship are in this version.
- Nothing in 1.1.5 was tried on a real phone or Mac yet.

## 1.1.4

- Not released. CI was green on build 19, but the device checks were not done.
- The link listener keeps its port unless the port is busy, and the phone can show Connected.
- Webcam controls and the files notification were started. The Received list, Photos grid, Auto-stop, and one-click trackpad Allow were claimed here and were not in the build. They moved to 1.1.5.
- Nothing in 1.1.4 was tried on a real phone or Mac.

## 1.1.3

- The Mac design check now draws the real pages and fails if a page comes out blank.
- Turning the trackpad or shared folder on from the phone works quietly when the Mac switch is already on. If the Mac refuses, the phone's trackpad switch turns back off.
- Hint text inside Mac text boxes is light grey and easy to read.
- At the smallest Mac window, buttons and filter labels are no longer cut off. The address menu is dark.
- Devices shows the port as 8787, not 8,787.
- Opening a file from history never crashes, and the file check no longer runs on the phone's screen thread.
- Only web links (http or https) open from history.
- The Mac sidebar and Home page follow the design more closely. Photos is under Tools. Music settings moved to Settings.
- Nothing in 1.1.3 was tried on a real phone or Mac.

## 1.1.2

- Screen share, the camera, and remote control stay off until you turn them on in the phone's Settings. You still tap Allow each time.
- Sending or opening a file from history uses that one file. A missing file says it is no longer on the phone.
- The phone cannot turn the Mac shared folder or trackpad on. Turn those on from the Mac. Turning them off from the phone still works.
- A Mac paired with an older BridgeLink asks you to forget it and pair again with the QR code. It does not keep reconnecting.
- An old unencrypted clipboard history file on the Mac is deleted. New history stays sealed, and it stays off until you turn it on.
- Asking for flash on the front camera keeps the front camera and turns the flash off.
- The microphone is not released while a read is still running.
- New dark Mac design for Home, Notifications, Messages, Files, Clipboard, Devices, Mirror and Settings (D1–D8).
- Home has one box for a note or a link. Settings uses a slider and 15/30/60 s choices for leave-lock.
- Mac screenshots are now compared side by side with the owner's design images (D9).
- Nothing in 1.1.2 was tried on a real phone or Mac.

## 1.1.1

- A shared-folder path cannot leave the folder, including a look-alike name or a symlink.
- A half-written download is not treated as finished unless the byte counts match.
- A picture that fails to send is dropped, instead of retrying in a tight loop.
- Screen share and the camera check Stop and the permission before they post the foreground notice.
- A text with no messages does not crash. File names drop right-to-left tricks and keep a short extension.
- Open scans automatically stays off until you turn it on, and only a file the phone marks as a scan opens.
- A Mac folder send gives up after 30 seconds instead of waiting forever.
- A release tag must look like v1.2.3 and is passed in as an environment value, not pasted into the script.
- The phone accepts a paired Mac only after a QR proof, a confirmed match code, or a token it already saved. It does not pin the fingerprint on a saved-token reconnect.
- A message that is not part of pairing is ignored until the phone is paired.
- Screen control works only when the phone is paired, control is on, and a mirror is active.
- A picture from a Mac that is not the live paired one is dropped.
- A shared photo is sent as a file. Text from a photo stays on the Send page.
- The Mac can turn folder sync and phone input off. Turning them on from the Mac is ignored.
- Clipboard sync stays off until it is turned on. A mode you already chose is kept. Mac clipboard history is a separate switch and stays off until it is turned on.
- A photo is scaled so the long side is at most 2048 pixels. A photo that is still too large says so.
- History keeps the path of a sent file. A missing file is not opened or sent again.
- The microphone stops when the camera stops. Two edits of the same shared file keep both copies. Looking up a shared file does not create the folder.
- Leave-lock sends a lock only when leave-lock is already on. Check for update hashes the disk image from a file and shows it in Finder. That hash is not a paid signature.
- Nothing in 1.1.1 was tried on a real phone or Mac. CI runs unit tests and the emulator pairing test.

## 1.1.0

- Removed the away path, the combined list, and when-this-then-that rules.
- Leave-lock stays off until you turn it on.
- Added call alerts with Decline, transfer history, phone photos, a sharper mirror, a menu-bar status panel, pause phone notifications, text from a photo, and Finder Send to phone for files and text.
- The phone setup walks through each permission. Skip is on every page.
- Failures the user can see are plain sentences.
- The phone link file is split. Connecting stays in one place. Clipboard, alerts, files, ringing, and battery stay in another. Incoming messages stay in a third.
- Nothing in 1.1.0 was tried on a real phone or Mac. CI runs unit tests and the emulator pairing test.

## 1.0.1

- Away from home keeps its room after a sleep, closes only after 10 quiet minutes, and says "Away link down" if it drops. It says paired only after the Mac accepts the phone.
- A file from the Mac is not opened by itself. You get Open and Show in Downloads. An install file has no Open button.
- Password-manager clipboard items are not copied or stored.
- The phone reconnects only after a boot or an app update.
- This build was not tried on a real phone or Mac yet.

## 1.0.0

- First open on the Mac is a short setup window: notifications, local network, launch at login, then the pairing QR.
- First open on the phone asks you to allow notifications, turn off battery limits, and read the restricted-settings note. Tap I'm ready when that is done.
- Check for update reads the release list. If a newer version is there, it opens the download page. Reset BridgeLink forgets the paired devices, the saved history, and the Mac key. Quit and open the Mac app again after a reset, then pair.
- The release includes appcast.xml next to the disk image, the zip, and the signed APK.

## 0.13.0

- The Mac can show the phone screen in a window. The phone encodes H.264. The Mac decodes it. Low, medium, and high set the size and the frame rate. Closing the window stops the picture.
- A click, drag, or scroll in that window taps the phone. Back, Home, and Recents are buttons. Typing needs a text field on the phone. Turn on BridgeLink under Accessibility. Android 13 and newer may need Allow restricted settings first. The Mac never unlocks the phone.
- The phone camera can show live inside BridgeLink, front or back, with zoom, flash, and the mic. Share that window in a call. A camera that appears in Zoom, Meet, or FaceTime needs a paid Apple Developer ID, so that extension stays off.
- Away from home can use a free relay after you pair once on the same Wi-Fi. The relay only forwards locked frames. It cannot read them. The address starts with wss://. Setup steps are in Setup for the owner.

## 0.12.0

- Texts can be read and sent from the Mac. A new text shows a banner. If the phone has two SIMs, you can pick one. Allow SMS on the phone. A sideloaded app may need Allow restricted settings first.
- One folder on the phone and BridgeLink Shared on the Mac stay in sync. New, changed, and deleted files are copied. If both sides changed a file, the original stays and the other copy is saved with BridgeLink conflict in the name. Sync can be paused. Files over 32 MB are skipped.
- Automations are simple when-this-then-that rules, up to eight. Examples: the phone connects, the battery is under 20%, the phone joins home Wi-Fi, or a text has a code.
- The phone can be a trackpad, keyboard, and slide remote. Drag moves the pointer, two fingers scroll, and a button right-clicks. Slide next and previous press the arrow keys. The laser is a red dot on the Mac. The Mac needs Accessibility the first time.

## 0.11.0

- The phone can play, pause, skip, and set the volume of music on the Mac. The Mac can do the same for music on the phone, including the song name and a small picture when notification access is on.
- If you turn it on, the phone watches the Mac over Bluetooth. When the signal stays weak, the Mac locks. It never unlocks. Charging the phone, or "I am at my desk", skips the lock.
- The Mac has one inbox for notifications, text messages, and received files. You can search it and filter it. Passwords and codes are hidden.
- Both apps keep the last 100 clipboard copies. You can pin, search, and delete them. Passwords, card numbers, and codes are not stored.
- Scan a document on the phone. It is saved on the Mac and opened. If the document scanner is missing, pick a photo instead.

## 0.10.0

- Files can be up to 4 GB. They still stream in small pieces, can resume, and can be cancelled. A folder is sent as a zip. Several files can be sent together. A received file opens when it is saved.
- The Android share sheet sends every file you picked, not only the first. On the Mac, drop files on the window, the menu-bar icon, or the drop zone. Finder has Services, Send to phone. Share has BridgeLink.
- Notification banners can be dismissed both ways. If the app allows a reply, the Mac can send it. An app can be blocked. Do Not Disturb can stay quiet on the other side.
- A low battery and a full battery are announced on the other device.
- Find my phone rings on the alarm stream, so the mute switch does not hide it. Either side can stop it.
- A code in a notification or an SMS is copied on the Mac and cleared after 60 seconds. The code is not written into the activity list.
- Links open both ways. You can choose to open them right away.
- Clipboard sync can stay on. Passwords and card numbers are skipped. Pictures on the clipboard are sent when they are small enough.
- Saved Macs and phones can be renamed. If the Mac key changed, the phone shows a button to forget it and scan again.
- The link stays TLS. New messages use the same encrypted connection.

## 0.9.0

- The phone uses a new screen: Home, Send, Notifications, Messages, Files, Remote, Mirror, and Settings.
- The Mac app has a menu-bar panel and a window with a sidebar. Drop a file on either one.
- Light and dark follow the system. Features that are not built yet say so, instead of pretending to work.

## 0.8.0

- The Mac app is a disk image with an icon. The first-open steps are correct for macOS 13, 14, and 15.
- Builds are signed with one self-signed certificate when the Mac signing secrets are set, so macOS can keep permissions across updates.
- The QR code lists every local Mac address. The phone tries each one.
- Scan the Mac QR is the first pairing button.
- Activity history is saved on the phone and the Mac.
- Battery is sent both ways when it changes.
- If Android restarts the link, the phone reconnects to the saved Mac.
- A release with missing Android signing secrets fails instead of shipping a debug APK.
- Link errors say what to do next. The Mac firewall has its own message.
- Both apps can save a diagnostics file with no keys and no message text.

## 0.7.0

- A stalled file send can no longer freeze the phone. Socket open, close, read, and write run on connection threads. Closing the link does not wait on a blocked write. A write that makes no progress for 20 seconds closes the socket.
- Each connection attempt has its own thread. A new connect does not wait behind the old read loop.
- If Android refuses to start the link service from the background, the message is kept and a notification says to open BridgeLink. It does not crash.
- Link failures are chosen by type (key changed, wrong code, rejected phone, version, timeout, refused, network). The screen does not match words inside an error.
- Notification text is shown on the Mac only when the Mac is unlocked and Show notification text is on. Otherwise the Mac shows the app name. The text is not written into the activity log.
- Android 13 and newer shows the restricted-settings steps before notification access, and detects when that setting is still blocked.
- Clipboard history, leave-lock, rate-limit, and replay helpers that were not used by either app were removed.
- The Mac app stays sideloaded and ad-hoc signed. No Apple Developer ID.

## 0.6.0

- Files go both ways. The name is sanitized, the size is capped at 100 MB, and the SHA-256 is checked before the file is kept. The phone saves into Downloads/BridgeLink. The Mac saves into ~/Downloads/BridgeLink.
- A link is sent only if it is http or https. The Mac asks before opening it. The phone opens it when the screen is on.
- The Android share sheet can send text, a link, or one file. A Quick Settings tile opens the app. A file dropped on the Mac menu window is sent.
- A dropped file transfer resumes from the bytes the other side already stored. The menu-bar icon accepts a dropped file. Command-Shift-D opens the panel. The phone can ring the Mac, and the Mac can stop the phone ring. A clipboard just received is not sent straight back.
- The phone can send its battery level after pairing. Notification mirroring and OTP copy exist and stay off until you turn them on. The Mac shows the app name, not the notification text, in the panel.
- v0.4.0 can still pair. These messages are new types on the same link.

## 0.4.0

- A typed PIN is no longer a proof. Without the QR fingerprint, both screens show a match code. The nonces are committed with SHA-256 before they are revealed, so a relay cannot grind them. A bad reveal or three wrong confirms drops the link on both sides.
- Opening a pairing link connects immediately. The fingerprint is saved before the handshake, so the QR proof is not skipped.
- Forget runs even while the phone is blocked waiting for the Mac. It clears the token.
- An API 34 emulator test pairs by QR, sends a note, forgets, and pairs again with the match code.
- A wrong PIN, a changed key, or a rejected token stops reconnecting and keeps the reason on screen.
- Forget on either side tells the other and drops that device only.
- The Mac caps waiting connections, refreshes Wi-Fi addresses, skips VPN and bridge addresses, and a new PIN does not sign out phones that are already paired. The PIN countdown restarts the code after two minutes.
- The pairing token on the phone is sealed with the Android Keystore. The keystore generates the IV. It is not stored in a plain file.
- The phone can scan the Mac QR in the app, or the camera app can open the pairing link.
- Payload values may be numbers and booleans, not only strings.
- v0.3.0 cannot talk to 0.4.0.

## 0.3.0

- Phone and Mac speak length-prefixed frames and TLS. The phone pins the Mac certificate.
- Socket writes on Android run off the main thread.
- The foreground service declares the network permissions Android 14 requires.
- Pairing uses a one-time PIN, a QR link, Wi-Fi discovery, and a saved token. A failed new connection does not drop the paired phone.
- The Mac app can quit, show About, toggle launch at login, and choose what to do with the phone clipboard.
- The phone reconnects after a network change and after boot when a token is saved. Ring uses maximum alarm volume and stops after 2 minutes.
- GitHub Actions runs tests on every push. The release workflow creates the release. A missing signing secret produces a clearly named debug APK. The Mac build fails if either CPU slice is missing.

## 0.2.0

- First installable Android APK and universal Mac zip. Cleartext notes, clipboard, ring, and a PIN. Replaced by 0.3.0. The two versions cannot talk to each other.

## 0.1.0

- Source only. No installable apps.
