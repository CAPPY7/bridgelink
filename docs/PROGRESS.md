# Progress

v1.1.4 is the device-test fix build (reconnect after sleep, mirror, webcam controls, trackpad allow, connected status). It is not tagged until android, mac, web, and emulator are green on the same commit. Nothing in 1.1.4 has been tried on a real phone or Mac.

v1.1.3 is published. It has the Mac design check, readable hints, port text, and history safety. CI: https://github.com/CAPPY7/bridgelink/actions/runs/46360398950

v1.1.2 is the phone-switch and Mac design build. Nothing in 1.1.2 has been tried on a real phone or Mac. CI is green: https://github.com/CAPPY7/bridgelink/actions/runs/46352138461 (android, mac, web, and emulator all passed) on e9bf058. The tag is published only after that same green commit.

v1.1.1 is the fix build on top of the published v1.1.0. Nothing in 1.1.1 has been tried on a real phone or Mac. The tag is published only after android, mac, web, and emulator are green on the same commit.

v1.1.0 is the phase 2 build. v1.0.1 was the published fix build. There is no v1.0.0 release. Nothing in 1.1.0 has been tried on a real phone or Mac.

## Done in code
- Stage 1 bug fixes are in v0.8.0.
- Stage 2 design is in v0.9.0.
- Stage 3 half-done features are in v0.10.0.
- Stage 4 easy features are in v0.11.0. Media control works both ways. The Mac can lock when the phone leaves, and it never unlocks. Clipboard history keeps 100 items and skips secrets. A phone scan is saved on the Mac and opened.
- Stage 5 medium features are in v0.12.0. Texts, a shared folder, and the phone trackpad, keyboard, and slides.
- Stage 6 hard features are in v0.13.0. Screen mirror, control while mirroring, and the phone camera inside BridgeLink. The remote path from that stage was removed in Part B.
- Stage 7 polish is in the 1.0.1 code. First-run setup on both apps, Check for update, Reset BridgeLink, and the docs for macOS 13–15 and Android 8–15. It was never published as v1.0.0.

