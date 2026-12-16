import SwiftUI
import AppKit
import BridgeLinkCore

enum DeskTab: String, CaseIterable, Identifiable, Equatable {
    // Command-1 to Command-9 stay on ShortcutMap. This list is the sidebar, top to bottom.
    case home, notifications, messages, files, clipboard, shared, mirror, webcam, photos, devices, settings

    static let sidebarOrder: [DeskTab] = [
        .home, .devices, .notifications,
        .mirror, .webcam, .photos,
        .files, .clipboard, .shared,
        .messages, .settings,
    ]

    var id: String { rawValue }

    /// Round feedback2: Shared Folder is hidden until SharedFolderGate.on is true again.
    var visible: Bool { self != .shared || SharedFolderGate.on }

    static func shown(_ tabs: [DeskTab]) -> [DeskTab] { tabs.filter(\.visible) }

    var title: String {
        switch self {
        case .home: return "Home"
        case .notifications: return "Notifications"
        case .messages: return "Messages"
        case .files: return "Files"
        case .photos: return "Photos"
        case .clipboard: return "Clipboard"
        case .shared: return "Shared Folder"
        case .mirror: return "Mirror"
        case .webcam: return "Webcam"
        case .devices: return "Devices"
        case .settings: return "Settings"
        }
    }

    var symbol: String {
        switch self {
        case .home: return "house"
        case .notifications: return "bell"
        case .messages: return "message"
        case .files: return "folder"
        case .photos: return "photo"
        case .clipboard: return "list.clipboard"
        case .shared: return "folder.badge.gearshape"
        case .mirror: return "rectangle.on.rectangle"
        case .webcam: return "web.camera"
        case .devices: return "iphone.gen3"
        case .settings: return "gearshape"
        }
    }
}

/// Sidebar row used by the split view. The whole row is the hit target.
struct DeskSideRow: View {
    static let hit = Theme.hit

    let title: String
    let symbol: String
    let selected: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: Theme.s10) {
                Image(systemName: symbol)
                    .font(Theme.sidebarFont)
                    .foregroundStyle(selected ? Theme.selectedText : Theme.secondary)
                    .frame(width: Theme.s20)
                Text(title)
                    .font(Theme.sidebarFont)
                    .foregroundStyle(selected ? Theme.selectedText : Theme.sidebarItem)
                Spacer(minLength: Theme.s0)
            }
            .padding(.horizontal, Theme.s10)
            .frame(maxWidth: .infinity, minHeight: Theme.sideRow, alignment: .leading)
            .background(
                RoundedRectangle(cornerRadius: Theme.radiusM, style: .continuous)
                    .fill(selected ? Theme.selected : Color.clear)
            )
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        // No .help tooltip: the row already shows its name, and the tooltip looked like a second
        // "Webcam" row under the pointer (round feedback2).
        .accessibilityLabel(title)
        .accessibilityAddTraits(selected ? AccessibilityTraits.isSelected : [])
    }
}

/// The main window. The model is passed in once. The shell does not observe every store.
struct DeskWindow: View {
    let model: LinkModel
    @State private var tab: DeskTab?
    @State private var columnVisibility = NavigationSplitViewVisibility.all

    init(model: LinkModel, tab: DeskTab = .home) {
        self.model = model
        _tab = State(initialValue: tab)
    }

    private var page: DeskTab { tab ?? .home }

    var body: some View {
        NavigationSplitView(columnVisibility: $columnVisibility) {
            DeskSidebar(tab: $tab, session: model.session)
        } detail: {
            DeskDetail(model: model, tab: Binding(get: { page }, set: { tab = $0 }))
                .toolbar { toolbar }
        }
        .frame(minWidth: Theme.windowMinW, minHeight: Theme.windowMinH)
        .overlay(alignment: .bottom) { ToastView(store: model.toast) }
        .background(Theme.window)
        .tint(Theme.accent)
        .bridgeDrop(model)
        .onChange(of: tab) { _ in
            let mark = PerfMark.begin("page")
            PerfMark.end("page", mark)
        }
        .onReceive(NotificationCenter.default.publisher(for: .bridgePage)) { note in
            guard let raw = note.object as? String, let next = DeskTab(rawValue: raw), next.visible else { return }
            tab = next
        }
        .onReceive(NotificationCenter.default.publisher(for: .bridgeFind)) { _ in
            model.searchFocus = false
            model.searchFocus = true
        }
        .onReceive(NotificationCenter.default.publisher(for: .bridgeSend)) { _ in
            model.sendNoteOrLink()
        }
        .onReceive(NotificationCenter.default.publisher(for: .bridgeClose)) { _ in
            NSApp.keyWindow?.close()
        }
    }

    @ToolbarContentBuilder private var toolbar: some ToolbarContent {
        ToolbarItem(placement: .primaryAction) {
            switch page {
            // Messages and Photos have their own Refresh button on the page. A second one in the
            // title bar was a duplicate (round feedback2).
            case .notifications:
                Button("Refresh") { model.reloadNotes() }.help("Refresh notifications")
            default:
                EmptyView()
            }
        }
    }
}

