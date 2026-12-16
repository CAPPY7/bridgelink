import AppKit
import BridgeLinkCore
import Foundation
import UserNotifications

struct PhonePhoto: Identifiable, Equatable {
    var id: String
    var name: String
    var thumb: Data?
}

extension LinkModel {
    func postCall(key: String, title: String) {
        ensureNoteCategories()
        let content = UNMutableNotificationContent()
        content.title = title
        content.body = "Decline ends the call on the phone when that is allowed."
        content.categoryIdentifier = "bridgelink.call"
        content.userInfo = ["key": key]
        let stable = Features.notifyId(key)
        let request = UNNotificationRequest(identifier: stable.isEmpty ? "call" : stable, content: content, trigger: nil)
        UNUserNotificationCenter.current().add(request)
    }

    func declineCall(_ key: String) {
        send(type: "call_decline", payload: ["key": key], on: live)
        removeNote(key: key)
        note("Asked the phone to decline the call")
        toast.show("Asked the phone to decline the call")
    }

    func pausePhone(_ on: Bool) {
        phonePause = on
        send(type: "dnd", payload: ["on": on ? "1" : "0", "label": "mac", "ask": "1"], on: live)
        toast.show(on ? "Phone notifications are paused" : "Phone notifications are on")
    }

    func setCalls(_ on: Bool) {
        let flags = UserDefaults.standard.string(forKey: "flags") ?? ""
        UserDefaults.standard.set(StageRules.setFlag(flags, "calls", on), forKey: "flags")
        callsOn = on
        note(on ? "Call alerts are on." : "Call alerts are off.")
        toast.show(on ? "Call alerts are on" : "Call alerts are off")
    }

    func setPhotos(_ on: Bool) {
        let flags = UserDefaults.standard.string(forKey: "flags") ?? ""
        UserDefaults.standard.set(StageRules.setFlag(flags, "photos", on), forKey: "flags")
        photosOn = on
        if !on { phonePhotos = []; photoMore = false }
        note(on ? "Phone photos are on." : "Phone photos are off.")
        toast.show(on ? "Phone photos are on" : "Phone photos are off")
    }

    func setMenuBattery(_ on: Bool) {
        UserDefaults.standard.set(on, forKey: "menuBattery")
        menuBattery = on
        onStatus?()
        toast.show(on ? "Battery shows on the menu-bar icon" : "Battery hidden on the menu-bar icon")
    }

    func askPhotos(_ offset: Int) {
        guard photosOn else {
            loads.fail("photos")
            tell("Turn on phone photos in Settings, then open this page again.")
            return
        }
        guard case .paired = phase else {
            loads.fail("photos")
            tell("Pair the phone, then try the photos again.")
            return
        }
        loads.begin("photos")
        toast.show("Asking the phone for photos")
        photos.phoneSaysOff = false
        if offset == 0 { phonePhotos = [] }
        send(type: "photo_list", payload: ["offset": String(max(0, offset))], on: live)
    }

    func saveSelectedPhotos() {
        let chosen = phonePhotos.filter { photoGrid.selected.contains($0.id) }
        if chosen.isEmpty {
            tell("Select one or more photos first.")
            return
        }
        for photo in chosen where photo.id.allSatisfy({ $0.isNumber }) {
            send(type: "photo_get", payload: ["id": photo.id], on: live)
        }
        tell("Asking the phone for \(chosen.count) photo\(chosen.count == 1 ? "" : "s"). They are checked before they are saved.")
    }

    func applyPhotoPage(_ offset: String, _ ids: String, _ more: Bool) {
        loads.ready("photos")
        photoMore = more
        if offset == "0" { phonePhotos = [] }
        for id in ids.split(separator: ",") {
            let text = String(id)
            guard text.allSatisfy({ $0.isNumber }), !phonePhotos.contains(where: { $0.id == text }) else { continue }
            phonePhotos.append(PhonePhoto(id: text, name: "Photo", thumb: nil))
        }
        // Keep the newest photos (the first pages) and stop asking for more, instead of dropping the top of the grid.
        if phonePhotos.count > PhotoLimits.shown {
            phonePhotos.removeLast(phonePhotos.count - PhotoLimits.shown)
            photoMore = false
            note(PhotoLimits.line)
        }
    }

    func applyPhotoThumb(_ id: String, _ name: String, _ data: String) {
        guard id.allSatisfy({ $0.isNumber }) else { return }
        if data.isEmpty {
            // The phone could not make a small enough picture. Show the name; keep any picture we already have.
            if !name.isEmpty, let index = phonePhotos.firstIndex(where: { $0.id == id }) { phonePhotos[index].name = name }
            return
        }
        guard let raw = Data(base64Encoded: data), raw.count <= 80_000 else { return }
        if let index = phonePhotos.firstIndex(where: { $0.id == id }) {
            phonePhotos[index].name = name.isEmpty ? phonePhotos[index].name : name
            phonePhotos[index].thumb = raw
        }
    }

    func openFinderServices() {
        if let url = URL(string: "x-apple.systempreferences:com.apple.preference.keyboard?Shortcuts") {
            NSWorkspace.shared.open(url)
        }
        tell("Right-click a file in Finder, then Quick Actions or Services, then Send to phone. The app must be in Applications.")
    }
}

/// How many phone photos the Mac grid holds at once.
enum PhotoLimits {
    static let shown = 400
    static let line = "Showing the newest 400 photos."
}
