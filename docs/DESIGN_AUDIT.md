# Design audit 1.2.3

Not tested on a real device. The picture review uses CI output only. Android pictures are the Roborazzi files from the android job artifact `android-roborazzi`. Mac pictures are the PNGs `ShotBook` writes into `docs/screenshots/` on the mac job. This file lists the check. A row stays "pending picture" until those CI files have been opened. A blank page or a changed size on the nine `mac-design-*.png` files fails `scripts/design-compare.py`.

Checked in the code, before the pictures: token spacing (no raw dp or pt outside the token files), type from Material styles or Theme fonts, fixed light and dark colours, empty or loading or error on pages that load data, icon labels, middle truncation for long names, and the same link mapper on the Android top bar and Settings and on the Mac toolbar and Home stat.

| Page | Screenshot | Alignment | Type | Colour | Spacing | States | A11y | Fix |
|---|---|---|---|---|---|---|---|---|
| Android Home | home-light.png, home-dark.png, home-font13.png, home-wide.png, link-*.png, received-loading.png | pending picture | pending picture | pending picture | pending picture | code: loading line and LinkFace on the bar; Home card still StatusText | code: icon labels | none in code. Picture review after CI. |
| Android Send | send-light.png, send-dark.png, send-font13.png | pending picture | pending picture | pending picture | pending picture | n/a | code | none in code |
| Android Notifications | notifications-light.png, notifications-dark.png, notifications-font13.png | pending picture | pending picture | pending picture | pending picture | code: empty copy, no stored banner text | code | none in code |
| Android Messages | messages-*.png, messages-empty.png, messages-loading.png, messages-error.png | pending picture | pending picture | pending picture | pending picture | code: PageStateCopy and LoadLine | code | LazyColumn. Picture review after CI. |
| Android Files | files-light.png, files-dark.png, files-font13.png | pending picture | pending picture | pending picture | pending picture | code: LoadLine and transfer word | code | none in code |
| Android History | history-*.png, history-empty.png, history-error.png, file-long.png | pending picture | pending picture | pending picture | pending picture | code: empty, error, Try again | code: kind icon and status icon have labels | LazyColumn and FileRowText. Picture review after CI. |
| Android Remote | remote-light.png, remote-dark.png, remote-font13.png | pending picture | pending picture | pending picture | pending picture | n/a | code: Quieter and Louder | none in code |
| Android Mirror | mirror-light.png, mirror-dark.png, mirror-font13.png | pending picture | pending picture | pending picture | pending picture | code: empty sentence | code | none in code |
| Android Settings | settings-light.png, settings-dark.png, settings-font13.png | pending picture | pending picture | pending picture | pending picture | code: switches | code: LinkStrip | none in code |
| Mac Home | mac-design-Home.png, mac-light-Home.png, mac-home.png, mac-home-dark.png, mac-window-min.png, mac-window-max.png, mac-activity-delete.png, mac-activity-clear.png, mac-link-*.png | pending picture | pending picture | pending picture | pending picture | code: four link labels, Delete and Clear | code: Delete and Clear labels, toolbar updatesFrequently | none in code |
| Mac Notifications | mac-design-Notifications.png, mac-light-Notifications.png, mac-notifications-dark.png | pending picture | pending picture | pending picture | pending picture | code: LoadStatus | code | none in code |
| Mac Messages | mac-design-Messages.png, mac-light-Messages.png, mac-messages-dark.png, mac-messages-loading.png, mac-messages-error.png | pending picture | pending picture | pending picture | pending picture | code: LoadStatus | code | none in code |
| Mac Files | mac-design-Files.png, mac-light-Files.png, mac-files-dark.png, mac-file-long.png | pending picture | pending picture | pending picture | pending picture | code: empty and LoadStatus | code: file symbol label | FileNameFit.middle |
| Mac Clipboard | mac-design-Clipboard.png, mac-light-Clipboard.png, mac-clipboard-dark.png | pending picture | pending picture | pending picture | pending picture | code | code | none in code |
| Mac Shared Folder | mac-shared.png, mac-shared-dark.png | pending picture | pending picture | pending picture | pending picture | code | code | none in code |
| Mac Mirror | mac-design-Mirror.png, mac-light-Mirror.png, mac-mirror-dark.png | pending picture | pending picture | pending picture | pending picture | code | code | none in code |
| Mac Webcam | mac-webcam.png, mac-webcam-dark.png | pending picture | pending picture | pending picture | pending picture | code | code | none in code |
| Mac Photos | mac-design-Photos.png, mac-light-Photos.png, mac-photos-dark.png, mac-photos-empty.png, mac-photos-error.png | pending picture | pending picture | pending picture | pending picture | code: MacPageState.empty and LoadStatus | code | none in code |
| Mac Devices | mac-design-Devices.png, mac-light-Devices.png, mac-devices-dark.png | pending picture | pending picture | pending picture | pending picture | code | code | none in code |
| Mac Settings | mac-design-Settings.png, mac-light-Settings.png, mac-settings-dark.png | pending picture | pending picture | pending picture | pending picture | code | code | none in code |
| Mac components | mac-components.png, mac-components-dark.png | pending picture | pending picture | pending picture | pending picture | code: focus preview | code | Focus ring is ThemeButton preview focused. Caption reads Contrast AA when the computed floor is at least 4.5. |
