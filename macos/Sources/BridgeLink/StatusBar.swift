import AppKit
import Combine
import SwiftUI
import UserNotifications

/// The menu-bar icon is the drop target. A click opens the panel.
@MainActor
final class MenuHost: NSObject, NSWindowDelegate {
    let model: LinkModel
    private let popover = NSPopover()
    private let item = NSStatusBar.system.statusItem(withLength: NSStatusItem.squareLength)
    private var bag = Set<AnyCancellable>()
    private var globalMonitor: Any?
    private var desk: NSWindow?
    private var setup: NSWindow?

    init(model: LinkModel) {
        self.model = model
        super.init()
        model.openWindow = { [weak self] in self?.openDesk() }
        model.openSetup = { [weak self] in self?.presentSetup() }
        model.closeSetup = { [weak self] in self?.setup?.close() }
        let host = FirstClickController(rootView: PopoverView(model: model))
        popover.contentSize = NSSize(width: 360, height: 560)
        popover.behavior = .transient
        popover.contentViewController = host
        if let button = item.button {
            let image = NSImage(systemSymbolName: "link", accessibilityDescription: "BridgeLink")
            image?.isTemplate = true
            button.image = image
            button.toolTip = "BridgeLink"
            button.target = self
            button.action = #selector(toggleFromButton)
            let cover = DropCover(frame: button.bounds)
            cover.autoresizingMask = [.width, .height]
            cover.onFiles = { [weak self] urls in
                self?.model.sendDropped(urls)
            }
            button.addSubview(cover)
        }
        model.session.$phase.receive(on: DispatchQueue.main).sink { [weak self] phase in
            let paired: Bool
            if case .paired = phase { paired = true } else { paired = false }
            self?.item.button?.appearsDisabled = !paired
        }.store(in: &bag)
        NSEvent.addLocalMonitorForEvents(matching: .keyDown) { [weak self] event in
            if event.keyCode == 53, self?.popover.isShown == true {
                self?.popover.performClose(nil)
                return nil
            }
            if Self.quickDrop(event) {
                self?.toggle()
                return nil
            }
            return event
        }
        globalMonitor = NSEvent.addGlobalMonitorForEvents(matching: .keyDown) { [weak self] event in
            if Self.quickDrop(event) {
                Task { @MainActor in self?.toggle() }
            }
        }
    }

    @objc func toggleFromButton() {
        toggle()
    }

    func applyBatteryTitle() {
        let show = model.menuBattery
        item.length = show ? NSStatusItem.variableLength : NSStatusItem.squareLength
        guard let button = item.button else { return }
        if !show {
            button.title = ""
            return
        }
        let digits = model.phoneBattery.filter { $0.isNumber }
        button.title = digits.isEmpty ? "" : " \(digits)%"
    }

    func toggle() {
        guard let button = item.button else { return }
        if popover.isShown {
            popover.performClose(nil)
        } else {
            // A menu-bar app is not active. Without this the first click in the panel only activates it.
            NSApp.activate(ignoringOtherApps: true)
            popover.show(relativeTo: button.bounds, of: button, preferredEdge: .minY)
            popover.contentViewController?.view.window?.makeKey()
        }
    }

    func presentSetupIfNeeded() {
        if UserDefaults.standard.bool(forKey: "didFinishSetup") { return }
        presentSetup()
    }

    func presentSetup() {
        if setup == nil {
            let host = FirstClickController(rootView: FirstRunView(model: model))
            let window = NSWindow(contentViewController: host)
            window.title = "Set up BridgeLink"
            window.setContentSize(NSSize(width: 480, height: 340))
            window.styleMask = [.titled, .closable]
            window.isReleasedWhenClosed = false
            window.level = .floating
            window.center()
            setup = window
        }
        NSApp.setActivationPolicy(.regular)
        setup?.makeKeyAndOrderFront(nil)
        NSApp.activate(ignoringOtherApps: true)
    }

    func openDesk() {
        if desk == nil {
            let host = FirstClickController(rootView: DeskWindow(model: model))
            let window = NSWindow(contentViewController: host)
            window.title = "BridgeLink"
            let size = WindowMemory.restore()
            window.contentMinSize = NSSize(width: Theme.windowMinW, height: Theme.windowMinH)
            window.contentMaxSize = NSSize(width: Theme.windowMaxW, height: Theme.windowMaxH)
            window.setContentSize(NSSize(width: size.width, height: size.height))
            window.styleMask = [.titled, .closable, .miniaturizable, .resizable]
            window.isReleasedWhenClosed = false
            window.delegate = self
            if let screen = NSScreen.main {
                let fitted = WindowMemory.fit(size, into: screen.visibleFrame.size)
                window.setContentSize(NSSize(width: fitted.width, height: fitted.height))
            }
            window.center()
            desk = window
        }
        // A window left partly off the screen (or moved from a bigger display) comes back fully into view.
        if let window = desk, let screen = window.screen ?? NSScreen.main, !screen.visibleFrame.contains(window.frame) {
            let fitted = WindowMemory.fit(window.contentLayoutRect.size, into: screen.visibleFrame.size)
            window.setContentSize(NSSize(width: fitted.width, height: fitted.height))
            window.setFrame(window.constrainFrameRect(window.frame, to: screen), display: false)
            if !screen.visibleFrame.contains(window.frame) { window.center() }
        }
        NSApp.setActivationPolicy(.regular)
        desk?.makeKeyAndOrderFront(nil)
        NSApp.activate(ignoringOtherApps: true)
    }