/// Sidebar alone, so a timing test does not also build the detail pane.
/// A plain stack of rows (not a List), so the selected row is the design's mint pill, not the system highlight.
struct DeskSidebar: View {
    @Binding var tab: DeskTab?
    @ObservedObject var session: LinkSessionStore
    @FocusState private var sidebarFocused: Bool

    private var page: DeskTab { tab ?? .home }

    var body: some View {
        VStack(alignment: .leading, spacing: Theme.s0) {
            brand
            ScrollView {
                VStack(alignment: .leading, spacing: Theme.s12) {
                    group("Phone", [.home, .devices, .notifications])
                    group("Media", [.mirror, .webcam, .photos])
                    group("Files", DeskTab.shown([.files, .clipboard, .shared]))
                    group("Messages", [.messages])
                    group("Settings", [.settings])
                }
                .padding(.horizontal, Theme.s10)
                .padding(.bottom, Theme.s12)
            }
            LinkToolbar(session: session)
                .padding(.horizontal, Theme.s20)
                .padding(.vertical, Theme.s12)
                .frame(maxWidth: .infinity, alignment: .leading)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        .background(Theme.sidebar)
        .navigationSplitViewColumnWidth(min: Theme.sidebarMin, ideal: Theme.sidebarIdeal, max: Theme.sidebarMax)
        .navigationTitle("BridgeLink")
        .focusable()
        .focused($sidebarFocused)
        // The arrow keys still move between pages, but no blue focus ring is drawn around the
        // whole sidebar (the "blue line" in the owner's photos).
        .modifier(NoFocusRing())
        .onMoveCommand { direction in
            if direction == .up { move(-1) }
            if direction == .down { move(1) }
        }
        .onAppear { sidebarFocused = true }
        .accessibilityElement(children: .contain)
        .accessibilityLabel("Pages")
    }

    private var brand: some View {
        HStack(spacing: Theme.s8) {
            Image(nsImage: NSApplication.shared.applicationIconImage ?? NSImage())
                .resizable()
                .interpolation(.none)
                .frame(width: 26, height: 26)
                .clipShape(RoundedRectangle(cornerRadius: 7, style: .continuous))
                .accessibilityHidden(true)
            Text("BridgeLink")
                .font(Theme.brand)
                .foregroundStyle(Theme.text)
        }
        .padding(.horizontal, Theme.s20)
        .padding(.top, Theme.s8)
        .padding(.bottom, Theme.s14)
    }

    private func group(_ name: String, _ tabs: [DeskTab]) -> some View {
        VStack(alignment: .leading, spacing: Theme.s2) {
            Text(name.uppercased())
                .font(Theme.section)
                .kerning(0.8)
                .foregroundStyle(Theme.faint)
                .padding(.horizontal, Theme.s10)
                .padding(.bottom, Theme.s4)
                .accessibilityAddTraits(.isHeader)
                .accessibilityLabel(name)
            ForEach(tabs) { item in
                DeskSideRow(title: item.title, symbol: item.symbol, selected: page == item) {
                    tab = item
                }
            }
        }
    }

    private func move(_ delta: Int) {
        let items = DeskTab.shown(DeskTab.sidebarOrder)
        guard let index = items.firstIndex(of: page) else { return }
        let next = min(items.count - 1, max(0, index + delta))
        tab = items[next]
    }
}

extension Notification.Name {
    static let bridgePage = Notification.Name("app.bridgelink.page")
    static let bridgeFind = Notification.Name("app.bridgelink.find")
    static let bridgeSend = Notification.Name("app.bridgelink.send")
    static let bridgeClose = Notification.Name("app.bridgelink.close")
}

/// Link line on every page. Observes the session store, not the whole model.
struct LinkToolbar: View {
    @ObservedObject var session: LinkSessionStore

    var body: some View {
        label
    }

    private var label: some View {
        let line = MacLinkFace.line(session.phase, host: session.chosenAddress, port: session.listenPort, paired: session.phoneList.count)
        let look = MacLinkFace.look(session.phase, paired: session.phoneList.count)
        var words = MacLinkFace.label(look)
        if case .paired(let name) = session.phase { words += " · " + name }
        return HStack(spacing: Theme.s8) {
            Circle()
                .fill(color(look))
                .frame(width: 7, height: 7)
                .accessibilityHidden(true)
            Text(words)
                .font(Theme.caption)
                .foregroundStyle(color(look))
                .lineLimit(1)
        }
        .accessibilityElement(children: .ignore)
        .accessibilityAddTraits(.updatesFrequently)
        .accessibilityLabel(line)
    }

    private func color(_ look: MacLinkFace.Look) -> Color {
        switch look {
        case .connected: return Theme.connected
        case .failed: return Theme.failed
        case .connecting: return Theme.warning
        case .disconnected, .notPaired: return Theme.secondary
        }
    }
}

/// Hides the system focus ring (macOS 14 and later). macOS 13 has no switch for it.
struct NoFocusRing: ViewModifier {
    func body(content: Content) -> some View {
        if #available(macOS 14.0, *) {
            content.focusEffectDisabled()
        } else {
            content
        }
    }
}