## Next exact step
N1. Fixed. The phone link files import MediaControl from the phone package. CI is green: https://github.com/CAPPY7/bridgelink/actions/runs/45129681527 (android, mac, web, and emulator all passed). NOT TESTED on a device.
N2. Fixed. The old history notes say relay again. Those two renamed words are gone from docs, and docs/dev matches commit 9308299. NOT TESTED on a device. CI is green: https://github.com/CAPPY7/bridgelink/actions/runs/45145441865
N5. Fixed. A big shared file is accepted only when the folder is on, not paused, and linked. The check is in StageFive.folderAccept and FolderFlags.allows. NOT TESTED on a device. CI is green: https://github.com/CAPPY7/bridgelink/actions/runs/45145441865
Next: N3, drop a stale shared-folder ack before the same file is sent again.
N3. Fixed. A shared-folder ack is dropped before file_begin and after file_end or file_cancel. A stale ack from an older send is not used. NOT TESTED on a device. CI is green: https://github.com/CAPPY7/bridgelink/actions/runs/45145441865
N4. Fixed. Shared-folder begin, chunk, finish, and drop run on the folder queue. Notes hop back to the main thread. has() stays a locked read. NOT TESTED on a device. CI is green: https://github.com/CAPPY7/bridgelink/actions/runs/45145441865
N7. Fixed. A message whose sender is relay is refused and shown to nobody. NOT TESTED on a device. CI is green: https://github.com/CAPPY7/bridgelink/actions/runs/45145441865
N6. Fixed. Shared-folder send and receive moved from PhoneFive into PhoneFolder. No file under android/app/src/main is over 900 lines. Every old message type is still handled. NOT TESTED on a device. CI is green: https://github.com/CAPPY7/bridgelink/actions/runs/45145441865
N8. Fixed. An update file name keeps only letters, digits, dots, and dashes. Anything else, including a path trick, is saved as BridgeLink-update.dmg. NOT TESTED on a device. CI is green: https://github.com/CAPPY7/bridgelink/actions/runs/45145441865
N9. Fixed. The owner setup note now says Check for update downloads the disk image, checks the hash, and opens it. NOT TESTED on a device. CI is green: https://github.com/CAPPY7/bridgelink/actions/runs/45145441865
N10. Fixed. The bug notes for the main thread and the long phone file now say Partly. The false zero self-audit line is gone. NOT TESTED on a device. CI is green: https://github.com/CAPPY7/bridgelink/actions/runs/45145441865
Next: Part B.
B1. Partly. The away path is gone from the apps. Old messages of that kind are ignored and never sent. The removal search still hits old progress notes that must stay, and one current architecture sentence. NOT TESTED on a device.
B2. Fixed. The demo calls the alerts list alerts. Incoming messages are in LinkReceive. The old list file and the old share file are deleted once. The owner checklist does not use the old list word. NOT TESTED on a device.
B3. Partly. When-this-then-that rules are removed. Old rule messages are ignored and never sent. The saved rules setting is deleted once on launch. The Mac still has the Apple events entitlement because media scripts need it, and that key name still matches the search. NOT TESTED on a device.
C. Fixed. Leave-lock stays off until you turn it on. A lock setup from the other side changes distance and wait only. The feature list says off by default. NOT TESTED on a device.
Next: Part D. New features, starting with call alerts.
B4. Partly. No leftover string, icon, or permission belonged only to the removed features. Phone state stays. The B1 and B3 searches are not fully clean, for the reasons above. NOT TESTED on a device.
D1. Fixed. A ringing call can show on the Mac with Decline. Call alerts stay off until you turn them on. A non-call notification is skipped. The listener is not used while the feature is off. NOT TESTED on a device.
D2. Fixed. Transfer history keeps old rows, searches with escaped wildcards, skips secrets, and stays off the main thread. NOT TESTED on a device.
D3. Fixed. The Mac can ask for phone photos, 30 at a time, newest first, only while the feature is on. The full photo uses the existing file check. NOT TESTED on a device.
D4. Fixed. Mirror bitrate follows the picture, medium is 24 frames a second, a still picture is repeated, and the display listener is removed when the mirror stops. NOT TESTED on a device.
D5. Fixed. The menu-bar panel shows battery, signal, and the latest notification. Signal bars are sent only when they change. There is no widget. NOT TESTED on a device.
D6. Fixed. Pause phone notifications follows the phone's reply. Missing access shows the Settings sentence. NOT TESTED on a device.
D7. Partly. Text from a photo uses the bundled model, runs off the main thread, and caps the words. The photo picker needs no storage permission. The APK size change was not measured, because no older APK was kept here. NOT TESTED on a device.
D8. Fixed. Finder Send to phone accepts files and text. Services refresh when the app opens. The setup window and the user guide show the steps for macOS 13, 14, and 15. NOT TESTED on a device.
E. Fixed. Setup is one page at a time, with Skip, and Settings lists each permission. The page list is tested for Android 8, 10, 12, 13, and 14. NOT TESTED on a device.
F. Partly. Failures say what happened and what to do. A raw error is not shown. The sentences live in the phone failure table and the Mac failure table, not in one Android strings file. NOT TESTED on a device.
G. Partly. The feature list says Built – NOT TESTED on a device, or Removed in phase 2. Old bug notes still contain the word self-tested, and those notes stay. NOT TESTED on a device.
H. Fixed. The owner checklist is docs/OWNER_TEST.md. Every step says what you should see. Nothing in it was run on a device.
Next: owner test. The checklist is docs/OWNER_TEST.md.

