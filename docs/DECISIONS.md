# Decisions

The current rules are the developer notes. If an older paragraph below disagrees with those notes, the notes win.

The phone link is split so the socket file stays under 900 lines. LinkService is still the name the rest of the app uses. LinkCore owns the connection. LinkDesk owns clipboard, alerts, files, ringing, and battery. LinkInbox owns incoming messages. The behavior is unchanged. NOT TESTED on a device.

The unified inbox is removed. Notifications, texts, and received files are not copied into one list. The Mac deletes a saved inbox file the next time it opens. NOT TESTED on a device.

The away relay was removed. The phone and the Mac link only on the same Wi-Fi. An old relay message is ignored and is never sent. Saved relay settings are deleted on the next open. NOT TESTED on a device.

Automations are removed. Old auto, auto_rules, and open_app messages are ignored and never sent. The saved autoRules setting is deleted once on launch. The Mac design pictures still draw an Automations row and an Away from home card. Both stay out. BridgeLink does not add that code back. NOT TESTED on a device.

The Mac main window is always dark. The menu-bar panel and the setup sheet follow the system appearance, and they use the same blue accent. The type is the system font. No font file is bundled.

A switch is a pill with a light knob, so On and Off are not told by color alone. The slider and the checkbox use the same blue accent.

The microphone read and the release share one lock. Stop sets the mic off, takes that lock, then stops and releases the recorder. A read cannot run after release. NOT TESTED on a device.

Leave-lock stays off until you tap it. A lock setup message from the other side updates the distance and the wait only. It does not turn the feature on. NOT TESTED on a device.

The Mac app is sideloaded. There is no paid Apple Developer account. A self-signed certificate keeps the same signature across updates when the Mac signing secrets are set. Permissions can still be forgotten if a build is ad-hoc signed. The menu window explains the first open.

A pairing link never connects by itself. A different Mac key drops the active token before any hello, and each Mac's token is sealed under its own fingerprint.

Received files are not opened by themselves. A scan PDF or JPG still opens when Open scans automatically is on, because that is the scan the user just made. Other files get a notification with Open and Show in Finder. macOS quarantine is set so a script still asks before it runs.

The away relay uses Cloudflare's free Durable Object database. The relay can check the join ticket. It cannot read the frames, because each direction has its own key.

The Mac tests must not call a semaphore just to see that the send window is full. That call traps on the current Mac runner. A lock is enough for the check. A real 7th chunk still waits.

The pair question stays on the phone screen. The emulator test reads that screen and taps Pair. A link still does not connect by itself.

The away relay writes its idle clock at most once every 30 seconds, so a busy room does not rewrite storage on every frame. A room still closes after 10 minutes with no frames.

The relay room tests run with the web checks. A wake-up is a new socket that only has the saved note. It must still forward a frame.

Password-manager clips are never synced or stored. On Android 13 and newer that is the sensitive clip flag. On the Mac that is the concealed and transient pasteboard types.

The phone starts the link after a boot or an app update only. Other broadcasts are ignored.

The Mac signing script changes the default keychain only when CI is true. A home computer keeps its own default keychain. codesign is pointed at the BridgeLink keychain with --keychain, that keychain is added to the search list for the sign, and the old search list is put back after.

The Android key-making script is deleted. A new key would not match the existing signing secrets. Do not add the script back.

Java key files ending in .jks are ignored, the same as .keystore files. Do not commit a signing key.

The away sign-in retry is one saved wait. A new wait replaces that same wait. The sign-in bytes are written on the send thread, never on the main thread.

Clipboard history is off until the user turns it on. On the Mac that is its own switch, and it stays off when the setting is missing. Clear history deletes it. Copies older than 24 hours are dropped. On the phone the file is sealed with the same keystore key as the pairing token. On the Mac it is sealed with a keychain key. If that key cannot be used, the copies stay in memory and are not written as plain text.

Home Wi-Fi automations are removed. Android 10 and newer do not tell an app the Wi-Fi name unless it asks for location, and this app does not use location for that. Old Home Wi-Fi rules are ignored.

