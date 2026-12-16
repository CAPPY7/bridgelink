import AppKit
import BridgeLinkCore
import SwiftUI

/// Draws the real SwiftUI screens to PNG files. Used by the Mac build, not by a person.
enum ShotBook {
    @MainActor
    static func write(model: LinkModel, to folder: URL) throws {
        try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        model.phase = .paired("Pixel")
        model.phoneBattery = "Phone battery 86%"
        model.macBattery = "91% charging"
        model.lines = [
            "Sent a note",
            "Received photo.jpg",
            "Paired with Pixel",
            "Clipboard updated",
            "Waiting for the phone.",
        ]
        model.pin = "482913"
        model.pairingOpen = true
        model.pinLeft = 90
        model.fingerprint = "ab12cd34ef56"
        model.addresses = "192.168.1.20"
        model.addressChoices = ["192.168.1.20", "10.0.0.8"]
        model.chosenAddress = "192.168.1.20"
        model.listenPort = 8787
        model.pairedSummary = "Pixel"
        model.launchAtLogin = false
        model.mirrorOn = true
        model.nowPlaying = "Playing Sunny - Ada"
        model.clips = StageFour.add([], "Grocery list", false, 5)
        model.lockOn = false
        model.lockFar = 70
        model.lockDelay = 30
        model.texts.replace([StageFive.Sms(id: "1", address: "+15551212", body: "On my way", incoming: true, sim: 0, at: 5)])
        model.folderOn = true
        model.folderPath = "BridgeLink Shared"
        model.trackpadOn = true
        var book = DeviceBook()
        let phone = book.remember(name: "Pixel", token: "sample", now: 5)
        model.book = book
        model.phoneList = book.devices
        model.liveDeviceId = phone.id
        model.six.mirrorStatus = "Waiting for the phone to allow the screen"
        model.six.camStatus = "The phone camera shows here."
        model.six.quality = "medium"
        try saveImage(PopoverView(model: model).frame(width: 360), "mac-popover.png", folder, .light)
        try saveImage(PopoverView(model: model).frame(width: 360), "mac-popover-dark.png", folder, .dark)
        for tab in DeskTab.allCases {
            try saveWindow(model, tab, "mac-\(tab.rawValue).png", folder, .light)
        }
        try saveWindow(model, .home, "mac-home-dark.png", folder, .dark)
        try saveDesignShots(model, folder)
        try saveRound23(model, folder)
        try saveRoundC(model, folder)
    }

    @MainActor
    private static func saveImage<V: View>(_ view: V, _ name: String, _ folder: URL, _ scheme: ColorScheme) throws {
        let previous = NSApp.appearance
        NSApp.appearance = NSAppearance(named: scheme == .dark ? .darkAqua : .aqua)
        defer { NSApp.appearance = previous }
        let renderer = ImageRenderer(content: view.environment(\.colorScheme, scheme))
        renderer.scale = 2
        guard let image = renderer.nsImage else { throw CocoaError(.fileWriteUnknown) }
        try writePNG(image, folder.appendingPathComponent(name))
    }

