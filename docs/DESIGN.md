# BridgeLink design

Round 1 record. Round 2 reuses this plan. No wallpaper colour and no dynamic colour. One home per feature.

## Home

Home shows one link line (the phone name when paired, otherwise the same four labels as the sidebar: Connecting, Connected, Disconnected, or Failed). The caption is that state's one-line explanation and does not contradict the label. Also on Home: the phone battery, the Mac battery, four actions (Send file, Send clipboard, Ring phone, Stop ring), and recent transfers with Delete and Clear. Now playing stays on Home because that is the home for media control. Anything else is one tap away in the sidebar. The short link label is at the bottom of the sidebar on every page.

## Mac window

`NavigationSplitView`. Sidebar sections, top to bottom:

| Section | Pages |
|---|---|
| Phone | Home, Devices, Notifications |
| Media | Mirror, Webcam, Photos |
| Files | Files, Clipboard, Shared Folder |
| Messages | Messages |
| Settings | Settings |

The detail pane holds the page. Refresh for Messages, Photos, and Notifications is in the toolbar. The menu-bar panel stays compact: link status at the top, quick actions, volume, Open BridgeLink at the bottom. Command-1 through Command-9 still follow `ShortcutMap` (Home through Photos). The window is at least 800×500 pt and at most 1920×1200 pt, the sidebar collapses with the system sidebar control, and the size is stored in `WindowMemory`.

## Tokens

Spacing is 4, 8, 12, 16, 24, 32. Zero is the no-gap token. Mac names are `Theme.s4` through `Theme.s32` in `Theme.swift`. Android names are `BridgeTokens` in `BridgeTheme.kt`. Corner radii and the type scale live in those same files. Mac type is the system font. Android type is the Material 3 styles, with 12 / 14 / 16 sp tokens where a size was a raw number.

### Snaps

Equidistant values take the step named here.

| Was | Token | Where |
|---|---|---|
| 2 | 4 | Mac spacing and Android 2.dp |
| 3.dp elevation | 4 | Android bottom bar |
| 6 | 8 | Mac and Android |
| 10 | 8 | Mac (equidistant with 12) |
| 14 | 16 | Mac padding and the Android status dot |
| 15.sp | 16 | Android recent lines |
| 18 | 16 | Mac card padding |
| 20 | 16 | Mac (equidistant with 24; rows do not grow). Android page padding 20 goes to 24. Android card radius 20 goes to 16 |
| 28 | 32 | Mac spacing and Android icon / empty-state padding (equidistant with 24) |
| 36, 40 page inset | 32 | Inside the Mac component file |
| 52.dp button | 48 | `BridgeTokens.buttonMin` |
| 180.dp trackpad | 176 | `BridgeTokens.preview` (11×16) |

Control height 40 pt and icon size 48.dp are named tokens, not spacing steps. Hit height is 28 pt.

### Fixed colours

Dark values are `ThemeTokens.hex` (unchanged). Light values are `ThemeTokens.light`. Android light and dark are `LightColors` and `DarkColors` in `BridgeTheme.kt`. Status dots: connected `1B8A4A`, waiting `C47B00`, idle `8B949E`.

## Exceptions the source scan allows

- `macos/Sources/BridgeLink/Theme.swift` — Mac tokens and components
- `macos/Sources/BridgeLinkCore/ThemeTokens.swift` — hex strings those tokens wrap
- `android/.../ui/BridgeTheme.kt` — Android tokens and the two fixed schemes
- `ShotBook.swift` — screenshot fixture
- Test sources
- System semantic colours the tokens wrap: `Color.clear`, SwiftUI `.primary` / `.secondary`, `MaterialTheme.colorScheme`

## Components

Mac, in `Theme.swift`: `ThemeButton` (primary, secondary, danger; hover, pressed, focused, disabled, loading), `ThemeField`, `ThemeCard`, `ThemeSection`, `ThemeEmpty`, `ThemeRow`, `ThemeIconButton`, `LinkDot`. Loading keeps `ThemeButton.reservedHeight`. Icon-only controls set `.help` and an accessibility label. Dialogs use the system `confirmationDialog` (Reset). The menu is the menu-bar panel.

Android, in `Chrome.kt` next to the tokens: `BigButton` (enabled, loading, same min height), `SectionCard`, `EmptyState`, `ConnectionDot`, `BridgeRow`, `BridgeConfirm`. The bottom-bar `DropdownMenu` is the menu. Pages already call `BigButton`, `SectionCard`, `EmptyState`, and `ConnectionDot`. Round 2 switches the rest of each page onto these.

## Features

Level is primary (always on that page), secondary (one tap), or advanced (Settings). "Must not" is what that page must not claim.