Precise location stays only through Android 11. Leave-lock Bluetooth on those phones needs it. Android 12 and newer use the Bluetooth scan permission and do not get location.

The Mac Bluetooth beacon runs only while leave-lock is on. Turning leave-lock off stops the beacon.

The Android release signer is checked against the public fingerprint in android/release-cert.sha256. That line is not a secret. A different signer stops the release.

Check for update downloads the disk image to a temporary file, hashes it in chunks, and shows it in Finder. The check is the file hash only. There is no paid signature, and the disk image is not opened by itself.

The web demo still includes the template extensions script and the template sign-in code. BridgeLink does not use them.

Switching to a saved Mac uses that Mac's own token. The handshake does not change the token while it is running. A certificate that is not a saved Mac does not erase the saved token. Forget removes that one Mac from the token book and leaves the others.

The screen, the camera, and the mic each keep at most 3 whole frames. A full lane drops the next whole frame, not one 24 KB piece of it. Only the screen asks for a new key frame.

Looking for the Mac on Wi-Fi releases the multicast lock when the search stops or fails. The next search can start. The saved Mac is not forgotten.

A shared-folder piece is decoded, written, and checked off the Mac main thread, one piece at a time. The status line is still shown on the main thread.

Activity history is saved on one background thread. The phone screen updates after that write. The database does not allow a query on the main thread.

A file send shows "Sending — N%" at most once a second. The finished line, 100%, is always shown.

Seek uses milliseconds into the song. Volume is still 0 to 100. A seek time is not treated as a volume.

Each phone notification keeps its own Mac banner, named by the phone's key. Dismissing it on the phone removes that banner. Reply is on the banner when the phone says a reply is possible. The in-app reply box still answers the newest one.

A notification is sent again only when its title or text changes. A progress bar is sent the first time, then skipped until the text changes without a progress bar.

Mac Focus is not sent to the phone on a free sideload. The app asks, then says a paid Apple account is required for that direction. Phone Do Not Disturb still quiets Mac banners. That direction does not need Mac Focus.

A shared-folder name that starts with a dot is refused. That keeps .seen and other hidden files out of the folder.

Android 10 and newer share the clipboard only with the app that is on screen. Send clipboard, the Quick Settings tile, and the notification button each open a short screen, read the clipboard there, and send that text. They do not read it from the background.

A drag holds the mouse button down until a move that is not a drag. It does not click on every tiny move.

The disk image is mounted in view while it is built, so the icon layout can be applied. It is still a free sideload.

Switching to a saved Mac adds that Mac's address to the list. The other addresses stay.

If the phone refuses a ring-volume change, the ring still starts. The volume is put back the same way when the ring stops.

The send pages do not offer a folder. They send files. A folder zip is not added, because a half-finished zip could send the wrong files.

The same code is sent once. A different code is sent right away. The same code can be sent again after a minute.

Mirror taps use the real screen size, including the system bars. Android 11 and newer use the current window. Older phones use the real display size.

The clipboard tile and the notification button read the clipboard only after the short screen is in front. The read happens once. An empty clipboard shows a short note and does not send. Send clipboard on the phone uses that same read, so a sensitive clipboard is skipped there too.

A drag holds the Mac mouse button until the phone says the finger lifted. A tap, a right-click, or a dropped link lets it up first. If an older phone never says the drag ended, the button is let up after 3 seconds. drag_end is a pointer message, not a tap on the phone screen, so it is not a mirror-control kind.

A hand-started release uses the commit of the typed tag. It waits up to 60 minutes for the checks of that commit. If the tag does not exist, it stops before building.

A shared path is accepted only when it is the folder itself or starts with that folder plus a separator. The real path, after symlinks, must stay inside the same folder.

Open scans automatically is off when the setting has never been saved. A file opens by itself only when that switch is on and the phone marked the file as a scan. An old phone that does not send the mark does not auto-open.

A Mac folder worker waits at most 30 seconds for a send slot. After that it gives up, so one stuck send cannot hang the worker.

The pkcs12 password is passed as the environment value BL_P12PASS. It is not put on the openssl command line.