    /// NavigationSplitView and ScrollView pages do not draw in ImageRenderer, so the window is shown off to the side
    /// and drawn with cacheDisplay. The design shots use the same path at 2x so they match the 2560 px design files.
    @MainActor
    private static func saveWindow(
        _ model: LinkModel,
        _ tab: DeskTab,
        _ name: String,
        _ folder: URL,
        _ scheme: ColorScheme,
        width: CGFloat = 980,
        height: CGFloat = 640,
        scale: CGFloat = 1,
        settle: (() -> Void)? = nil
    ) throws {
        let view = DeskWindow(model: model, tab: tab)
            .environment(\.colorScheme, scheme)
            .frame(width: width, height: height)
        let host = NSHostingView(rootView: view)
        host.frame = NSRect(x: 0, y: 0, width: width, height: height)
        let window = ShotWindow(
            contentRect: NSRect(x: 0, y: 0, width: width, height: height),
            styleMask: [.titled, .closable, .miniaturizable, .resizable],
            backing: .buffered,
            defer: false
        )
        window.title = "BridgeLink"
        window.appearance = NSAppearance(named: scheme == .dark ? .darkAqua : .aqua)
        window.contentView = host
        window.setContentSize(NSSize(width: width, height: height))
        window.setFrameOrigin(NSPoint(x: -6000, y: -6000))
        window.orderFrontRegardless()
        host.layoutSubtreeIfNeeded()
        for _ in 0..<8 {
            RunLoop.current.run(mode: .default, before: Date().addingTimeInterval(0.05))
        }
        settle?()
        host.layoutSubtreeIfNeeded()
        if settle != nil {
            for _ in 0..<4 {
                RunLoop.current.run(mode: .default, before: Date().addingTimeInterval(0.05))
            }
            host.layoutSubtreeIfNeeded()
        }
        defer { window.close() }
        guard let rep = NSBitmapImageRep(
            bitmapDataPlanes: nil,
            pixelsWide: Int(width * scale),
            pixelsHigh: Int(height * scale),
            bitsPerSample: 8,
            samplesPerPixel: 4,
            hasAlpha: true,
            isPlanar: false,
            colorSpaceName: .deviceRGB,
            bytesPerRow: 0,
            bitsPerPixel: 32
        ) else {
            throw CocoaError(.fileWriteUnknown)
        }
        rep.size = NSSize(width: width, height: height)
        host.cacheDisplay(in: host.bounds, to: rep)
        if blank(rep) {
            fputs("blank page in \(name): only the sidebar drew\n", stderr)
            throw CocoaError(.fileWriteUnknown)
        }
        guard let png = rep.representation(using: .png, properties: [:]), !png.isEmpty else {
            throw CocoaError(.fileWriteUnknown)
        }
        try png.write(to: folder.appendingPathComponent(name))
    }

    @MainActor
    private static func blank(_ rep: NSBitmapImageRep) -> Bool {
        guard let data = rep.bitmapData, rep.samplesPerPixel == 4, rep.bitsPerSample == 8 else { return true }
        let bytes = [UInt8](UnsafeBufferPointer(start: data, count: rep.bytesPerRow * rep.pixelsHigh))
        return ShotCheck.pageIsBlank(rgba: bytes, width: rep.pixelsWide, height: rep.pixelsHigh, bytesPerRow: rep.bytesPerRow)
    }

    /// Design shots use the same off-screen window as saveWindow, at 1280 pt wide and 2x, in dark mode.
    @MainActor
    private static func saveDesignShots(_ model: LinkModel, _ folder: URL) throws {
        model.phase = .listening
        model.phoneBattery = ""
        model.macBattery = "79%"
        model.lines = [
            "New pairing code created",
            "New pairing code created",
            "Listening for a phone",
        ]
        model.pin = "482913"
        model.pairingOpen = true
        model.pinLeft = 45
        model.fingerprint = "ab12cd34ef56"
        model.addresses = "192.168.1.109"
        model.addressChoices = ["192.168.1.109"]
        model.chosenAddress = "192.168.1.109"
        model.listenPort = 8787
        model.pairedSummary = ""
        model.phoneList = []
        model.matchCode = ""
        model.launchAtLogin = false
        model.nowPlaying = "Nothing is playing"
        model.volumeText = "40"
        model.lockOn = false
        model.atDesk = false
        model.lockFar = 70
        model.lockDelay = 30
        model.texts.clear()
        model.trackpadOn = false
        model.trackpadAsk = false
        model.photosOn = true
        model.phonePhotos = (1...8).map { PhonePhoto(id: "\($0)", name: "Photo \($0)", thumb: ShotBook.tile()) }
        model.clipboardMode = "off"
        model.clipHistoryOn = true
        model.linksAlways = false
        model.six.quality = "medium"
        model.six.mirrorStatus = "Waiting for the phone to allow the screen"
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        let start = Calendar.current.startOfDay(for: Date())
        var today = now - 5 * 3_600_000
        if Date(timeIntervalSince1970: TimeInterval(today) / 1000) < start {
            today = Int64(start.timeIntervalSince1970 * 1000) + 1_000
        }
        model.clips = [
            StageFour.Clip(id: "shot-1", text: "iphone", pinned: false, at: now),
            StageFour.Clip(
                id: "shot-2",
                text: "<!DOCTYPE html> <html lang=\"en\"> Deutsch A1 Coach practice page…",
                pinned: false,
                at: now - 120_000
            ),
            StageFour.Clip(
                id: "shot-3",
                text: "https://drive.google.com/file/d/…/view?usp=sharing",
                pinned: false,
                at: today
            ),
        ]
        let pages: [(DeskTab, String, CGFloat)] = [
            (.home, "mac-design-Home.png", 860),
            (.notifications, "mac-design-Notifications.png", 860),
            (.messages, "mac-design-Messages.png", 860),
            (.files, "mac-design-Files.png", 860),
            (.clipboard, "mac-design-Clipboard.png", 860),
            (.devices, "mac-design-Devices.png", 860),
            (.mirror, "mac-design-Mirror.png", 860),
            (.photos, "mac-design-Photos.png", 860),
            (.settings, "mac-design-Settings.png", 1400),
        ]
        for page in pages {
            try saveWindow(model, page.0, page.1, folder, .dark, width: 1280, height: page.2, scale: 2)
            let light = page.1.replacingOccurrences(of: "mac-design-", with: "mac-light-")
            try saveWindow(model, page.0, light, folder, .light, width: 1280, height: page.2, scale: 2)
        }
        try saveImage(ComponentBoard(), "mac-components.png", folder, .light)
        try saveImage(ComponentBoard(), "mac-components-dark.png", folder, .dark)
        model.trackpadAsk = true
        model.accessTrusted = false
        try saveWindow(model, .home, "mac-trackpad-ask.png", folder, .dark, width: 1280, height: 860, scale: 2)
        model.trackpadAsk = false
    }