| Feature | Mac home | Android home | Level | Must not show | Mac stores |
|---|---|---|---|---|---|
| Files, links, and text | Files. Was Files, plus the Home note field | Send | primary | A second link-state line | fileArea, notes, loads |
| Share sheet and drag-drop | Files drop zone. Was the same, and the window still accepts a drop | Send (share sheet) | primary | Another app's files | fileArea |
| Notification mirroring | Notifications. Was Notifications | Notifications | primary | Notification text while the Mac is locked, unless the switch is on | notify, notes, loads |
| Media control | Home now playing. Was Home, with the full set also under Settings | Remote | primary | A second now-playing title | media |
| Battery | Home. Was Home | Home | primary | Two different battery percents for the same device | session, settings |
| Find phone and Mac | Home Ring phone. Was Home | Home | secondary | A ring that cannot be stopped | session |
| OTP auto-copy | Notifications. Was Notifications | Notifications | secondary | The code in a log or a screenshot | notify, notes |
| Open a link | Home note field. Was Home | Send | secondary | A link opened with no choice when always-open is off | notes |
| Trackpad and keyboard | Settings, Phone trackpad. Was Settings. trackpad Allow is the banner | Remote | advanced | Pointer moves before Allow | track, settings |
| Clipboard sync | Clipboard. Was Clipboard | Settings switch, Send action | primary | Passwords and card numbers | clips, notify |
| SMS | Messages. Was Messages | Messages | primary | A text when SMS is not allowed | sms, InboxBoard, loads |
| Screen mirror. Needs the phone switch, off until you turn it on | Mirror. Was Mirror | Mirror | primary | A picture before the phone allows it | six, mirrorLive |
| Control the phone. Needs the phone switch, and a screen share that is running | Mirror. Was Mirror | Mirror | secondary | Control while the screen is not shared | six |
| Phone as webcam. Needs the phone switch, off until you turn it on | Webcam. Was Webcam | Mirror | primary | A camera the phone has not allowed | six |
| Shared folder | Shared Folder. Was Shared Folder | Files | primary | Files over 32 MB on this path | fileArea |
| Lock the Mac when you leave (off by default) | Settings. Was Settings | Settings | advanced | An unlock | settings |
| Clipboard history | Clipboard. Was Clipboard | Send | primary | Secrets | clips |
| Scan to Mac | Notifications and Files (open scans). Was the same | Send | secondary | A scan opened when the switch is off | notes, settings |
| Quick drop | Menu-bar icon and Files drop zone. Was the same | Quick Settings tile, Send | secondary | A drop while unpaired, without an error | fileArea |
| Pairing | Devices. Was Devices | Home setup | primary | The PIN after it expires | session |
| Encrypted local link (TLS, pinned key) | Devices. Was Devices | Home setup | advanced | The key in the page title | session |
| Key pin | Devices (fingerprint). Was Devices | Home setup | advanced | A match against an unpinned key | session |
| Call alerts with Decline (off by default) | Settings, More. Was Settings | Settings | advanced | An alert when the switch is off | settings |
| Searchable transfer history | Files and Notifications search. Was the same | History | primary | Passwords and codes | notes, fileArea |
| Phone photos on the Mac (off by default) | Photos. Was Photos | Settings switch | primary | Photos while the switch is off | photos, PhotoGridModel, loads |
| Sharper screen mirror | Mirror quality. Was Mirror | Mirror | secondary | A stretched picture | six |
| Phone status in the menu bar (menu-bar panel, not a widget) | Menu-bar panel. Was the panel | none (Mac only) | primary | A widget | session, settings |
| Pause phone notifications | Menu-bar panel, and Notifications. Was the same | Notifications | secondary | A guessed Do Not Disturb state | notify |
| Text from a photo | Photos is not the tool. The phone Send page is the home. Was the phone | Send | primary | More than the capped text | none on the Mac page |
| Finder Send to phone | Finder Services. The Mac page that explains it is Settings, More. Was Settings | none | secondary | A send of a file the user did not pick | fileArea |
| Auto-stop | Settings. Was Settings | Settings | advanced | Stopping a feature the user is still using | settings, media |
| Received from the Mac | none (phone Home) | Home | primary | A Mac file mixed into another list | none |
| trackpad Allow | Home banner, and Settings. Was the banner | Remote explains it | secondary | Pointer moves before Allow | track |

Old place and new place are the same pages. What changed is the Mac sidebar grouping (Phone, Media, Files, Messages, Settings) and the toolbar. No feature was removed and none was added.

## Shortcuts and tab order

Mac menu shortcuts, existing features only. `ShortcutMap.command` in `macos/Sources/BridgeLinkCore/ShortcutMap.swift` is the list the menu calls.

| Keys | Action |
|---|---|
| Command-1 … Command-9 | Sidebar pages in `ShortcutMap.order`: Home, Notifications, Messages, Files, Clipboard, Shared Folder, Mirror, Webcam, Photos |
| Command-F | Search |
| Command-Return | Send the note |
| Command-comma | Settings |
| Command-W | Close the window |

Tab order in the sidebar is `DeskTab.sidebarOrder` in `DeskWindow.swift`: Home, Devices, Notifications, Mirror, Webcam, Photos, Files, Clipboard, Shared Folder, Messages, Settings. Up and down move that list. Buttons draw a focus ring (`ThemeButton`, accent stroke when focused).

Android destinations, same on every page: Home, Send, Alerts, Texts, Files, then More (Remote, Mirror, History, Settings). At 600 dp and wider the rail lists every destination. The top bar shows the page title and the link state. Back is the system back control. There is no second home for a feature. See the table above.

