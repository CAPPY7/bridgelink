import SwiftUI
import BridgeLinkCore

enum DeskTab: String, CaseIterable, Identifiable, Equatable {
    // Same order as the sidebar, so the arrow keys walk it top to bottom.
    case home, notifications, messages, files, clipboard, shared, mirror, webcam, photos, devices, settings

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

/// The main window. Always dark. The menu bar stays a short panel.
struct DeskWindow: View {
    @EnvironmentObject private var model: LinkModel
    @State private var tab: DeskTab
    @FocusState private var sidebarFocused: Bool

    init(tab: DeskTab = .home) {
        _tab = State(initialValue: tab)
    }

    var body: some View {
        HStack(spacing: 0) {
            sidebar
            DeskDetail(tab: $tab)
        }
        .frame(minWidth: 980, minHeight: 640)
        .overlay(alignment: .bottom) { ToastView(store: model.toast) }
        .background(Theme.window)
        .preferredColorScheme(.dark)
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
        VStack(alignment: .leading, spacing: 2) {
            HStack(spacing: 10) {
                RoundedRectangle(cornerRadius: 7, style: .continuous)
                    .fill(Theme.accent)
                    .frame(width: 26, height: 26)
                    .overlay(
                        Image(systemName: "link")
                            .font(.system(size: 13, weight: .bold))
                            .foregroundStyle(Theme.onAccent)
                    )
                Text("BridgeLink")
                    .font(Theme.brand)
                    .foregroundStyle(Theme.text)
            }
            .padding(.horizontal, 10)
            .padding(.top, 8)
            .padding(.bottom, 14)
            .accessibilityElement(children: .combine)
            .accessibilityLabel("BridgeLink")

            // Connect matches the design exactly. Photos is a real feature the design does not show; it sits in
            // Tools where the design has Automations (not built: there is nothing for it to open yet).
            sideGroup("Connect", [.home, .notifications, .messages, .files, .clipboard])
            sideGroup("Tools", [.shared, .mirror, .webcam, .photos])
            sideGroup("System", [.devices, .settings])
            Spacer(minLength: 0)
        }
        .padding(.horizontal, 12)
        .padding(.top, 18)
        .padding(.bottom, 12)
        .frame(width: 232)
        .frame(maxHeight: .infinity, alignment: .top)
        .background(Theme.sidebar)
        .overlay(alignment: .trailing) {
            Rectangle().fill(Theme.sidebarDivider).frame(width: 1)
        }
        .focusable()
        .focused($sidebarFocused)
        .onMoveCommand { direction in
            if direction == .up { move(-1) }
            if direction == .down { move(1) }
        }
        .onAppear { sidebarFocused = true }
        .accessibilityElement(children: .contain)
    }

    private func sideGroup(_ title: String, _ tabs: [DeskTab]) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(title)
                .font(Theme.section)
                .tracking(0.8)
                .textCase(.uppercase)
                .foregroundStyle(Theme.secondary)
                .padding(.leading, 10)
                .padding(.top, 14)
                .padding(.bottom, 4)
                .accessibilityAddTraits(.isHeader)
            ForEach(tabs) { item in
                sideRow(item)
            }
        }
    }

    private func sideRow(_ item: DeskTab) -> some View {
        let on = tab == item
        return Button {
            tab = item
        } label: {
            HStack(spacing: 10) {
                Image(systemName: item.symbol)
                    .font(.system(size: 15))
                    .frame(width: 18)
                Text(item.title)
                    .font(Theme.sidebarFont)
                Spacer(minLength: 0)
            }
            .foregroundStyle(on ? Theme.text : Theme.sidebarItem)
            .padding(.horizontal, 10)
            .frame(height: 38)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(on ? Theme.selected : Color.clear)
            .clipShape(RoundedRectangle(cornerRadius: 8, style: .continuous))
            // The whole row is clickable, not only the icon and the words.
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .help(item.title)
        .accessibilityLabel(item.title)
        .accessibilityAddTraits(on ? AccessibilityTraits.isSelected : [])
    }

    private func move(_ delta: Int) {
        let items = DeskTab.allCases
        guard let index = items.firstIndex(of: tab) else { return }
        let next = min(items.count - 1, max(0, index + delta))
        tab = items[next]
    }

    private var shortcutKeys: some View {
        HStack {
            ForEach(Array(ShortcutMap.order.enumerated()), id: \.offset) { index, name in
                Button(name) {
                    if let next = DeskTab(rawValue: name) { tab = next }
                }
                .keyboardShortcut(KeyEquivalent(Character("\(index + 1)")), modifiers: .command)
                .opacity(0)
                .frame(width: 0, height: 0)
            }
            Button("Search") {
                model.searchFocus = false
                model.searchFocus = true
            }
                .keyboardShortcut("f", modifiers: .command)
                .opacity(0)
                .frame(width: 0, height: 0)
            Button("Send note") { model.sendNoteOrLink() }
                .keyboardShortcut(.return, modifiers: .command)
                .opacity(0)
                .frame(width: 0, height: 0)
        }
    }
}

extension Notification.Name {
    static let bridgePage = Notification.Name("app.bridgelink.page")
}
