import AppKit
import BridgeLinkCore
import Foundation
import SwiftUI

enum Theme {
    static func paint(_ hex: String, opacity: Double = 1) -> Color {
        let color = nsPaint(hex)
        return Color(.sRGB, red: Double(color.redComponent), green: Double(color.greenComponent), blue: Double(color.blueComponent), opacity: opacity)
    }

    static func nsPaint(_ hex: String) -> NSColor {
        var raw = hex.trimmingCharacters(in: .whitespacesAndNewlines)
        if raw.hasPrefix("#") { raw.removeFirst() }
        var value: UInt64 = 0
        Scanner(string: raw).scanHexInt64(&value)
        let red = CGFloat((value >> 16) & 0xFF) / 255
        let green = CGFloat((value >> 8) & 0xFF) / 255
        let blue = CGFloat(value & 0xFF) / 255
        return NSColor(srgbRed: red, green: green, blue: blue, alpha: 1)
    }

    private static var colorCache: [String: NSColor] = [:]

    /// One NSColor per hex. The window reads tokens on every layout, so parsing must not run again.
    static func cachedColor(_ hex: String) -> NSColor {
        if let hit = colorCache[hex] { return hit }
        let made = nsPaint(hex)
        colorCache[hex] = made
        return made
    }

    /// Fixed light and dark. The window appearance picks one. No wallpaper colour.
    static func adaptive(_ dark: String, _ light: String) -> Color {
        let darkColor = cachedColor(dark)
        let lightColor = cachedColor(light)
        return Color(nsColor: NSColor(name: nil, dynamicProvider: { appearance in
            appearance.bestMatch(from: [.darkAqua, .aqua]) == .darkAqua ? darkColor : lightColor
        }))
    }

    static let window = adaptive(ThemeTokens.hex.window, ThemeTokens.light.window)
    static let sidebar = adaptive(ThemeTokens.hex.sidebar, ThemeTokens.light.sidebar)
    static let sidebarDivider = adaptive(ThemeTokens.hex.sidebarDivider, ThemeTokens.light.sidebarDivider)
    static let card = adaptive(ThemeTokens.hex.card, ThemeTokens.light.card)
    static let cardBorder = adaptive(ThemeTokens.hex.cardBorder, ThemeTokens.light.cardBorder)
    static let rowDivider = adaptive(ThemeTokens.hex.rowDivider, ThemeTokens.light.rowDivider)
    static let selected = adaptive(ThemeTokens.hex.selected, ThemeTokens.light.selected)
    static let secondaryButton = adaptive(ThemeTokens.hex.secondaryButton, ThemeTokens.light.secondaryButton)
    static let secondaryBorder = adaptive(ThemeTokens.hex.secondaryBorder, ThemeTokens.light.secondaryBorder)
    static let fieldBg = adaptive(ThemeTokens.hex.field, ThemeTokens.light.field)
    static let fieldBorder = adaptive(ThemeTokens.hex.fieldBorder, ThemeTokens.light.fieldBorder)
    static let placeholder = adaptive(ThemeTokens.hex.placeholder, ThemeTokens.light.placeholder)
    static let accent = adaptive(ThemeTokens.hex.accent, ThemeTokens.light.accent)
    static let onAccent = adaptive(ThemeTokens.hex.onAccent, ThemeTokens.light.onAccent)
    static let text = adaptive(ThemeTokens.hex.text, ThemeTokens.light.text)
    static let secondary = adaptive(ThemeTokens.hex.secondary, ThemeTokens.light.secondary)
    static let sidebarItem = adaptive(ThemeTokens.hex.sidebarItem, ThemeTokens.light.sidebarItem)
    static let warning = adaptive(ThemeTokens.hex.warning, ThemeTokens.light.warning)
    static let dangerBorder = adaptive(ThemeTokens.hex.dangerBorder, ThemeTokens.light.dangerBorder)
    static let dangerText = adaptive(ThemeTokens.hex.dangerText, ThemeTokens.light.dangerText)
    static let toggleOff = adaptive(ThemeTokens.hex.toggleOff, ThemeTokens.light.toggleOff)
    static let toggleOn = adaptive(ThemeTokens.hex.toggleOn, ThemeTokens.light.toggleOn)
    static let mirrorBlack = adaptive(ThemeTokens.hex.mirror, ThemeTokens.light.mirror)
    static let qr = adaptive(ThemeTokens.hex.qr, ThemeTokens.light.qr)
    static let drop = adaptive(ThemeTokens.hex.drop, ThemeTokens.light.drop)
    static let connected = adaptive(ThemeTokens.hex.connected, ThemeTokens.light.connected)
    static let failed = adaptive(ThemeTokens.hex.failed, ThemeTokens.light.failed)
    static let knob = adaptive(ThemeTokens.hex.knob, ThemeTokens.light.knob)