## Open problems
- The v0.13 audit is kept with the developer notes. Items not listed under Done below are still open.
- The phone link is split. LinkService keeps the old name. LinkCore owns the socket. LinkDesk owns clipboard, alerts, files, ringing, and battery. LinkReceive owns incoming messages. NOT TESTED on a device.
- Mac permissions can still reset after an update until MAC_SIGN_P12_BASE64 and MAC_SIGN_P12_PASSWORD exist.
- Check for update reads the version, downloads BridgeLink.dmg and SHA256SUMS when a newer version is listed, checks the hash, and opens the disk image. The Sparkle framework is not linked, because that needs an EdDSA secret that is not in this environment. It does not install the update by itself.
- A free share extension can stay hidden until the app is opened once. Finder Services, Send to phone, is the backup.
- The document scanner needs Google Play services. If it is missing, the phone asks you to pick a photo instead.
- Leave-lock needs Bluetooth on the phone and Accessibility on the Mac so the lock shortcut works. The Mac is never unlocked by the phone.
- The trackpad also needs Accessibility on the Mac. BridgeLink shows the steps.
- Shared folder files over 32 MB are sent as a normal file into the shared folder. Smaller files still use the old shared-folder pieces.
- Screen mirror needs the phone to allow screen share each time Android asks. Control needs the accessibility service, including Allow restricted settings on Android 13 and newer.
- The phone camera inside BridgeLink is the free webcam. A system camera for Zoom needs a paid Apple Developer ID. That extension is in the repo and stays off.
- The phone and the Mac link only on the same Wi-Fi. The remote path is removed. NOT TESTED on a device.
- The signed downloads are produced by the Release workflow. This environment cannot sign them or upload them.
- Do not create a new Android signing key. Do not print secrets.