A release tag is read from the environment and must match v plus three numbers. The workflow does not paste the tag into the shell script.

The web build does not migrate the database. That stays a separate command.

File sharing lists only Download, diagnostics, clips, outgoing, and share. It does not list the whole tree.

Developer ID signing uses a timestamp. A local self-signed build still uses no timestamp, because there is no paid Apple account.

The Mac sends a folder as a zip. Its window says so. The phone does not send a folder, and its page does not claim that it does.

The one-minute code check and the away sign-in flags take one lock, so two threads cannot send the same code or restart a stopped sign-in.

Alert notices use 100 to 189. File notices start at 200. The two never share a number.













Open and Show in Downloads start the real view screen. They are not broadcasts. Android 12 and newer blocks a broadcast that then opens a screen.



A sleeping relay keeps the role on the socket and the room key in storage. Nothing important is only in memory. The free Cloudflare plan already supports that.

A quiet away relay closes after 10 minutes without a frame, not because the connection is old. A drop shows "Away link down" and rejoins with the same wait used for Wi-Fi. A relay that never came up does not loop by itself.

A Wi-Fi retry leaves a working away relay alone. Starting the relay again while it is up does nothing.

The phone repeats the away sign-in every 2 seconds until the Mac answers relay_ok. A ping from the Mac means it just joined, so the phone signs in again. Forgotten stops the away link and does not delete the Wi-Fi key.

A late reply uses the away relay when Wi-Fi is down, or when that reply belongs to a relay message. The phone uses the same rule as the Mac. It is not sent to a fake local socket.

Away from home says paired only after the Mac checks the phone. Until then the phone says it is still connecting. A drop clears that.

The free relay counts phone-to-Mac and Mac-to-phone separately, 200 messages a second each. Counts older than a few seconds are dropped so the map does not grow.

A file from the Mac is never opened by itself. The notice has Open and Show in Downloads. Install files have no Open button: .apk, .apks, .xapk, .aab, and the Android package type. A link waits for Open unless Always open links is on. The screen being on is not enough.

## v0.7.0 link threads and signing

Socket work no longer shares one thread with the read loop, and close does not hold the write lock. A 20 second write deadline closes a socket the other side stopped reading. Background callers that are not allowed to start a foreground service queue the message and show "Open BridgeLink to reconnect".

Link errors use a kind. Fatal kinds do not retry. The wording of an exception is not the rule.

Notification text crosses the link only so the Mac can show it when asked. The Mac shows the full text only if the screen is unlocked and Show notification text is on. The activity list stores "Notification from the phone" and never the text.

The Mac app is sideloaded with one self-signed certificate when CI has the Mac signing secrets. There is no Apple Developer ID. Each ad-hoc build can drop Accessibility, Screen Recording, and Bluetooth. The menu window tells the owner how to open the app the first time.

Clipboard history, leave-lock, rate limit, and replay classes were deleted in 0.7.0 because nothing in the apps called them. Clipboard history and leave-lock are wired in again. The Mac still never unlocks itself.

## v0.4.0 pairing proof

The first hello sends `proof` only when the QR link already contained the certificate fingerprint and the live certificate matches it. A typed address does not send a PIN proof. Both screens show a 6-digit match code from the certificate the phone saw. The user confirms on both. A relay sees a different code and is not given a token. This replaced the v0.3.0 hello, so 0.3.0 and 0.4.0 cannot pair. The Mac stores SHA-256 hashes of device tokens. The PIN on the Mac refreshes itself after 120 seconds.

Android reconnect is a small state machine: fatal errors do not retry. Forget on the phone sends a `forget` message, then drops the token. The screen is Kotlin and Jetpack Compose. LinkService and the protocol stay Java.

The phone seals the pairing token with AES-256-GCM. The key is created in the Android Keystore and is not exported. The cipher generates the IV. A caller-supplied IV is rejected by the keystore, and that failure used to drop the token while the screen still said paired. If the keystore cannot be opened, or the seal does not read back, the token is not written to a file and the screen says so. `androidx.security:security-crypto` is no longer a dependency. Host, port, and certificate fingerprint are not the token; they stay in a private preferences file so the phone can still show the saved Mac.

