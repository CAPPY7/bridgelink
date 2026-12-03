# Speed

## 1.2.3

Commit `e8c5dc7a85a5cef697fae4231d8f61c2ecc5bff1`. The before column is the 9760007 median, the same before column as 1.2.2. It is not the 1.2.2 median. Heartbeat's 9760007 median is under 5 ms, so its limit stays 2 ms, not 1.2 times that median. A median is the middle of the three printed numbers after sorting. Nothing here is guessed.

The three samples are mac jobs on run [47176068697](https://github.com/CAPPY7/bridgelink/actions/runs/47176068697), taken one at a time. A cancelled queue and one SIGSEGV rerun are not samples.

- [job 144512827373](https://github.com/CAPPY7/bridgelink/actions/runs/47176068697/job/144512827373)
- [job 144520401126](https://github.com/CAPPY7/bridgelink/actions/runs/47176068697/job/144520401126)
- [job 144523210331](https://github.com/CAPPY7/bridgelink/actions/runs/47176068697/job/144523210331)

| row | 9760007 median | samples | 1.2.3 median | 1.2 × 9760007 median | within 20% |
|---|---|---|---|---|---|
| Heartbeat tick | 0.1 | 0.2, 0.1, 0.2 | 0.2 | 2 ms absolute | yes |
| Open the main window | 364.4 | 347.6, 334.4, 395.5 | 347.6 | 437.28 | yes |
| Switch to Home | 103.0 | 64.1, 76.9, 139.7 | 76.9 | 123.60 | yes |
| Switch to Notifications | 77.9 | 64.2, 59.7, 87.5 | 64.2 | 93.48 | yes |
| Switch to Messages | 45.8 | 33.1, 48.7, 61.9 | 48.7 | 54.96 | yes |
| Switch to Files | 65.6 | 36.9, 38.2, 45.1 | 38.2 | 78.72 | yes |
| Switch to Clipboard | 81.1 | 66.7, 54.9, 95.1 | 66.7 | 97.32 | yes |
| Switch to Shared Folder | 62.3 | 31.1, 41.3, 57.1 | 41.3 | 74.76 | yes |
| Switch to Mirror | 84.4 | 65.9, 55.1, 95.8 | 65.9 | 101.28 | yes |
| Switch to Webcam | 60.9 | 41.2, 48.2, 136.7 | 48.2 | 73.08 | yes |
| Switch to Photos | 40.6 | 26.5, 36.0, 136.8 | 36.0 | 48.72 | yes |
| Switch to Devices | 208.1 | 202.6, 143.0, 399.5 | 202.6 | 249.72 | yes |
| Switch to Settings | 160.2 | 144.6, 109.4, 226.4 | 144.6 | 192.24 | yes |
| Add 1,000 messages | 20.1 | 13.3, 14.4, 17.4 | 14.4 | 24.12 | yes |
| Load 200 photo thumbnails | 16.1 | 11.1, 12.2, 14.8 | 12.2 | 19.32 | yes |
| Sidebar alone | not measured | 84.0, 32.1, 14.5 | 32.1 | n/a, limit 8000 | yes |
| Home page without the split | not measured | 61.3, 87.2, 76.0 | 76.0 | n/a, limit 8000 | yes |
| Colour tokens, 10,000 reads | not measured | 6.0, 1.9, 4.2 | 4.2 | n/a, limit 8000 | yes |

Android lines from the emulator job [144502136950](https://github.com/CAPPY7/bridgelink/actions/runs/47176068697/job/144502136950) on the same run (`perf-android.txt`; each line is printed twice; it is one sample). The 1.2.2 emulator artifact on run [47125650986](https://github.com/CAPPY7/bridgelink/actions/runs/47125650986) printed homeOpen 1100.9, fileReceive1MB 123.8, frameRoundTrip 0.5. 1.2 times those are 1321.08, 148.56, and 0.6.

```
PERF android.homeOpen 1087.4 ms
PERF android.fileReceive1MB 75.3 ms
PERF android.frameRoundTrip 0.4 ms
```

All three are under 1.2 times the 1.2.2 artifact. The test limits in `PerfDeviceTest` were not changed (home 12000, round trip 2000, file 15000).

Contrast printed by the tests on this run: Android `CONTRAST onPrimary 6.337494605814574`, `CONTRAST lowestText 5.4771443144944305`, `CONTRAST lowestIcon 9.138670643638106` (android job [144502136121](https://github.com/CAPPY7/bridgelink/actions/runs/47176068697/job/144502136121)). Mac `CONTRAST mac lowestText 5.4771443144944305`, `CONTRAST mac lowestIcon 9.138670643638106`.

Not tested on a real device.

## 1.2.2

Commit `b1988a1b4e9de51c6148de85fe75b55b6018b434`. The before column is the 9760007 median of three, the same before column as the 1.2.1 table. It is not the 1.2.1 median. Heartbeat's 9760007 median is under 5 ms, so its limit stays 2 ms, not 1.2 times that median. A median is the middle of the three printed numbers after sorting. Nothing here is guessed.

The three samples are mac jobs on run [47122668287](https://github.com/CAPPY7/bridgelink/actions/runs/47122668287), taken one at a time:

- [job 144310526078](https://github.com/CAPPY7/bridgelink/actions/runs/47122668287/job/144310526078) (the push)
- [job 144314585863](https://github.com/CAPPY7/bridgelink/actions/runs/47122668287/job/144314585863)
- [job 144318622460](https://github.com/CAPPY7/bridgelink/actions/runs/47122668287/job/144318622460)

| row | 9760007 median | samples | 1.2.2 median | 1.2 × 9760007 median | within 20% |
|---|---|---|---|---|---|
| Heartbeat tick | 0.1 | 0.0, 0.3, 0.1 | 0.1 | 2 ms absolute | yes |
| Open the main window | 364.4 | 200.4, 693.3, 291.1 | 291.1 | 437.28 | yes |
| Switch to Home | 103.0 | 56.2, 133.2, 86.3 | 86.3 | 123.60 | yes |
| Switch to Notifications | 77.9 | 44.8, 132.1, 80.3 | 80.3 | 93.48 | yes |
| Switch to Messages | 45.8 | 28.7, 60.7, 32.3 | 32.3 | 54.96 | yes |
| Switch to Files | 65.6 | 27.5, 43.3, 30.3 | 30.3 | 78.72 | yes |
| Switch to Clipboard | 81.1 | 44.3, 60.7, 47.5 | 47.5 | 97.32 | yes |
| Switch to Shared Folder | 62.3 | 25.5, 57.8, 31.1 | 31.1 | 74.76 | yes |
| Switch to Mirror | 84.4 | 37.8, 99.2, 42.1 | 42.1 | 101.28 | yes |
| Switch to Webcam | 60.9 | 28.8, 63.8, 32.7 | 32.7 | 73.08 | yes |
| Switch to Photos | 40.6 | 25.1, 86.3, 28.5 | 28.5 | 48.72 | yes |
| Switch to Devices | 208.1 | 80.0, 227.2, 93.4 | 93.4 | 249.72 | yes |
| Switch to Settings | 160.2 | 79.9, 226.5, 99.4 | 99.4 | 192.24 | yes |
| Add 1,000 messages | 20.1 | 13.3, 24.2, 14.8 | 14.8 | 24.12 | yes |
| Load 200 photo thumbnails | 16.1 | 9.5, 22.1, 10.7 | 10.7 | 19.32 | yes |
| Sidebar alone | not measured | 9.8, 23.1, 11.4 | 11.4 | n/a, limit 8000 | yes |
| Home page without the split | not measured | 32.9, 46.1, 35.1 | 35.1 | n/a, limit 8000 | yes |
| Colour tokens, 10,000 reads | not measured | 1.9, 2.0, 2.6 | 2.0 | n/a, limit 8000 | yes |

Not tested on a real device.

## 1.2.1

Commit `8e5bfbde3c40f3bc5bd60a6d14113373c0c62a55`. The 20 percent check uses the median of three `9760007` samples (1.1.9), not the single 1.1.7 sample further down. Heartbeat tick's 9760007 median is under 5 ms, so its limit is 2 ms, not 1.2 times that median. A median is the middle of the three printed numbers after sorting. Nothing here is guessed.

9760007 samples, run [47055944729](https://github.com/CAPPY7/bridgelink/actions/runs/47055944729):

- [job 144082067528](https://github.com/CAPPY7/bridgelink/actions/runs/47055944729/job/144082067528)
- [job 144164655737](https://github.com/CAPPY7/bridgelink/actions/runs/47055944729/job/144164655737)
- [job 144180676881](https://github.com/CAPPY7/bridgelink/actions/runs/47055944729/job/144180676881)

7b263d8 samples (1.2.0 docs, same Mac shell as `3fdacc1`):

- [run 47061331782 job 144097283800](https://github.com/CAPPY7/bridgelink/actions/runs/47061331782/job/144097283800)
- [run 47063017819 job 144102925339](https://github.com/CAPPY7/bridgelink/actions/runs/47063017819/job/144102925339)
- [run 47063017819 job 144159134836](https://github.com/CAPPY7/bridgelink/actions/runs/47063017819/job/144159134836)

8e5bfbd samples, run [47099230731](https://github.com/CAPPY7/bridgelink/actions/runs/47099230731):

- [job 144228420950](https://github.com/CAPPY7/bridgelink/actions/runs/47099230731/job/144228420950)
- [job 144236036588](https://github.com/CAPPY7/bridgelink/actions/runs/47099230731/job/144236036588)
- [job 144240557127](https://github.com/CAPPY7/bridgelink/actions/runs/47099230731/job/144240557127)

| row | 9760007 samples | 9760007 median | 7b263d8 median | 8e5bfbd samples | 8e5bfbd median | 1.2 × 9760007 median | within 20% |
|---|---|---|---|---|---|---|---|
| Heartbeat tick | 0.1, 0.1, 0.2 | 0.1 | 0.1 | 0.1, 0.1, 0.1 | 0.1 | 2 ms absolute | yes |
| Open the main window | 244.2, 364.4, 474.0 | 364.4 | 274.9 | 150.7, 206.2, 166.1 | 166.1 | 437.28 | yes |
| Switch to Home | 60.9, 103.0, 169.6 | 103.0 | 77.7 | 46.0, 50.6, 50.1 | 50.1 | 123.60 | yes |
| Switch to Notifications | 53.7, 77.9, 100.3 | 77.9 | 76.0 | 44.3, 48.0, 56.5 | 48.0 | 93.48 | yes |
| Switch to Messages | 40.0, 45.8, 80.6 | 45.8 | 67.2 | 29.8, 41.2, 31.9 | 31.9 | 54.96 | yes |
| Switch to Files | 34.9, 82.1, 65.6 | 65.6 | 46.7 | 25.1, 31.6, 24.5 | 25.1 | 78.72 | yes |
| Switch to Clipboard | 53.9, 185.1, 81.1 | 81.1 | 61.7 | 38.3, 38.8, 40.9 | 38.8 | 97.32 | yes |
| Switch to Shared Folder | 36.8, 93.8, 62.3 | 62.3 | 47.7 | 28.3, 25.3, 39.2 | 28.3 | 74.76 | yes |
| Switch to Mirror | 45.3, 92.1, 84.4 | 84.4 | 55.3 | 39.0, 35.3, 40.4 | 39.0 | 101.28 | yes |
| Switch to Webcam | 39.8, 115.7, 60.9 | 60.9 | 60.2 | 26.1, 27.9, 32.1 | 27.9 | 73.08 | yes |
| Switch to Photos | 38.0, 72.2, 40.6 | 40.6 | 51.1 | 23.9, 24.0, 34.1 | 24.0 | 48.72 | yes |
| Switch to Devices | 125.7, 315.3, 208.1 | 208.1 | 133.8 | 73.6, 77.9, 88.3 | 77.9 | 249.72 | yes |
| Switch to Settings | 137.6, 187.6, 160.2 | 160.2 | 169.4 | 74.8, 76.0, 92.8 | 76.0 | 192.24 | yes |
| Add 1,000 messages | 16.1, 20.1, 25.3 | 20.1 | 14.6 | 14.4, 13.3, 13.8 | 13.8 | 24.12 | yes |
| Load 200 photo thumbnails | 16.1, 15.5, 28.1 | 16.1 | 11.4 | 10.3, 9.7, 10.7 | 10.3 | 19.32 | yes |
| Sidebar alone | not measured | not measured | not measured | 9.7, 13.4, 6.8 | 9.7 | n/a, limit 8000 | yes |
| Home page without the split | not measured | not measured | not measured | 31.6, 62.6, 25.2 | 31.6 | n/a, limit 8000 | yes |
| Colour tokens, 10,000 reads | not measured | not measured | not measured | 1.9, 2.1, 1.6 | 1.9 | n/a, limit 8000 | yes |

The slowest 8e5bfbd page row is Devices at 77.9 ms. Half of that is 38.95 ms. Sidebar 9.7 and the Home page body 31.6 are each under that.

On `8dd19d8` (run [47094437611](https://github.com/CAPPY7/bridgelink/actions/runs/47094437611), jobs [144211538719](https://github.com/CAPPY7/bridgelink/actions/runs/47094437611/job/144211538719), [144217029143](https://github.com/CAPPY7/bridgelink/actions/runs/47094437611/job/144217029143), [144219306640](https://github.com/CAPPY7/bridgelink/actions/runs/47094437611/job/144219306640)) the Home row was 141.9, 138.2, 210.2, median 141.9, over 123.60. That commit put AppKit buttons on the volume card and built the card twice inside `ViewThatFits`. `8e5bfbd` uses one `ThemeButton` row (`BesideOrBelow` in `DeskPages.swift`). Home median after that is 50.1. The Home page body on `8dd19d8` was 54.0, 64.1, 61.1, median 61.1, and on `8e5bfbd` is 31.6.

7b263d8 medians, for the record: heartbeat 0.1, 0.1, 0.2 → 0.1; open 315.5, 205.3, 274.9 → 274.9; Home 160.4, 76.8, 77.7 → 77.7; Notifications 126.9, 56.3, 76.0 → 76.0; Messages 70.9, 43.6, 67.2 → 67.2; Files 84.1, 38.9, 46.7 → 46.7; Clipboard 102.5, 55.7, 61.7 → 61.7; Shared Folder 78.3, 44.9, 47.7 → 47.7; Mirror 109.9, 52.7, 55.3 → 55.3; Webcam 73.1, 49.2, 60.2 → 60.2; Photos 209.6, 38.8, 51.1 → 51.1; Devices 166.3, 94.0, 133.8 → 133.8; Settings 169.4, 111.9, 171.4 → 169.4; messages 14.6, 14.5, 15.1 → 14.6; thumbs 12.2, 10.7, 11.4 → 11.4.

Not tested on a real device.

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

| action | file:line | sample ms | runner | CI run |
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