## Fix-all done
- C1. Phone reconnects by itself after a clean disconnect. A bad key or a bad code does not.
- B1. The remote path is removed. Old messages are ignored. The phone and the Mac stay on Wi-Fi. NOT TESTED on a device.
- C2. A pairing link asks before it connects, and a different Mac does not receive the old token.
- C3. Received files are not opened by themselves. The share sheet asks before it sends.
- C4. Away from home goes back to Wi-Fi when the network returns, and the heartbeat stays up on the relay.
- C5. Each phone has its own away secret. Forgetting that phone deletes the secret.
- C6 partly. Every feature message is named in a test and round-trips. The emulator still only sends one real note.
- N8. Switching to a saved Mac uses that Mac's token. The handshake does not swap the token in the middle, and a mismatch does not erase a saved token. Forget removes that Mac from the token book.
- N9. Picture send drops a whole frame, not a 24 KB piece. The screen, the camera, and the mic each have their own queue.
- N10. Looking for the Mac clears itself when the search stops, and the multicast lock is released even if the search fails.
- H6. A shared-folder piece is decoded, written, and hashed off the Mac main thread. The status line still updates on the main thread.
- X1. Activity history is read and written off the phone's main thread. The database no longer allows main-thread queries.
- L6. The "Sending — N%" line is shown at most once a second. 100% is always shown.
- L3. Seek uses the real time in the song. It no longer jumps to the start.
- M5. Each phone notification uses its own Mac banner. Dismiss removes that banner. A banner that can be answered has its own Reply action.
- M6. The same notification is not sent again. A progress-bar update is sent once, then later progress updates are skipped.
- M8. Mac Focus is asked for, and the reason is in the app. A free sideload cannot send Mac Focus to the phone. Phone Do Not Disturb still quiets Mac banners.
- M14. A shared-folder path that starts with a dot is refused, including .seen.
- M9. The clipboard can be sent from a Quick Settings tile or the BridgeLink notification. Both open a short screen, because Android 10 and newer will not share the clipboard in the background.
- M19. A drag keeps the button down until the drag ends. It does not click on every move.
- M26. The disk image is mounted where the layout step can see it.
- N14. Switching to a saved Mac adds that address. It does not throw away the others.
- L5. Changing the ring volume cannot stop the ring if the phone refuses it.
- M20. The send pages no longer say a folder can be sent. They send files.
- L4. The same code is sent once. A different code, or the same code after a minute, is sent again.
- M17. Mirror taps use the real screen size, including the system bars.
- NB1. The clipboard tile waits until the short screen is in front, then reads once.
- NB2. Send clipboard uses the same sensitive-clipboard check as that short screen.
- NB8. A drag sends drag_end when the finger lifts. The Mac lets the button up. Silence for 3 seconds does the same.
- NB9. A hand-started release waits for the checks of the typed tag, and stops if that tag does not exist.
- NB7. The Mac window says a folder is sent as a zip. The phone still sends files only.
- NB3. The code check and the away sign-in flags take one lock.
- NB4. Alert notices stay in 100 to 189, so they never reuse a file notice number.
- NB5. Mirror taps measure the screen from the accessibility service.
- NB6. A picture frame keeps the key flag from its first piece. The screen, camera, and mic take turns.
- NB10. The shared-folder check hashes on the folder queue. Scan, send, write, and delete stay on that queue. The window updates on the main thread.
- Q5. The folder queue reads a locked copy of the folder switches, not the window's own fields.
- Q1. The Mac mouse button uses the same drag helper as the test.
- NB11. The phone no longer reads or sends the Wi-Fi name. An old wifi message is still ignored on the Mac.
- NB13. Mac signing cleans up before the temporary keychain is created, so a failed import still deletes the certificate file and that keychain.
- NB12. The stale update file in the repo root is deleted. A release still writes a fresh one.
- V4. A finished file chunk wakes a waiting sender only. It does not signal when nobody is waiting.
- L13. The phone bar shows Home, Send, Alerts, Texts, and Files. Remote, Mirror, and Settings are under More.
- X5. An old pairing token is sealed into the new store. It is deleted from the old store only after the seal works.
- M22. Incoming files are written straight into Downloads. They are not copied out of cache first.
- X2. Android 8 and 9 add " (1)" instead of replacing a file that already has that name.
- X3. A pending download is deleted if the save fails.
- M16. Screen mirror uses the phone's real shape inside the quality box. Key frames include the decoder header.
- M18. The phone camera picture is turned upright. The front camera is mirrored.
- N16. The Mac lock command runs off the main thread.
- H14. Open an app asks the Mac to open a named app in Applications.
- C7g. The full-screen screen-share or camera question is used only when Android allows it.
- R3. The unused phone stop flag is gone.
- N13. Reset asks "Are you sure?" and deletes the away secrets.
- L14. A desktop Mac does not show a "No battery" line.
- M27. The first-run window explains the keychain prompt and the free certificate script.
- X4. History does not wipe itself on an upgrade. The schema is saved.
- V3. The emulator test taps the real Pair button.
- M12. The shared folder is scanned once. A file is hashed again only when its size or time changed.
- C7. The Mac can ask to see the screen or the camera even when the phone app is in the background.
- H1. Stopping the screen mirror waits for the drain thread before it releases the encoder.
- H2. Picture frames stay in a queue of 3. Extra non-key frames are dropped.
- H3. One write deadline thread serves every frame on a connection.
- H4. The Mac keeps at most 6 file chunks in flight and does not block incoming files on that send.
- H5. Music and Spotify scripts run off the main thread, and only while the phone's Remote page is open.
- H6. Picture frames decode off the Mac main thread. Text still updates the window.
- H7. The trackpad permission note shows once, then pointer moves wait quietly.
- H8. Notification mirroring changes only the notify and otp switches.
- H9. The Mac locks itself after the phone link has been gone for the delay. It never unlocks.
- H10. Locking sleeps the display and does not change Mac system settings.
- H11. The broken share extension is not shipped. Finder Services, Dock drop, and the drop zone remain.
- H12. A second phone is told to wait. It does not disconnect the phone that is already paired.
- H13. Each saved Mac keeps its own key. Switch to this saved Mac uses that key.
- H14. Phone when-this-then-that rules copy, alert, or ask the Mac to ring. Home Wi-Fi needs the network name.
- H15. A release checks the version, the tag, and the APK signature, and writes SHA256SUMS.
- H16 partly. First-run, Check for update, and Reset are in. Sparkle is not linked, so the update opens the release page.
- M1. After two misses the phone looks for the saved Mac on Wi-Fi.
- M2. Connect adds an address. It does not throw away the others.
- M3. A second waiting connection does not drop the first one.
- M4. Stop Mac ringing tells the Mac. The Mac plays a loud sound for 30 seconds.
- N1. The Mac app compiles again. Picture code sees the protocol. The listener does not unwrap itself twice. The send-window check does not trap the tests.
- N2. The emulator pair test waits for the pair screen, then taps Pair.
- N3. A sleeping relay still knows the phone or the Mac, and it still knows the room key.
- N4. The away relay closes after 10 minutes of silence. A drop says "Away link down" and both apps try again.
- N5. A Wi-Fi retry does not restart an away relay that is already up.
- N6. The phone keeps signing in on the away relay until the Mac answers, and stops if the Mac forgot it.
- N7. A late reply still goes out on the away relay when Wi-Fi is down.
- N12. The removed remote path says paired only after the Mac accepts the phone, and a drop clears it.
- N17. Each away-relay direction has its own rate limit, and old counts are dropped.
- X6. A file from the Mac is not opened by itself. An apk has no Open button. A link waits when the screen is off.
- V1. The away relay writes its idle clock at most once every 30 seconds.
- V2. The relay room tests run with the web checks. A wake-up uses a new socket and still forwards a frame.
- M10. Password-manager clipboard items are not sent or stored.
- X8. The phone reconnects after boot or an app update, and ignores other broadcasts.
- L10. The Mac signing script changes the default keychain only on CI.
- L12. The Android key-making script is deleted.
- X9. Java key files ending in .jks are ignored.
- W2. The away sign-in uses one saved retry, and the write runs on the send thread, not the main thread.
- N6. Away sign-in keeps going until the Mac answers. relay_ok and forgotten both stop it. A unit test covers phone-first, then Mac.
- W1. Open and Show in Downloads on a file notice start an activity. The old broadcast receiver is gone.
- X6. Tapping the file notice opens that file. An install file still has no Open button.
- L9. A link from the Mac waits for Open unless Always open links is on.
- W6. Install files (.apk, .apks, .xapk, .aab, and the Android package type) have no Open button.
- W7. Each file from the Mac gets its own notice, so a second file does not hide the first.
- W3. The away relay drops the room key when the last socket is closed, even without a closed flag.
- W4. Mac signing points codesign at the BridgeLink keychain and restores the old search list.
- L10. The home Mac default keychain stays alone. Signing points at the BridgeLink keychain instead.
- W5. The phone uses the away-relay send rule. It is not only a test.
- W8. The progress note no longer says v1.0.0 was released. The releases are v0.12.0 and v1.0.1.
- X7. Clipboard history is off until it is turned on. Clear history wipes it. Copies older than 24 hours are dropped. The file is sealed.
- N11. The Home Wi-Fi trigger is removed. It could not see the network name.
- N11b. Precise location is only for Android 11 and older, for leave-lock Bluetooth. Newer phones do not get it.
- L7. The accessibility service no longer asks for click and focus events. It keeps gestures and window content for mirror taps.
- L8. The Mac Bluetooth beacon starts only when leave-lock is on.
- H15. A release stops if the Android app signer does not match the saved public fingerprint.
- X10. A release waits until the checks for that same commit are green.
- X11. A hand-started release checks out the typed tag, and the release page points at that commit.
- X12. Every GitHub Action in the checks and the release is pinned to a full commit, with the tag beside it.
- X13. Only the publish job can write to the repository.
- L11. A paid Apple account staples the disk image, not the app. No paid account still skips that step.
- N15. The release writes appcast.xml with the real disk-image size and the date. There is still no Sparkle signature.
- X14. The Gradle download is checked against the official 8.11.1 checksum.
- C6. Partly. Every message type is in the round-trip test. The emulator still only pairs and sends one note.

## Battery
The idle service does not poll in a tight loop. A connected phone sends one small heartbeat every 20 seconds. Battery is sent only when the level or the charger changes. The 40 millisecond wait exists only while a file send is asking how many bytes the other side already has, and it stops after 800 milliseconds. Screen mirror and the camera run only while those screens are open. This environment has no Android emulator, so a batterystats number was not measured. Do not treat a guessed milliamp figure as a result.

## Audit fix 1.1.1
A1–A9, M1–M6, and W1–W6 are Fixed in code. The later 1.1.1 pass adds the pairing gate, the picture gate, the control flag, privacy defaults, share-as-file, photo scaling, history paths, and the CI auth check. D1–D4 keep the version at 1.1.1 (build 16). NOT TESTED on a device. The tag waits for a green android, mac, web, and emulator run on this commit. ProGuard rules and the pinned nitro build were left alone.