    /// Round 2 sizes, dark pages, activity delete, and the four link states.
    @MainActor
    private static func saveRound23(_ model: LinkModel, _ folder: URL) throws {
        for tab in DeskTab.allCases {
            try saveWindow(model, tab, "mac-\(tab.rawValue)-dark.png", folder, .dark)
        }
        try saveWindow(model, .home, "mac-window-min.png", folder, .light, width: Theme.windowMinW, height: Theme.windowMinH)
        try saveWindow(model, .home, "mac-window-max.png", folder, .light, width: Theme.windowMaxW, height: Theme.windowMaxH)
        let stamp = Date().timeIntervalSince1970
        model.phase = .paired("Pixel")
        model.activity = [HistoryFile.Entry(at: stamp, line: "Sent quarterly-report-final-version-very-long-name.pdf")]
        model.shown = model.activity.map { HistoryWords.row(line: $0.line, at: $0.at) }
        try saveWindow(model, .home, "mac-activity-delete.png", folder, .light)
        model.activity = []
        model.shown = []
        model.lines = ["Nothing yet."]
        try saveWindow(model, .home, "mac-activity-clear.png", folder, .light)
        model.phase = .listening
        try saveWindow(model, .home, "mac-link-connecting.png", folder, .light)
        model.phase = .paired("Pixel")
        try saveWindow(model, .home, "mac-link-connected.png", folder, .light)
        model.phase = .idle
        try saveWindow(model, .home, "mac-link-disconnected.png", folder, .light)
        model.phase = .failed("Could not reach the phone")
        try saveWindow(model, .home, "mac-link-failed.png", folder, .light)
        model.phase = .paired("Pixel")
        model.photosOn = true
        try saveWindow(model, .photos, "mac-photos-error.png", folder, .light) {
            model.loads.fail("photos")
            model.phonePhotos = []
        }
        try saveWindow(model, .photos, "mac-photos-empty.png", folder, .light) {
            model.loads.ready("photos")
            model.phonePhotos = []
        }
        model.loads.fail("messages")
        try saveWindow(model, .messages, "mac-messages-error.png", folder, .light)
        model.loads.begin("messages")
        try saveWindow(model, .messages, "mac-messages-loading.png", folder, .dark)
        model.loads.ready("messages")
        model.activity = [
            HistoryFile.Entry(at: stamp, line: "Received file quarterly-report-final-version-very-long-name.pdf · 2.4 MB"),
        ]
        try saveWindow(model, .files, "mac-file-long.png", folder, .light)
    }

