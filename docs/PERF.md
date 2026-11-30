# Speed

Numbers in the median column are copied from CI lines that start with `PERF`. None are guessed. A blank run link means that docs commit has not copied the log yet.

Before this commit (`174cbb3`): not measured. The timing tests call `PerfReport`, `PhotoThumbCache.decodeCount`, `LinkModel.photos`, and `TransferPace.advance`, which do not exist on that commit, so the tests do not compile there.

Runner: the Mac rows come from the GitHub `macos-15` job (`bash macos/build.sh`, which runs `swift test`). The Android rows come from the emulator job (`connectedDebugAndroidTest`). Neither is a MacBook Air M5 or a physical phone.

| action | file:line | median ms | runner | CI run |
|---|---|---|---|---|
| Open the main window | `DeskWindow` via `Round17Tests.testPerfOpenMainWindow` | not measured | GitHub macOS runner, not M5 | |
| Switch each sidebar page | `DeskWindow` via `Round17Tests.testPerfPageSwitches` | not measured | GitHub macOS runner, not M5 | |
| Add 1,000 messages | `InboxBoard.accept` in `macos/Sources/BridgeLinkCore/InboxBoard.swift` | not measured | GitHub macOS runner, not M5 | |
| Load 200 photo thumbnails | `PhotoThumbCache.image` in `macos/Sources/BridgeLink/PhotoThumbCache.swift` | not measured | GitHub macOS runner, not M5 | |
| Heartbeat tick | `LinkModel.heartbeatTick` in `macos/Sources/BridgeLink/LinkListen.swift` | not measured | GitHub macOS runner, not M5 | |
| Open Home | `MainActivity` via `PerfDeviceTest.homeOpen` | not measured | GitHub Android emulator | |
| Pairing frame round trip | `Frame.encode` in `android/app/src/main/java/app/bridgelink/android/protocol/Frame.java` | not measured | GitHub Android emulator | |
| Receive 1 MB | `FileBridge.begin/chunk/finish` in `android/app/src/main/java/app/bridgelink/android/FileBridge.java` | not measured | GitHub Android emulator | |

## PF4

| Rule | Where |
|---|---|
| Empty states | Photos `PhotosPane.swift` uses `EmptyCopy.photos`. Messages `FivePages.swift` shows "No texts yet". Files, notifications, and clipboard have empty cards in `DeskPages.swift`. |
| Loading and error | `LoadStatus` in `LoadStatus.swift`. Photos `PhotosPane.swift` (`askPhotos` in `MacPhotos.swift`). Messages `FivePages.swift` (`askSms` in `MacModelFive.swift`). Files and notifications `DeskPages.swift` (`sendFile` in `App.swift`, `reloadNotes` in `LinkExtras.swift`). Phone: `LoadLine` in `Chrome.kt`, Home received `HomePage.kt` (`searchHistory` in `PhoneWork.kt`), Messages `HomePage.kt` (`refreshSms` in `FiveWork.kt`), Files `SendPage.kt`. |
| Tooltips | `ThemeButton` sets `.help` in `Theme.swift`. Sidebar rows use `.help` in `DeskWindow.swift`. Empty-state icons use `.help` / content description in `Chrome.swift` and `Chrome.kt`. Photo check uses `.help("Selected")` in `PhotosPane.swift`. Notification small icons are status-bar glyphs, not buttons. |
| Shortcuts | `DeskWindow.swift` maps ⌘1–⌘9, ⌘F (sets `searchFocus`, and the note, inbox, and clipboard fields focus), and ⌘Return. |
| Esc | Menu-bar panel closes on Esc (`StatusBar.swift`). Reset confirmation uses the system Cancel button. |
| Spacing | Existing `Theme` tokens. The transfer bar uses `ProgressView` tinted with `Theme.accent`. |
| Transfer progress | Mac Home and Files (`DeskPages.swift`) show percent, speed, size, time left, and Cancel from `TransferPace.advance` (`MacFiles.swift`). Phone Send and Files (`SendPage.kt`) show `transferDetail` from `TransferMath` (`LinkDesk.java`). |
| Busy state | `ThemeButton` dims when `dimmed` is set. |
