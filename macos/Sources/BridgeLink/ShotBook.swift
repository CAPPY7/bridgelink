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
        model.messages = [StageFive.Sms(id: "1", address: "+15551212", body: "On my way", incoming: true, sim: 0, at: 5)]
        model.folderOn = true
        model.folderPath = "BridgeLink Shared"
        model.trackpadOn = true
        model.six.mirrorStatus = "Waiting for the phone to allow the screen"
        model.six.camStatus = "The phone camera shows here."
        model.six.quality = "medium"
        try saveImage(PopoverView().environmentObject(model).frame(width: 360), "mac-popover.png", folder, .light)
        try saveImage(PopoverView().environmentObject(model).frame(width: 360), "mac-popover-dark.png", folder, .dark)
        for tab in DeskTab.allCases {
            try saveWindow(model, tab, "mac-\(tab.rawValue).png", folder, .light)
        }
        try saveWindow(model, .home, "mac-home-dark.png", folder, .dark)
        try saveDesignShots(model, folder)
    }

    @MainActor
    private static func saveImage<V: View>(_ view: V, _ name: String, _ folder: URL, _ scheme: ColorScheme) throws {
        let renderer = ImageRenderer(content: view.environment(\.colorScheme, scheme))
        renderer.scale = 2
        guard let image = renderer.nsImage else { throw CocoaError(.fileWriteUnknown) }
        try writePNG(image, folder.appendingPathComponent(name))
    }

    /// NavigationSplitView does not draw in ImageRenderer, so the window is shown off to the side.
    @MainActor
    private static func saveWindow(_ model: LinkModel, _ tab: DeskTab, _ name: String, _ folder: URL, _ scheme: ColorScheme) throws {
        let view = DeskWindow(tab: tab)
            .environmentObject(model)
            .environment(\.colorScheme, scheme)
            .frame(width: 980, height: 640)
        let host = NSHostingView(rootView: view)
        host.frame = NSRect(x: 0, y: 0, width: 980, height: 640)
        let window = NSWindow(
            contentRect: NSRect(x: 0, y: 0, width: 980, height: 640),
            styleMask: [.titled, .closable, .miniaturizable, .resizable],
            backing: .buffered,
            defer: false
        )
        window.title = "BridgeLink"
        window.appearance = NSAppearance(named: scheme == .dark ? .darkAqua : .aqua)
        window.contentView = host
        window.setFrameOrigin(NSPoint(x: -4000, y: -4000))
        window.orderFrontRegardless()
        host.layoutSubtreeIfNeeded()
        for _ in 0..<8 {
            RunLoop.current.run(mode: .default, before: Date().addingTimeInterval(0.05))
        }
        host.layoutSubtreeIfNeeded()
        guard let rep = host.bitmapImageRepForCachingDisplay(in: host.bounds) else {
            window.close()
            throw CocoaError(.fileWriteUnknown)
        }
        host.cacheDisplay(in: host.bounds, to: rep)
        guard let png = rep.representation(using: .png, properties: [:]), !png.isEmpty else {
            window.close()
            throw CocoaError(.fileWriteUnknown)
        }
        try png.write(to: folder.appendingPathComponent(name))
        window.close()
    }

    /// Design shots use ImageRenderer. The sidebar is a plain HStack, so it draws without a window.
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
        model.messages = []
        model.trackpadOn = false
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
            (.settings, "mac-design-Settings.png", 1400),
        ]
        for page in pages {
            try saveRendered(model, page.0, page.1, folder, 1280, page.2)
        }
    }

    @MainActor
    private static func saveRendered(_ model: LinkModel, _ tab: DeskTab, _ name: String, _ folder: URL, _ width: CGFloat, _ height: CGFloat) throws {
        let view = DeskWindow(tab: tab)
            .environmentObject(model)
            .environment(\.colorScheme, .dark)
            .frame(width: width, height: height)
        let renderer = ImageRenderer(content: view)
        renderer.scale = 2
        renderer.proposedSize = ProposedViewSize(width: width, height: height)
        guard let cg = renderer.cgImage else {
            throw CocoaError(.fileWriteUnknown)
        }
        let rep = NSBitmapImageRep(cgImage: cg)
        guard let png = rep.representation(using: .png, properties: [:]),
              !png.isEmpty else {
            throw CocoaError(.fileWriteUnknown)
        }
        try png.write(to: folder.appendingPathComponent(name))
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