    /// Round C: every page with a paired phone and real-looking rows, 1280 x 800 at 2x like the mac-* design files.
    @MainActor
    private static func saveRoundC(_ model: LinkModel, _ folder: URL) throws {
        let stamp = Date().timeIntervalSince1970
        let nowMs = Int64(stamp * 1000)
        model.loads.ready("photos")
        model.loads.ready("messages")
        model.loads.ready("files")
        model.loads.ready("notifications")
        model.phase = .paired("Pixel 8")
        model.phoneBattery = "86%"
        model.phoneSignal = "Signal good"
        model.macBattery = "91% charging"
        model.nowPlaying = "Playing Sunny - Ada"
        model.volumeText = "60"
        model.activity = [
            HistoryFile.Entry(at: stamp - 120, line: "Saved report.pdf in Downloads/BridgeLink · 1.2 MB"),
            HistoryFile.Entry(at: stamp - 900, line: "Sent holiday-photo.jpg · 3.4 MB"),
            HistoryFile.Entry(at: stamp - 3_600, line: "Notification from Calendar: Standup in 10 minutes"),
            HistoryFile.Entry(at: stamp - 7_200, line: "Received file budget.xlsx · 88 KB"),
        ]
        model.shown = model.activity.map { HistoryWords.row(line: $0.line, at: $0.at) }
        model.texts.replace([
            StageFive.Sms(id: "c1", address: "+15551212", body: "On my way, see you at 7", incoming: true, sim: 0, at: nowMs - 60_000),
            StageFive.Sms(id: "c2", address: "+15551212", body: "Great, table is booked", incoming: false, sim: 0, at: nowMs - 30_000),
            StageFive.Sms(id: "c3", address: "+15559876", body: "Your parcel arrives today", incoming: true, sim: 0, at: nowMs - 3_600_000),
            StageFive.Sms(id: "c4", address: "+15550001", body: "Code for the gate is in the email", incoming: true, sim: 0, at: nowMs - 90_000_000),
        ])
        model.clipHistoryOn = true
        model.clipboardMode = "auto"
        model.clips = [
            StageFour.Clip(id: "c-1", text: "https://bridgelink.app/help", pinned: true, at: nowMs - 60_000),
            StageFour.Clip(id: "c-2", text: "Meeting notes: ship 1.3 on Friday", pinned: false, at: nowMs - 600_000),
            StageFour.Clip(id: "c-3", text: "+1 555 0100", pinned: false, at: nowMs - 7_200_000),
        ]
        model.photosOn = true
        model.phonePhotos = (1...12).map { PhonePhoto(id: "c\($0)", name: "Photo \($0)", thumb: ShotBook.tile()) }
        model.folderOn = true
        model.folderPaused = false
        model.folderPath = "/Users/you/BridgeLink Shared"
        for tab in DeskTab.allCases {
            try saveWindow(model, tab, "mac-c-\(tab.rawValue).png", folder, .light, width: 1280, height: 800, scale: 2)
        }
        try saveWindow(model, .home, "mac-c-home-dark.png", folder, .dark, width: 1280, height: 800, scale: 2)
        try saveWindow(model, .settings, "mac-c-settings-dark.png", folder, .dark, width: 1280, height: 800, scale: 2)
        try saveImage(PopoverView(model: model).frame(width: 360), "mac-c-popover.png", folder, .light)
    }

    private static func tile() -> Data {
        let image = NSImage(size: NSSize(width: 32, height: 32))
        image.lockFocus()
        NSColor(calibratedRed: 0.25, green: 0.55, blue: 0.45, alpha: 1).setFill()
        NSRect(x: 0, y: 0, width: 32, height: 32).fill()
        image.unlockFocus()
        guard let tiff = image.tiffRepresentation,
              let rep = NSBitmapImageRep(data: tiff),
              let png = rep.representation(using: .png, properties: [:]) else { return Data() }
        return png
    }

    @MainActor
    private static func writePNG(_ image: NSImage, _ url: URL) throws {
        guard let tiff = image.tiffRepresentation,
              let rep = NSBitmapImageRep(data: tiff),
              let png = rep.representation(using: .png, properties: [:]),
              !png.isEmpty else {
            throw CocoaError(.fileWriteUnknown)
        }
        try png.write(to: url)
    }
}

/// Titled windows are normally pulled back onto the screen. The shots need the exact off-screen size (Settings is 1400 pt tall).
private final class ShotWindow: NSWindow {
    override func constrainFrameRect(_ frameRect: NSRect, to screen: NSScreen?) -> NSRect {
        frameRect
    }
}
