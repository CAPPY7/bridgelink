# Mac performance

This commit was made on a machine with no Xcode, no Instruments, and no Android emulator. Wall-clock times below are **not measured**. The reason is that those tools are not on this machine. Do not treat any cell as a benchmark result.

| Screen or action | File | Before 13dd97b | After this commit | How |
|---|---|---|---|---|
| Click to visible response | not measured | not measured | not measured | No Instruments |
| Page switch | not measured | not measured | not measured | No Instruments |
| Scroll 500 rows | not measured | not measured | not measured | No Instruments |
| 5,000 text accepts | `InboxBoard.accept` in `macos/Sources/BridgeLinkCore/InboxBoard.swift` | not measured | not measured | CI test `testInboxPublishesAtMostTenPerSecond` drives `accept` (the same call `MacModelFive.handleFive` uses for `sms_new`). It checks publishes ≤ 100 for 10 simulated seconds and `hangsOver250ms == 0`. It does not print milliseconds. |
| Cold launch | not measured | not measured | not measured | No Instruments |
| Mirror 60 s | not measured | not measured | not measured | No Instruments |
| 200 MB file | not measured | not measured | not measured | No Instruments |

What the code does now, without a timing number:

- `sms_new` calls `texts.accept` (`MacModelFive.swift`). The published array changes at most once per 100 ms of the caller's clock.
- Photo tiles go through `PhotoThumbCache.image` (`PhotosPane.swift`), which keeps an `NSCache` of images and `ThumbStore` of bytes.
- Texts are an `InboxBoard`, not a `@Published` field on `LinkModel`, so a text does not republish the rest of the window.

## PF4

| Rule | Where |
|---|---|
| Empty states | Photos `PhotosPane.swift` uses `EmptyCopy.photos`. Messages `FivePages.swift` shows "No texts yet". Files, notifications, and clipboard have their own empty cards in `DeskPages.swift`. |
| Tooltips | `ThemeButton` sets `.help` to the button title. Sidebar rows use `.help(item.title)`. The menu-bar icon sets `toolTip` to BridgeLink. The photo check uses `.help("Selected")`. |
| Shortcuts | `DeskWindow.swift` maps ⌘1–⌘9, ⌘F, and ⌘Return. `AppMain.swift` repeats ⌘1–⌘9 in the menu. |
| Esc | The menu-bar panel closes on Esc (`StatusBar.swift`, key code 53). Reset confirmation uses the system Cancel button. |
| Spacing | Existing `Theme` tokens. No new spacing numbers were added for this round. |
| Transfer progress | Home shows the send card with the status line, percent, and Cancel while `fileSending` is true (`DeskPages.swift`). Speed is not a separate field. |
| Busy state | `ThemeButton` dims when `dimmed` is set. The send control uses that while a file is not sending (`DeskPages.swift`). |
