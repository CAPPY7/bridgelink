# Speed

## 1.2.0

Every millisecond below is one printed `PERF` line from CI run [47061331782](https://github.com/CAPPY7/bridgelink/actions/runs/47061331782) on commit `3fdacc1e36c7b667ea64a2e6f38250443f99873b`. Each action was timed once. The number is that single sample, not an average. Nothing here is guessed.

The before column is the single sample already recorded below from run [46418512388](https://github.com/CAPPY7/bridgelink/actions/runs/46418512388) on `591f43a`. That run is not this window. A row passes the 20% check when the new sample is at most 1.2 times the before sample.

| action | before ms | after ms | 1.2 × before | within 20% |
|---|---|---|---|---|
| Open the main window | 142.8 | 315.5 | 171.4 | no |
| Switch to Home | 38.1 | 160.4 | 45.7 | no |
| Switch to Notifications | 34.6 | 126.9 | 41.5 | no |
| Switch to Messages | 25.6 | 70.9 | 30.7 | no |
| Switch to Files | 24.9 | 84.1 | 29.9 | no |
| Switch to Clipboard | 36.1 | 102.5 | 43.3 | no |
| Switch to Shared Folder | 23.2 | 78.3 | 27.8 | no |
| Switch to Mirror | 28.5 | 109.9 | 34.2 | no |
| Switch to Webcam | 23.1 | 73.1 | 27.7 | no |
| Switch to Photos | 21.9 | 209.6 | 26.3 | no |
| Switch to Devices | 76.3 | 166.3 | 91.6 | no |
| Switch to Settings | 68.0 | 169.4 | 81.6 | no |
| Add 1,000 messages | 12.5 | 14.6 | 15.0 | yes |
| Load 200 photo thumbnails | 9.5 | 12.2 | 11.4 | no |
| Heartbeat tick | 0.1 | 0.1 | 0.12 | yes |

The page rows build a new `DeskWindow` (`NavigationSplitView`) and lay it out. That is the same test as before (`Round17Tests.testPerfOpenMainWindow`, `Round17Tests.testPerfPageSwitches`). The limits in those tests were not raised. Android limits were not changed. Android lines from the same run, copied from `perf-android.txt` (each line is printed twice in that file; it is one sample):

```
PERF android.homeOpen 1344.9 ms
PERF android.fileReceive1MB 150.9 ms
PERF android.frameRoundTrip 1.5 ms
```

Mac lines, copied from `perf-mac.txt`:

```
PERF mac.heartbeatTick 0.1 ms
PERF mac.openWindow 315.5 ms
PERF mac.pageSwitch.Home 160.4 ms
PERF mac.pageSwitch.Notifications 126.9 ms
PERF mac.pageSwitch.Messages 70.9 ms
PERF mac.pageSwitch.Files 84.1 ms
PERF mac.pageSwitch.Clipboard 102.5 ms
PERF mac.pageSwitch.Shared Folder 78.3 ms
PERF mac.pageSwitch.Mirror 109.9 ms
PERF mac.pageSwitch.Webcam 73.1 ms
PERF mac.pageSwitch.Photos 209.6 ms
PERF mac.pageSwitch.Devices 166.3 ms
PERF mac.pageSwitch.Settings 169.4 ms
PERF mac.messages.1000 14.6 ms
PERF mac.photoThumbs.200 12.2 ms
```

## Earlier sample

Every millisecond below is one printed `PERF` line from CI run [46418512388](https://github.com/CAPPY7/bridgelink/actions/runs/46418512388) on commit `591f43a4ff9388e1eddcc639793c4ca9ec0c8a79`. Each action was timed once in that run. The number is that single sample, not an average of several runs. Nothing here is guessed.


Before this work (`174cbb3`): not measured. The timing tests call `PerfReport`, `PhotoThumbCache.decodeCount`, `LinkModel.photos` (`PhotoArea`), `TransferPace.advance`, and `LinkModel.heartbeatTick`. Those symbols are not in `174cbb3`, so the tests do not compile there. No Swift compiler was available on the machine that prepared the commit, so there is no compiler transcript, only `git grep` showing the symbols missing.

Runner: Mac rows are the GitHub `macos-15` job (`bash macos/build.sh`, which runs `swift test`). Android rows are the emulator job (`connectedDebugAndroidTest` on the API 34 emulator). Neither is a MacBook Air M5 or a physical phone.

Mac lines are copied from the `perf-results` artifact (`perf-mac.txt`). Android lines are copied from `perf-android.txt` in the `android-screenshots` artifact. Duplicate Android lines in that file are the same sample printed twice.

| action | file:line | median ms | runner | CI run |
|---|---|---|---|---|
| Open the main window | `DeskWindow` in `macos/Sources/BridgeLink/DeskWindow.swift:44`, timed by `Round17Tests.testPerfOpenMainWindow` | 142.8 | GitHub macOS runner, not M5 | https://github.com/CAPPY7/bridgelink/actions/runs/46418512388 |
| Switch to Home | `DeskPages.swift:21` | 38.1 | GitHub macOS runner, not M5 | https://github.com/CAPPY7/bridgelink/actions/runs/46418512388 |
| Switch to Notifications | `DeskPages.swift:31` | 34.6 | GitHub macOS runner, not M5 | https://github.com/CAPPY7/bridgelink/actions/runs/46418512388 |
| Switch to Messages | `DeskPages.swift:33` | 25.6 | GitHub macOS runner, not M5 | https://github.com/CAPPY7/bridgelink/actions/runs/46418512388 |
| Switch to Files | `DeskPages.swift:35` | 24.9 | GitHub macOS runner, not M5 | https://github.com/CAPPY7/bridgelink/actions/runs/46418512388 |
| Switch to Clipboard | `DeskPages.swift:39` | 36.1 | GitHub macOS runner, not M5 | https://github.com/CAPPY7/bridgelink/actions/runs/46418512388 |
| Switch to Shared Folder | `DeskPages.swift:41` | 23.2 | GitHub macOS runner, not M5 | https://github.com/CAPPY7/bridgelink/actions/runs/46418512388 |
| Switch to Mirror | `DeskPages.swift:43` | 28.5 | GitHub macOS runner, not M5 | https://github.com/CAPPY7/bridgelink/actions/runs/46418512388 |
| Switch to Webcam | `DeskPages.swift:45` | 23.1 | GitHub macOS runner, not M5 | https://github.com/CAPPY7/bridgelink/actions/runs/46418512388 |
| Switch to Photos | `DeskPages.swift:37` | 21.9 | GitHub macOS runner, not M5 | https://github.com/CAPPY7/bridgelink/actions/runs/46418512388 |
| Switch to Devices | `DeskPages.swift:47` | 76.3 | GitHub macOS runner, not M5 | https://github.com/CAPPY7/bridgelink/actions/runs/46418512388 |
| Switch to Settings | `DeskPages.swift:49` | 68.0 | GitHub macOS runner, not M5 | https://github.com/CAPPY7/bridgelink/actions/runs/46418512388 |
| Add 1,000 messages | `InboxBoard.accept` in `macos/Sources/BridgeLinkCore/InboxBoard.swift:29` | 12.5 | GitHub macOS runner, not M5 | https://github.com/CAPPY7/bridgelink/actions/runs/46418512388 |
| Load 200 photo thumbnails | `PhotoThumbCache.image` in `macos/Sources/BridgeLink/PhotoThumbCache.swift:15` | 9.5 | GitHub macOS runner, not M5 | https://github.com/CAPPY7/bridgelink/actions/runs/46418512388 |
| Heartbeat tick | `LinkModel.heartbeatTick` in `macos/Sources/BridgeLink/LinkListen.swift:174` | 0.1 | GitHub macOS runner, not M5 | https://github.com/CAPPY7/bridgelink/actions/runs/46418512388 |
| Open Home | `HomePage` in `android/app/src/main/java/app/bridgelink/android/ui/HomePage.kt:31`, timed by `PerfDeviceTest.homeOpen` | 940.7 | GitHub Android emulator | https://github.com/CAPPY7/bridgelink/actions/runs/46418512388 |
| Pairing frame round trip | `Frame.encode` in `android/app/src/main/java/app/bridgelink/android/protocol/Frame.java:21` | 0.5 | GitHub Android emulator | https://github.com/CAPPY7/bridgelink/actions/runs/46418512388 |
| Receive 1 MB | `FileBridge.begin` in `android/app/src/main/java/app/bridgelink/android/FileBridge.java:67` | 153.2 | GitHub Android emulator | https://github.com/CAPPY7/bridgelink/actions/runs/46418512388 |

Printed lines, in order:

```
PERF mac.heartbeatTick 0.1 ms
PERF mac.openWindow 142.8 ms
PERF mac.pageSwitch.Home 38.1 ms
PERF mac.pageSwitch.Notifications 34.6 ms
PERF mac.pageSwitch.Messages 25.6 ms
PERF mac.pageSwitch.Files 24.9 ms
PERF mac.pageSwitch.Clipboard 36.1 ms
PERF mac.pageSwitch.Shared Folder 23.2 ms
PERF mac.pageSwitch.Mirror 28.5 ms
PERF mac.pageSwitch.Webcam 23.1 ms
PERF mac.pageSwitch.Photos 21.9 ms
PERF mac.pageSwitch.Devices 76.3 ms
PERF mac.pageSwitch.Settings 68.0 ms
PERF mac.messages.1000 12.5 ms
PERF mac.photoThumbs.200 9.5 ms
PERF android.homeOpen 940.7 ms
PERF android.fileReceive1MB 153.2 ms
PERF android.frameRoundTrip 0.5 ms
```

## PF4

| Rule | Where |
|---|---|
| Empty states | Photos `PhotosPane.swift` uses `EmptyCopy.photos`. Messages `FivePages.swift` shows "No texts yet". Files, notifications, and clipboard have empty cards in `DeskPages.swift`. |
| Loading and error | `LoadStatus` in `LoadStatus.swift`. Photos `PhotosPane.swift` (`askPhotos` in `MacPhotos.swift`). Messages `FivePages.swift` (`askSms` in `MacModelFive.swift`). Files and notifications `DeskPages.swift` (`sendFile` in `App.swift`, `reloadNotes` in `LinkExtras.swift`). Phone: `LoadLine` in `Chrome.kt`, Home received `HomePage.kt` (`searchHistory` in `PhoneWork.kt`), Messages `HomePage.kt` (`refreshSms` in `FiveWork.kt`), Files `SendPage.kt`. |
| Tooltips | `ThemeButton` sets `.help` in `Theme.swift`. Sidebar rows use `.help` in `DeskWindow.swift`. Empty-state icons use `.help` / content description in `Chrome.swift` and `Chrome.kt`. Photo check uses `.help("Selected")` in `PhotosPane.swift`. The sidebar mark next to the word BridgeLink is not a button. |
| Shortcuts | `DeskWindow.swift` maps ⌘1–⌘9, ⌘F (sets `searchFocus`, and the note, inbox, and clipboard fields focus), and ⌘Return. |
| Esc | Menu-bar panel closes on Esc (`StatusBar.swift`). Reset confirmation uses the system Cancel button. |
| Spacing | Existing `Theme` tokens. The transfer bar uses `ProgressView` tinted with `Theme.accent`. |
| Transfer progress | Mac Home and Files (`DeskPages.swift`) show percent, speed, size, time left, and Cancel from `TransferPace.advance` (`MacFiles.swift`). Phone Send and Files (`SendPage.kt`) show `transferDetail` from `TransferMath` (`LinkDesk.java`). |
| Busy state | `ThemeButton` dims when `dimmed` is set. |
| Screenshots | CI `design-compare.py` passed on run 46418512388. It does not fail on a pixel difference. The generated PNGs in the `mac-screenshots` artifact are not byte-identical to `docs/screenshots`. They were not committed. See the changelog. |