    func windowWillClose(_ notification: Notification) {
        if let window = notification.object as? NSWindow, window === desk {
            let size = window.contentLayoutRect.size
            WindowMemory.save(width: size.width, height: size.height)
        }
        NSApp.setActivationPolicy(.accessory)
    }

    func windowDidEndLiveResize(_ notification: Notification) {
        guard let window = notification.object as? NSWindow, window === desk else { return }
        let size = window.contentLayoutRect.size
        WindowMemory.save(width: size.width, height: size.height)
    }

    private static func quickDrop(_ event: NSEvent) -> Bool {
        event.modifierFlags.contains(.command)
            && event.modifierFlags.contains(.shift)
            && event.charactersIgnoringModifiers?.lowercased() == "d"
    }
}

/// SwiftUI host that takes the first click. A plain NSHostingView drops the click that only
/// brings an inactive window forward, so buttons needed a second (or third) click.
final class FirstClickHostingView<Content: View>: NSHostingView<Content> {
    override func acceptsFirstMouse(for event: NSEvent?) -> Bool { true }
}

final class FirstClickController<Content: View>: NSViewController {
    let hosting: FirstClickHostingView<Content>

    init(rootView: Content) {
        hosting = FirstClickHostingView(rootView: rootView)
        super.init(nibName: nil, bundle: nil)
    }

    required init?(coder: NSCoder) {
        return nil
    }

    override func loadView() {
        view = hosting
    }
}

/// Covers the status icon so dropped files go to the paired phone.
final class DropCover: NSView {
    var onFiles: (([URL]) -> Void)?

    override init(frame frameRect: NSRect) {
        super.init(frame: frameRect)
        registerForDraggedTypes([.fileURL])
    }

    required init?(coder: NSCoder) {
        return nil
    }

    override func draggingEntered(_ sender: NSDraggingInfo) -> NSDragOperation { .copy }

    override func hitTest(_ point: NSPoint) -> NSView? {
        nil
    }

    override func performDragOperation(_ sender: NSDraggingInfo) -> Bool {
        let urls = sender.draggingPasteboard.readObjects(forClasses: [NSURL.self], options: nil) as? [URL] ?? []
        if urls.isEmpty { return false }
        onFiles?(urls)
        return true
    }
}

@MainActor
final class AppDelegate: NSObject, NSApplicationDelegate, UNUserNotificationCenterDelegate {
    let model = LinkModel()
    private var menu: MenuHost?

    func applicationDidFinishLaunching(_ notification: Notification) {
        if let raw = ProcessInfo.processInfo.environment["BRIDGELINK_SHOTS"] {
            do {
                try ShotBook.write(model: model, to: URL(fileURLWithPath: raw, isDirectory: true))
            } catch {
                fputs("shots failed\n", stderr)
                exit(1)
            }
            exit(0)
        }
        menu = MenuHost(model: model)
        model.onStatus = { [weak menu] in menu?.applyBatteryTitle() }
        menu?.presentSetupIfNeeded()
        UNUserNotificationCenter.current().delegate = self
        NSApp.servicesProvider = self
        NSUpdateDynamicServices()
        model.startClipboardWatch()
        model.startHistoryPrune()
        model.drainShareQueue()
    }

    func applicationDidBecomeActive(_ notification: Notification) {
        model.drainShareQueue()
    }

    @objc func sendToPhone(_ pboard: NSPasteboard, userData: String, error: AutoreleasingUnsafeMutablePointer<NSString?>) {
        let urls = pboard.readObjects(forClasses: [NSURL.self], options: [.urlReadingFileURLsOnly: true]) as? [URL] ?? []
        if !urls.isEmpty {
            model.fileCancel.on = false
            for url in urls { model.sendFile(url) }
            return
        }
        if let text = pboard.string(forType: .string), !text.isEmpty {
            model.draft = text
            model.sendDraft()
            return
        }
        error.pointee = "Choose a file or some text" as NSString
    }

    func userNotificationCenter(_ center: UNUserNotificationCenter, willPresent notification: UNNotification, withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void) {
        completionHandler([.banner, .sound])
    }

    func userNotificationCenter(_ center: UNUserNotificationCenter, didReceive response: UNNotificationResponse, withCompletionHandler completionHandler: @escaping () -> Void) {
        let path = response.notification.request.content.userInfo["path"] as? String ?? ""
        let url = URL(fileURLWithPath: path)
        if response.actionIdentifier == "reply",
           let typed = response as? UNTextInputNotificationResponse {
            let key = response.notification.request.content.userInfo["key"] as? String ?? ""
            model.replyFromBanner(key, typed.userText)
        } else if response.actionIdentifier == MacAlert.removeAction {
            // "Remove this phone" on the New phone paired banner.
            let device = response.notification.request.content.userInfo[MacAlert.deviceKey] as? String ?? ""
            if !device.isEmpty { model.forgetSaved(device) }
        } else if response.actionIdentifier == "decline" {
            let key = response.notification.request.content.userInfo["key"] as? String ?? ""
            model.declineCall(key)
        } else if response.actionIdentifier == "open" || response.actionIdentifier == UNNotificationDefaultActionIdentifier {
            if !path.isEmpty { NSWorkspace.shared.open(url) }
            if path.isEmpty, (response.notification.request.content.userInfo["desk"] as? String) == "1" {
                // "Your phone is sharing its screen" and similar banners open the window.
                model.showDesk()
            }
        } else if response.actionIdentifier == "finder", !path.isEmpty {
            NSWorkspace.shared.activateFileViewerSelecting([url])
        }
        completionHandler()
    }
}
