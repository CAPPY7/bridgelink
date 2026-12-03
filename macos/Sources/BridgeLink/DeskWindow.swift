import SwiftUI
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
        case .messages: return "bubble.left"
        case .files: return "folder"
        case .photos: return "photo"
        case .clipboard: return "clipboard"
        case .shared: return "externaldrive"
        case .mirror: return "display"
        case .webcam: return "video"
        case .devices: return "iphone"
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
            HStack(spacing: Theme.s8) {
                Image(systemName: symbol)
                    .font(Theme.cardTitle)
                    .frame(width: Theme.s16)
                Text(title)
                    .font(Theme.sidebarFont)
                Spacer(minLength: Theme.s0)
            }
            .foregroundStyle(selected ? Theme.text : Theme.sidebarItem)
            .padding(.horizontal, Theme.s8)
            .frame(maxWidth: .infinity, minHeight: Self.hit, alignment: .leading)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .help(title)
        .accessibilityLabel(title)
        .accessibilityAddTraits(selected ? AccessibilityTraits.isSelected : [])
    }
}

/// The main window. Sidebar sections follow the design record. The menu bar stays a short panel.
struct DeskWindow: View {
    @EnvironmentObject private var model: LinkModel
    @State private var tab: DeskTab?
    @State private var columnVisibility = NavigationSplitViewVisibility.all
    @FocusState private var sidebarFocused: Bool

    init(tab: DeskTab = .home) {
        _tab = State(initialValue: tab)
    }

    private var page: DeskTab { tab ?? .home }

    var body: some View {
        NavigationSplitView(columnVisibility: $columnVisibility) {
            sidebar
        } detail: {
            DeskDetail(model: model, tab: Binding(get: { page }, set: { tab = $0 }))
                .toolbar { toolbar }
        }
        .frame(minWidth: Theme.windowMinW, minHeight: Theme.windowMinH)
        .overlay(alignment: .bottom) { ToastView(store: model.toast) }
        .background(Theme.window)
        .tint(Theme.accent)
        .bridgeDrop(model)
        .animation(.easeInOut(duration: 0.18), value: tab)
        .onChange(of: tab) { _ in
            let mark = PerfMark.begin("page")
            PerfMark.end("page", mark)
        }
        .onReceive(NotificationCenter.default.publisher(for: .bridgePage)) { note in
            guard let raw = note.object as? String, let next = DeskTab(rawValue: raw) else { return }
            tab = next
        }
        .background(shortcutKeys)
    }

    private var sidebar: some View {
        List(selection: $tab) {
            Section("Phone") { rows([.home, .devices, .notifications]) }
            Section("Media") { rows([.mirror, .webcam, .photos]) }
            Section("Files") { rows([.files, .clipboard, .shared]) }
            Section("Messages") { rows([.messages]) }
            Section("Settings") { rows([.settings]) }
        }
        .listStyle(.sidebar)
        .scrollContentBackground(.hidden)
        .background(Theme.sidebar)
        .navigationSplitViewColumnWidth(min: Theme.sidebarMin, ideal: Theme.sidebarIdeal, max: Theme.sidebarMax)
        .navigationTitle("BridgeLink")
        .focusable()
        .focused($sidebarFocused)
        .onMoveCommand { direction in
            if direction == .up { move(-1) }
            if direction == .down { move(1) }
        }
        .onAppear { sidebarFocused = true }
        .accessibilityElement(children: .contain)
    }

    private func rows(_ tabs: [DeskTab]) -> some View {
        ForEach(tabs) { item in
            DeskSideRow(title: item.title, symbol: item.symbol, selected: page == item) {
                tab = item
            }
            .tag(item)
            .listRowBackground(page == item ? Theme.selected : Color.clear)
        }
    }

    private func move(_ delta: Int) {
        let items = DeskTab.sidebarOrder
        guard let index = items.firstIndex(of: page) else { return }
        let next = min(items.count - 1, max(0, index + delta))
        tab = items[next]
    }

    @ToolbarContentBuilder private var toolbar: some ToolbarContent {
        ToolbarItem(placement: .primaryAction) {
            switch page {
            case .messages:
                Button("Refresh") { model.askSms() }.help("Refresh messages")
            case .photos:
                Button("Refresh") { model.askPhotos(0) }.help("Refresh photos")
            case .notifications:
                Button("Refresh") { model.reloadNotes() }.help("Refresh notifications")
            default:
                EmptyView()
            }
        }
    }

    private var shortcutKeys: some View {
        HStack {
            ForEach(Array(ShortcutMap.order.enumerated()), id: \.offset) { index, name in
                Button(name) {
                    if let next = DeskTab(rawValue: name) { tab = next }
                }
                .keyboardShortcut(KeyEquivalent(Character("\(index + 1)")), modifiers: .command)
                .opacity(0)
                .frame(width: Theme.s0, height: Theme.s0)
            }
            Button("Search") {
                model.searchFocus = false
                model.searchFocus = true
            }
                .keyboardShortcut("f", modifiers: .command)
                .opacity(0)
                .frame(width: Theme.s0, height: Theme.s0)
            Button("Send note") { model.sendNoteOrLink() }
                .keyboardShortcut(.return, modifiers: .command)
                .opacity(0)
                .frame(width: Theme.s0, height: Theme.s0)
        }
    }
}

extension Notification.Name {
    static let bridgePage = Notification.Name("app.bridgelink.page")
}