The Mac identity is still created with openssl because Swift has no small X.509 writer here. The certificate lasts 10 years. A new identity uses a random PKCS#12 password stored in the keychain, not a password in the source. Identities created by 0.3.0 still open with the old fixed password. After the first import the identity is labeled and later launches load that label, so the keychain does not gain another copy. A unit test checks that loading twice keeps the same fingerprint and the same identity count.

The in-app QR scanner uses Google’s code scanner (Play services). It does not add a CAMERA permission. Phones without Play services can still paste the link or use the camera app, which opens `bridgelink://`. Opening that link connects at once. The fingerprint is committed to preferences before the service starts, because an unflushed write would make the phone treat a QR pair as a match-code pair.

The read loop owns the single network thread. Forget and match-code confirm run on their own threads so they can close that socket. CI installs a release APK on an API 34 emulator, then runs `PairingEmulatorTest`: QR pair, one note, forget (the token is gone), then a second pair by match code. That job is required. It is not a substitute for a test on a real phone.

SetTextI18n and UnusedAttribute stay disabled. Status lines are built in Java. HardcodedText and ContentDescription are on.

## v0.6.0 files and links

A dropped transfer keeps the same file id. The receiver answers `file_have` with the bytes already stored, and the sender continues from there. The menu-bar icon is an AppKit status item so it can accept a file drop. Command-Shift-D opens that panel. Flash during Find is off unless the ring message asks for it, because the camera permission is separate.

The share sheet copies a shared file into the app cache first, because the temporary URI grant ends when the share activity closes. The Quick Settings tile only opens the app. It does not read the clipboard in the background.

## v0.3.0 is the native foundation, not the full desk

The product is the Android app and the Mac menu-bar app. The page under `src/` is a labeled simulation for the browser preview. Its feature table is not the status of the installable apps. The README table is.

## Phone screen is Compose. The link stays Java.

The phone screen is Kotlin and Jetpack Compose with Material 3. On Android 12 and newer it uses the system colors. LinkService, pairing, and the protocol stay Java so the socket code is not rewritten in the same pass as the screen. The Mac app is a menu-bar panel plus a sidebar window.

## TLS is server authentication plus a pin, not mutual TLS

The Mac certificate is made with the system `openssl` and stored as a PKCS#12 blob in the login keychain. Swift's certificate package kept its DER helper internal, so the app does not depend on it. The phone pins the SHA-256 of that certificate. The phone does not present its own certificate in 0.3.0. A changed Mac key fails the handshake with a visible error. Forget, then pair again, to trust a new key.

## Pairing

The Mac shows a real QR (Core Image) whose text is `bridgelink://pair?v=1&host&port&fp&pin`. The phone can scan that QR in the app, paste the link, or open it from the camera app. It can also discover `_bridgelink._tcp` and type the PIN. The PIN is single-use, lasts 2 minutes, locks for 60 seconds after 5 failures, and is not saved on the phone. After pairing, a random token is saved. An unauthenticated connection does not replace the paired phone.

## Secrets on the phone

The token is sealed with a Keystore AES-GCM key. The fingerprint and the list of Mac names are not the token. If the keystore fails, the app refuses to store the token and shows a warning. The PIN is not stored.

## History

The phone and the Mac keep a short in-memory log. There is no Room or SQLite history yet. That is why clipboard history and the unified inbox are "Not started".

That sentence is the 0.3.0 note. The phone now keeps transfer history in Room, schema version 2. Opening or sending a history row again uses the file path stored in that row. A missing file says it is no longer on the phone.

## What 0.3.0 does not do

No file transfer, notification mirroring, SMS, screen mirror, webcam, shared folder, relay, or FCM. Those stay "Not started" until the code exists. The Mac app is ad-hoc signed. Hardened runtime is not enabled: there is no Developer ID, and the keychain identity is more reliable without it. Release APKs are signed with a stable key only after the four GitHub secrets exist. Otherwise the release is clearly named `BridgeLink-android-debug.apk`.

## Web demo stays