    static let hexWindow = ThemeTokens.hex.window
    static let hexSidebar = ThemeTokens.hex.sidebar
    static let hexSidebarDivider = ThemeTokens.hex.sidebarDivider
    static let hexCard = ThemeTokens.hex.card
    static let hexCardBorder = ThemeTokens.hex.cardBorder
    static let hexSelected = ThemeTokens.hex.selected
    static let hexSecondaryButton = ThemeTokens.hex.secondaryButton
    static let hexSecondaryBorder = ThemeTokens.hex.secondaryBorder
    static let hexField = ThemeTokens.hex.field
    static let hexFieldBorder = ThemeTokens.hex.fieldBorder
    static let hexPlaceholder = ThemeTokens.hex.placeholder
    static let hexAccent = ThemeTokens.hex.accent
    static let hexOnAccent = ThemeTokens.hex.onAccent
    static let hexText = ThemeTokens.hex.text
    static let hexSecondary = ThemeTokens.hex.secondary
    static let hexSidebarItem = ThemeTokens.hex.sidebarItem
    static let hexWarning = ThemeTokens.hex.warning
    static let hexDangerBorder = ThemeTokens.hex.dangerBorder
    static let hexDangerText = ThemeTokens.hex.dangerText
    static let hexToggleOff = ThemeTokens.hex.toggleOff
    static let hexToggleOn = ThemeTokens.hex.toggleOn
    static let hexMirror = ThemeTokens.hex.mirror
    static let hexQr = ThemeTokens.hex.qr
    static let hexDrop = ThemeTokens.hex.drop
    static let hexConnected = ThemeTokens.hex.connected
    static let hexFailed = ThemeTokens.hex.failed

    static let pageTitle = Font.system(size: 28, weight: .bold)
    static let statusTitle = Font.system(size: 20, weight: .semibold)
    static let cardTitle = Font.system(size: 15, weight: .semibold)
    static let nowPlaying = Font.system(size: 15, weight: .regular)
    static let sectionTitle = Font.system(size: 15, weight: .semibold)
    static let bigNumber = Font.system(size: 26, weight: .semibold)
    static let pin = Font.system(size: 44, weight: .bold)
    static let body = Font.system(size: 14, weight: .regular)
    static let button = Font.system(size: 14, weight: .medium)
    static let caption = Font.system(size: 12, weight: .regular)
    static let sidebarFont = Font.system(size: 14, weight: .regular)
    static let section = Font.system(size: 11, weight: .medium)
    static let brand = Font.system(size: 15, weight: .bold)
    static let listen = Font.system(size: 13, weight: .regular)
    static let mark = Font.system(size: 13, weight: .bold)
    static let rowTitle = Font.system(size: 16, weight: .semibold)

    static let s0: CGFloat = 0
    static let s4: CGFloat = 4
    static let s8: CGFloat = 8
    static let s12: CGFloat = 12
    static let s16: CGFloat = 16
    static let s24: CGFloat = 24
    static let s32: CGFloat = 32
    static let hit: CGFloat = 28
    static let control: CGFloat = 40
    static let bodyPoint: CGFloat = 16
    static let radiusS: CGFloat = 8
    static let radiusM: CGFloat = 10
    static let radiusL: CGFloat = 14
    static let windowMinW: CGFloat = 800
    static let windowMinH: CGFloat = 500
    static let windowMaxW: CGFloat = 1920
    static let windowMaxH: CGFloat = 1200
    static let sidebarMin: CGFloat = 200
    static let sidebarIdeal: CGFloat = 232
    static let sidebarMax: CGFloat = 280
}

struct ThemePage<Content: View>: View {
    @ViewBuilder var content: () -> Content

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 20) {
                content()
            }
            .padding(.horizontal, 40)
            .padding(.top, 36)
            .padding(.bottom, 40)
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(Theme.window)
    }
}

struct ThemeTitle<Trailing: View>: View {
    let text: String
    @ViewBuilder var trailing: () -> Trailing

    var body: some View {
        HStack(alignment: .center, spacing: 12) {
            Text(text).font(Theme.pageTitle).foregroundStyle(Theme.text)
            Spacer(minLength: 8)
            trailing()
        }
    }
}

