import AppKit
import BridgeLinkCore
import Foundation
import Network
import ServiceManagement
import SwiftUI

extension LinkModel {
    func finishSetup() {
        UserDefaults.standard.set(true, forKey: "didFinishSetup")
        note("Setup finished. Scan the QR with the phone.")
        openPairing()
        closeSetup?()
        showDesk()
    }

    func replaySetup() {
        UserDefaults.standard.set(false, forKey: "didFinishSetup")
        openSetup?()
        toast.show("Setup will show again")
    }

    func resetBridgeLink() {
        if SMAppService.mainApp.status == .enabled {
            try? SMAppService.mainApp.unregister()
        }
        launchAtLogin = false
        live?.cancel()
        live = nil
        liveDeviceId = ""
        book = DeviceBook()
        saveBook()
        // 1.3.4: a reset also forgets which phones were removed, so an old phone is treated as new.
        forgottenHashes = []
        UserDefaults.standard.removeObject(forKey: "forgottenPhones")
        phase = .listening
        OldMessages.dropSaved()
        let keys = [
            "clipboardMode", "flags", "showNotificationText", "linksAlways", "dndSync",
            "lockOn", "atDesk", "lockFar", "lockDelay", "notifyOff",
            "folderPaused", "didFinishSetup",
        ]
        for key in keys {
            UserDefaults.standard.removeObject(forKey: key)
        }
        clips = []
        ClipFile.save([])
        dropOldListFile()
        texts.clear()
        try? "".write(to: smsFile(), atomically: true, encoding: .utf8)
        try? Data("[]".utf8).write(to: historyURL(), options: .atomic)
        lines = ["BridgeLink was reset. Quit, open it again, then pair the phone."]
        MacIdentity.removeStored()
        note("BridgeLink was reset. Quit and open it again so the new Mac key is used.")
    }

    private func smsFile() -> URL {
        let dir = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first
            ?? URL(fileURLWithPath: NSTemporaryDirectory())
        return dir.appendingPathComponent("BridgeLink/sms.txt")
    }
}

struct FirstRunView: View {
    var model: LinkModel
    @State private var step = 0

    var body: some View {
        VStack(alignment: .leading, spacing: Theme.s16) {
            Text("Set up BridgeLink")
                .font(Theme.statusTitle)
                .foregroundStyle(Theme.text)
            Text(stepTitle)
                .font(Theme.nowPlaying)
                .foregroundStyle(Theme.text)
            Text(stepBody)
                .font(Theme.body)
                .foregroundStyle(Theme.secondary)
                .fixedSize(horizontal: false, vertical: true)
            if step == 1 {
                ThemeButton("Allow notifications", kind: .accent, expands: false) { model.notifications() }
            }
            if step == 3 {
                Toggle("Launch at login", isOn: Binding(get: { model.launchAtLogin }, set: { _ in model.toggleLogin() }))
                    .font(Theme.body)
                    .foregroundStyle(Theme.text)
                    .toggleStyle(PillToggleStyle())
                    .accessibilityLabel("Launch at login")
                    .accessibilityValue(model.launchAtLogin ? "On" : "Off")
            }
            if step == 4 {
                ThemeButton("Open Keyboard Shortcuts", expands: false) { model.openFinderServices() }
            }
            HStack {
                if step > 0 {
                    ThemeButton("Back", expands: false) { step -= 1 }
                }
                Spacer()
                ThemeButton(step == 5 ? "Done" : "Next", kind: .accent, expands: false) {
                    if step == 5 {
                        model.finishSetup()
                    } else {
                        step += 1
                    }
                }
                .keyboardShortcut(.defaultAction)
            }
        }
        .padding(Theme.s24)
        .frame(width: 440)
        .background(Theme.window)
        .tint(Theme.accent)
    }

    private var stepTitle: String {
        switch step {
        case 0: return "Welcome"
        case 1: return "Notifications"
        case 2: return "Local network"
        case 3: return "Launch at login"
        case 4: return "Send to phone"
        default: return "Pair the phone"
        }
    }

    private var stepBody: String {
        switch step {
        case 0:
            return "BridgeLink links this Mac to your Android phone. Six short steps, then a QR code. The first open can ask for the keychain. That is normal for a free sideload. If it keeps asking after every update, run scripts/make-mac-cert.sh once and keep that certificate."
        case 1:
            return "Allow notifications so a note, a text, or a low battery from the phone can appear."
        case 2:
            return "macOS asks for the local network the first time the phone connects. Allow it. The phone and the Mac need the same Wi-Fi for the first pair."
        case 3:
            return "Launch at login is optional. The app should live in Applications if you turn it on."
        case 4:
            return "Right-click a file in Finder, then Quick Actions or Services, then Send to phone. The same steps work on macOS 13, 14, and 15. The app must be in Applications. Allow Input Monitoring if you use Cmd-Shift-D."
        default:
            return "On the next screen, scan the QR with the phone. Scan the Mac QR is the first button. Pairing stays open for two minutes. Later, press Pair new phone on the Devices page to add another phone."
        }
    }
}