The preview host requires the existing web shell, including its auth provider and platform branding. The public CI job typechecks that shell and runs the demo protocol test. It does not run the sandbox skill tests, because those read files that are not part of this repository.

## Not attempted

iMessage, FaceTime, AirDrop, Handoff, unlocking the Mac, silent system setting changes, running Android apps on the Mac, and phone-call audio.

Mirror taps measure the screen from the accessibility service. On Android 11 and newer that is the maximum window. Older phones still use the real display size.

Picture lanes remember the key-frame flag from the first piece only. Later pieces cannot turn a normal frame into a key frame. The screen, camera, and mic each get a turn, so the mic is not stuck behind the screen.

Shared-folder scan, send, write, and delete on the Mac all use one queue. A paused or off folder is checked on that queue, so a late piece cannot bring a file back. Status text still updates on the main thread.

The phone does not read or send the Wi-Fi name. Home Wi-Fi automations cannot see that name on current Android. The Mac still accepts an old wifi message and does nothing, so an old phone does not break.

Old phone settings such as the Mac address are copied once. If the keystore cannot seal the token, later starts do not copy those settings again. The token stays in the old store until sealing works.

The phone camera turns the picture once, in the raw pixels, before making a JPEG. The angle uses the camera sensor and how the phone is held. The front camera is mirrored.

Turning the phone restarts the screen encoder at the new size and asks for a key frame. The screen share permission stays. The listener is removed when sharing stops.

The Mac mouse button goes up only when the drag helper says so. That covers a lifted finger, a tap, a right-click, a dropped link, and 3 seconds of silence.

The Mac folder queue does not read the window's folder switches. It reads a locked copy that the window updates when those switches change.

The Mac shared-folder check hashes files on the folder queue, not the main thread. The window is updated only after that work finishes.

Mac signing sets the cleanup before it creates the temporary keychain. A failed import still deletes the certificate file and that keychain. The old keychain list is put back only after it was saved. The password is never printed.

The update file in the repo root was a leftover with size 0. Check for update reads the copy on the GitHub release, and the release script writes a new one. The leftover file is deleted. The bug list does not keep blank lines at the end.

A Mac file send wakes the next chunk only when a sender is already waiting. An empty wake is skipped, so a signal cannot pile up.

The phone bar shows five pages plus More. More holds Remote, Mirror, and Settings, so the bar does not scroll sideways.

An old pairing token is sealed with the Android keystore key before it is removed. If the seal fails, the old token stays where it was so the upgrade can try again.

Incoming files are written straight into Downloads/BridgeLink. Android 10 and newer use a pending Downloads item. Android 8 and 9 write into the app downloads folder and add " (1)" when the name is taken. A failed save deletes that pending item.

Screen mirror keeps the phone's shape. A tall phone is not forced into 1280 by 720. The long side still stays inside the chosen quality. On Android 10 and newer each key frame starts with the decoder header. The shape is measured when sharing starts.

The phone camera is turned using the sensor direction. A front camera is also mirrored, so it looks like a normal selfie.

The Mac lock command runs on a background task. The window updates after it finishes. The media buttons were already off the main thread.

Open an app sends the name to the Mac. The Mac opens it only from the Applications folder, and only if the name has no slash or dots that climb out. An old Mac that does not know this message shows it as unsupported.

The screen-share and camera question can cover the screen only when Android says full-screen alerts are allowed. Otherwise it stays a normal notification you can tap. The unused stop flag was removed because nothing read it.

Reset asks "Are you sure?" before it clears the Mac. It also deletes every away secret for this app. A desktop Mac hides the battery line instead of saying "No battery". The first-run window says the keychain prompt is normal for a free sideload and points at scripts/make-mac-cert.sh. That script is not run from here.

History stays on schema version 1. The upgrade path no longer deletes the table. The emulator test taps the Pair button on screen instead of a hidden method.

The shared folder is listed once per check. If a file's size and time match the last list, the old hash is kept. Otherwise the file is hashed in pieces, not loaded whole.

A Downloads save uses the name Android stored, which can be "name (1)" when the first name is taken. A resume continues only when the bytes already in that file match what the sender has sent. Otherwise the file starts again, and a fresh file is opened with "wt" so Android 10 truncates it.