struct ThemeCard<Content: View>: View {
    var pad: CGFloat = 18
    var minHeight: CGFloat? = nil
    @ViewBuilder var content: () -> Content

    var body: some View {
        VStack(alignment: .leading, spacing: 12, content: content)
            .padding(pad)
            .frame(maxWidth: .infinity, minHeight: minHeight, alignment: .leading)
            .background(Theme.card)
            .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 14, style: .continuous).stroke(Theme.cardBorder, lineWidth: 1))
    }
}

struct ThemeDivider: View {
    var body: some View {
        Rectangle().fill(Theme.rowDivider).frame(height: 1)
    }
}

struct ThemeSection: View {
    let text: String

    var body: some View {
        Text(text)
            .font(Theme.sectionTitle)
            .foregroundStyle(Theme.text)
    }
}

struct ThemeEmpty: View {
    let title: String
    let line: String
    var height: CGFloat = 178

    var body: some View {
        VStack(spacing: 6) {
            Text(title).font(Theme.cardTitle).foregroundStyle(Theme.text)
            Text(line)
                .font(Theme.caption)
                .foregroundStyle(Theme.secondary)
                .multilineTextAlignment(.center)
        }
        .frame(maxWidth: .infinity)
        .frame(height: height)
        .padding(.horizontal, 18)
        .background(Theme.card)
        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 14, style: .continuous).stroke(Theme.cardBorder, lineWidth: 1))
    }
}

struct ThemeButton: View {
    enum Kind { case accent, secondary, danger }
    enum Preview { case rest, hover, pressed, focused }

    let title: String
    var kind: Kind = .secondary
    var height: CGFloat = Theme.control
    var expands: Bool = false
    var dimmed: Bool = false
    var access: String? = nil
    var enabled: Bool = true
    var loading: Bool = false
    var preview: Preview = .rest
    let action: () -> Void

    init(
        _ title: String,
        kind: Kind = .secondary,
        height: CGFloat = Theme.control,
        expands: Bool = false,
        dimmed: Bool = false,
        access: String? = nil,
        enabled: Bool = true,
        loading: Bool = false,
        preview: Preview = .rest,
        action: @escaping () -> Void
    ) {
        self.title = title
        self.kind = kind
        self.height = height
        self.expands = expands
        self.dimmed = dimmed
        self.access = access
        self.enabled = enabled
        self.loading = loading
        self.preview = preview
        self.action = action
    }

    /// Loading keeps the height the caller asked for. The label stays in the layout.
    static func reservedHeight(asked: CGFloat, loading: Bool) -> CGFloat {
        _ = loading
        return asked
    }

    var body: some View {
        Button(action: action) {
            ZStack {
                Text(title)
                    .font(Theme.button)
                    .foregroundStyle(foreground)
                    .lineLimit(1)
                    .opacity(loading ? 0 : 1)
                if loading {
                    ProgressView().controlSize(.small)
                }
            }
            .fixedSize(horizontal: !expands, vertical: false)
            .padding(.horizontal, Theme.s16)
            .frame(maxWidth: expands ? .infinity : nil)
            .frame(height: Self.reservedHeight(asked: height, loading: loading))
            .background(RoundedRectangle(cornerRadius: Theme.radiusM, style: .continuous).fill(background))
            .overlay(
                RoundedRectangle(cornerRadius: Theme.radiusM, style: .continuous)
                    .stroke(border, lineWidth: kind == .accent ? 0 : 1)
            )
            .overlay(
                RoundedRectangle(cornerRadius: Theme.radiusM, style: .continuous)
                    .stroke(Theme.accent, lineWidth: showFocus ? 2 : 0)
            )
            .overlay(Color.white.opacity(showHover && !showPressed ? 0.10 : 0))
            .contentShape(RoundedRectangle(cornerRadius: Theme.radiusM, style: .continuous))
        }
        .buttonStyle(ThemePressStyle(force: preview == .pressed))
        .disabled(!enabled || loading)
        .opacity((!enabled || dimmed) ? 0.45 : 1)
        .onHover { hovered = $0 }
        .focused($focused)
        .accessibilityLabel(access ?? title)
        .help(access ?? title)
    }

    @State private var hovered = false
    @FocusState private var focused: Bool

    private var showHover: Bool { hovered || preview == .hover }
    private var showPressed: Bool { preview == .pressed }
    private var showFocus: Bool { focused || preview == .focused }

    private var foreground: Color {
        switch kind {
        case .accent: return Theme.onAccent
        case .secondary: return Theme.text
        case .danger: return Theme.dangerText
        }
    }

    private var background: Color {
        switch kind {
        case .accent: return Theme.accent
        case .secondary, .danger: return Theme.secondaryButton
        }
    }

    private var border: Color {
        switch kind {
        case .accent: return Theme.accent
        case .secondary: return Theme.secondaryBorder
        case .danger: return Theme.dangerBorder
        }
    }
}

private struct ThemePressStyle: ButtonStyle {
    var force = false

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .overlay(Color.black.opacity((configuration.isPressed || force) ? 0.12 : 0))
    }
}

/// An AppKit button so a test can press the control the window actually shows.
struct AppKitTextButton: NSViewRepresentable {
    var title: String
    var access: String
    var accent = false
    var action: () -> Void

    func makeNSView(context: Context) -> NSButton {
        let button = NSButton(title: title, target: context.coordinator, action: #selector(Coordinator.fire))
        button.bezelStyle = .rounded
        button.setButtonType(.momentaryPushIn)
        button.font = .systemFont(ofSize: 13, weight: .medium)
        button.setAccessibilityLabel(access)
        if accent { button.contentTintColor = .controlAccentColor }
        return button
    }

    func updateNSView(_ button: NSButton, context: Context) {
        button.title = title
        button.setAccessibilityLabel(access)
        context.coordinator.action = action
        button.target = context.coordinator
        button.action = #selector(Coordinator.fire)
    }

    func makeCoordinator() -> Coordinator { Coordinator(action) }

    final class Coordinator: NSObject {
        var action: () -> Void
        init(_ action: @escaping () -> Void) { self.action = action }
        @objc func fire() { action() }
    }
}

struct ThemeIconButton: View {
    let symbol: String
    let helpText: String
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Image(systemName: symbol)
                .font(Theme.cardTitle)
                .frame(width: Theme.hit, height: Theme.hit)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .help(helpText)
        .accessibilityLabel(helpText)
    }
}

struct ThemeRow: View {
    let title: String
    var selected = false

    var body: some View {
        HStack(spacing: Theme.s8) {
            Text(title).font(Theme.body).foregroundStyle(Theme.text)
            Spacer(minLength: Theme.s0)
        }
        .padding(.horizontal, Theme.s12)
        .frame(maxWidth: .infinity, minHeight: Theme.hit, alignment: .leading)
        .background(selected ? Theme.selected : Color.clear)
        .contentShape(Rectangle())
        .accessibilityAddTraits(selected ? .isSelected : [])
    }
}

struct ThemeField: View {
    let placeholder: String
    @Binding var text: String
    var axis: Axis = .horizontal
    var onSubmit: (() -> Void)? = nil
    var focus: Bool = false
    @FocusState private var local: Bool

    var body: some View {
        // macOS draws a TextField prompt in its own dim system colour and ignores foregroundColor,
        // so the hint is drawn here as a light grey label behind the empty field (design: #9AA0AC).
        TextField("", text: $text, axis: axis)
            .textFieldStyle(.plain)
            .font(Theme.body)
            .foregroundStyle(Theme.text)
            .background(alignment: axis == .vertical ? .topLeading : .leading) {
                if text.isEmpty {
                    Text(placeholder)
                        .font(Theme.body)
                        .foregroundStyle(Theme.placeholder)
                        .lineLimit(1)
                        .allowsHitTesting(false)
                        .accessibilityHidden(true)
                }
            }
            .padding(.horizontal, 12)
            .padding(.vertical, axis == .vertical ? 10 : 0)
            .frame(minHeight: 40)
            .frame(height: axis == .horizontal ? CGFloat(40) : nil)
            .background(Theme.fieldBg)
            .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 10, style: .continuous).stroke(Theme.fieldBorder, lineWidth: 1))
            .accessibilityLabel(placeholder)
            .focused($local)
            .onChange(of: focus) { value in
                if value { local = true }
            }
            .onSubmit { onSubmit?() }
    }
}

struct ThemeChoices: View {
    let options: [(label: String, value: String)]
    @Binding var value: String
    var access: String = ""

    var body: some View {
        HStack(spacing: 2) {
            ForEach(Array(options.enumerated()), id: \.offset) { _, option in
                let on = value == option.value
                Button {
                    value = option.value
                } label: {
                    Text(option.label)
                        .font(Theme.button)
                        .foregroundStyle(Theme.text)
                        .lineLimit(1)
                        .frame(maxWidth: .infinity)
                        .frame(height: 32)
                        .background(on ? Theme.selected : Color.clear)
                        .clipShape(RoundedRectangle(cornerRadius: 8, style: .continuous))
                }
                .buttonStyle(.plain)
                .accessibilityLabel(option.label)
                .accessibilityAddTraits(on ? AccessibilityTraits.isSelected : AccessibilityTraits())
            }
        }
        .padding(3)
        .background(Theme.fieldBg)
        .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 10, style: .continuous).stroke(Theme.fieldBorder, lineWidth: 1))
        .accessibilityElement(children: .contain)
        .accessibilityLabel(access)
    }
}