The message-type check is only partly done. Every type is built and read back in a unit test. The emulator still only pairs and sends one note, so that line stays partly.

The shared folder is watched with one 60 second wait on each side. A new change restarts that wait. The watch stops when the link drops, the folder is paused, or the app quits. Hidden files such as the folder list do not start another wait.

The phone shared folder stays in the app's own Documents/BridgeLink Shared folder until you pick one. Android 10 and newer cannot list the public Documents folder without that pick, and BridgeLink does not ask for broad storage access. The picked folder is remembered and kept after a restart.

A shared file over 32 MB uses the normal file messages and is saved in the shared folder. The same sha256 check used for other files decides if it is kept. Files of 32 MB or less still use the old shared-folder pieces, so an older app can still receive them.

Check for update downloads the Mac disk image and the checksum file into Downloads, off the main thread. It opens the disk image only when the hash matches. There is no Sparkle signature and no paid update service. The checksum compares the file name, so a sums line may include a folder. The download is named BridgeLink-version.dmg. BridgeLink does not delete a file it did not write.

The newest Compose BOM in November 2026 is 2026.11.01. It needs Kotlin 2.2, compileSdk 37.1, and Android Gradle Plugin 9. BOM 2026.06.01 was tried and lint crashed on this Kotlin 2.0.21 toolchain, so Compose stays on 2024.12.01 and activity-compose stays on 1.9.3. Room is 2.8.5. core and core-ktx are 1.16.0. Room 3 is a different library and is not used.

The demo page does not read the database, multiplayer, or app-data connectors. The app shell still mounts the auth provider, and the preview bridge still names an app-data type, so those files stay. The web test script lists only test files that exist.

The default shared folder on Android 10 and newer stays the app's own Documents/BridgeLink Shared until you pick a folder. Looking up that folder does not insert a Documents row every time. The row is added once.

After the removals, no string, icon, or permission belonged only to the away path, the combined list, or the rules. Phone state stays, because two SIMs and call alerts use it. The Mac Apple events entitlement stays, because media scripts use it. NOT TESTED on a device.

Call alerts are off until you turn them on. The caller name comes from the call notification. There is no call log permission and no contacts permission. Decline tries that notification's own button first. Ending the call is asked only when you turn the feature on. NOT TESTED on a device.

Transfer history adds columns on the existing table. Old rows stay and are treated as text. The search escapes percent signs. Secrets are not stored. Work stays on the history thread. NOT TESTED on a device.

Phone photos are off until you turn them on. The phone answers a request. It does not scan in the background. Android 14 can show only the photos you picked. Full photos use the same file check as other files. NOT TESTED on a device.

Screen mirror uses about 0.1 bit per pixel per frame, from 1 to 8 Mbps. Medium is 24 frames a second. High is 30. Low is 15. The encoder repeats a still picture. The Mac pane follows the picture shape. NOT TESTED on a device.

Phone status is a menu-bar panel, not a widget. A WidgetKit extension needs an App Group and a paid team id. A free sideload does not get that, so no widget was added. Signal bars are sent only when they change, on the battery heartbeat. NOT TESTED on a device.

Pause phone notifications follows the phone's reply. If Do Not Disturb access is missing, the phone shows one sentence and a Settings button. The Mac does not pretend the switch worked. This is separate from quieting Mac banners while the phone is in Do Not Disturb. NOT TESTED on a device.

Text from a photo uses Google ML Kit text recognition with the bundled Latin model, not a Play services download. The library is free and is not Apache-2.0. It is under the ML Kit terms: https://developers.google.com/mlkit/terms . The recognizer archive is about 1.4 MB and the bundled model archive is about 18 MB before packaging. An APK size difference was not measured here, because this environment did not keep the previous APK. Recognition runs off the main thread. The photo picker needs no storage permission. NOT TESTED on a device.

Finder Send to phone accepts files and text. Services are refreshed when the app opens. The steps are the same on macOS 13, 14, and 15. The app must be in Applications. NOT TESTED on a device.