struct PillToggleStyle: ToggleStyle {
    func makeBody(configuration: Configuration) -> some View {
        Button {
            configuration.isOn.toggle()
        } label: {
            HStack(alignment: .center, spacing: 12) {
                configuration.label
                Spacer(minLength: 8)
                Capsule()
                    .fill(configuration.isOn ? Theme.toggleOn : Theme.toggleOff)
                    .frame(width: 42, height: 24)
                    .overlay(alignment: configuration.isOn ? .trailing : .leading) {
                        Circle()
                            .fill(Theme.knob)
                            .frame(width: 20, height: 20)
                            .padding(2)
                    }
                    .accessibilityHidden(true)
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityValue(configuration.isOn ? "On" : "Off")
        .accessibilityAddTraits(.isButton)
    }
}

struct FlagToggle: View {
    let title: String
    var caption: String? = nil
    @Binding var isOn: Bool

    var body: some View {
        Toggle(isOn: $isOn) {
            VStack(alignment: .leading, spacing: 2) {
                Text(title).font(Theme.body).foregroundStyle(Theme.text)
                if let caption {
                    Text(caption)
                        .font(Theme.caption)
                        .foregroundStyle(Theme.secondary)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
        }
        .toggleStyle(PillToggleStyle())
        .accessibilityLabel(title)
        .accessibilityValue(isOn ? "On" : "Off")
    }
}

func groupedCode(_ raw: String) -> String {
    let digits = raw.filter(\.isNumber)
    guard digits.count == 6 else { return raw }
    let mid = digits.index(digits.startIndex, offsetBy: 3)
    return "\(digits[..<mid]) \(digits[mid...])"
}

func clipWhen(_ at: Int64, now: Date = Date()) -> String {
    let then = Date(timeIntervalSince1970: TimeInterval(at) / 1000)
    let delta = now.timeIntervalSince(then)
    if delta < 60 { return "Just now" }
    if delta < 3600 {
        let mins = max(1, Int(delta / 60))
        return "\(mins) min ago"
    }
    if Calendar.current.isDate(then, inSameDayAs: now) { return "Today" }
    let days = max(1, Int(delta / 86400))
    if days < 2 { return "Yesterday" }
    return "\(days) days ago"
}

func bridgeVersionLine() -> String {
    let bundled = Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? ""
    if bundled.isEmpty { return "BridgeLink 1.2.1" }
    return "BridgeLink \(bundled)"
}

/// States of the shared components. ShotBook writes this. Not a product page.
struct ComponentBoard: View {
    var body: some View {
        VStack(alignment: .leading, spacing: Theme.s16) {
            Text("Components").font(Theme.pageTitle).foregroundStyle(Theme.text)
            HStack(spacing: Theme.s8) {
                ThemeButton("Primary", kind: .accent) {}
                ThemeButton("Hover", kind: .accent, preview: .hover) {}
                ThemeButton("Pressed", kind: .accent, preview: .pressed) {}
                ThemeButton("Focused", kind: .accent, preview: .focused) {}
            }
            HStack(spacing: Theme.s8) {
                ThemeButton("Secondary") {}
                ThemeButton("Disabled", enabled: false) {}
                ThemeButton("Loading", kind: .accent, loading: true) {}
                ThemeButton("Danger", kind: .danger) {}
                ThemeIconButton(symbol: "bell", helpText: "Notifications") {}
            }
            ThemeField(placeholder: "Note", text: .constant(""))
            ThemeCard {
                ThemeSection(text: "Section")
                Text("Card").font(Theme.body).foregroundStyle(Theme.text)
            }
            ThemeEmpty(title: "Empty", line: "Nothing here yet.", height: 120)
            ThemeRow(title: "List row", selected: true)
            ThemeRow(title: "Other row", selected: false)
            HStack(spacing: Theme.s8) {
                LinkDot(phase: .paired("Pixel"))
                LinkDot(phase: .listening)
                LinkDot(phase: .failed("Off"))
            }
        }
        .padding(Theme.s24)
        .frame(width: 880, alignment: .leading)
        .background(Theme.window)
    }
}
