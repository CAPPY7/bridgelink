import BridgeLinkCore
import Foundation
import SwiftUI

enum Theme {
    static func paint(_ hex: String, opacity: Double = 1) -> Color {
        var raw = hex.trimmingCharacters(in: .whitespacesAndNewlines)
        if raw.hasPrefix("#") { raw.removeFirst() }
        var value: UInt64 = 0
        Scanner(string: raw).scanHexInt64(&value)
        let red = Double((value >> 16) & 0xFF) / 255
        let green = Double((value >> 8) & 0xFF) / 255
        let blue = Double(value & 0xFF) / 255
        return Color(.sRGB, red: red, green: green, blue: blue, opacity: opacity)
    }

    static let window = paint(ThemeTokens.hex.window)
    static let sidebar = paint(ThemeTokens.hex.sidebar)
    static let sidebarDivider = paint(ThemeTokens.hex.sidebarDivider)
    static let card = paint(ThemeTokens.hex.card)
    static let cardBorder = paint(ThemeTokens.hex.cardBorder)
    static let rowDivider = paint(ThemeTokens.hex.rowDivider)
    static let selected = paint(ThemeTokens.hex.selected)
    static let secondaryButton = paint(ThemeTokens.hex.secondaryButton)
    static let secondaryBorder = paint(ThemeTokens.hex.secondaryBorder)
    static let fieldBg = paint(ThemeTokens.hex.field)
    static let fieldBorder = paint(ThemeTokens.hex.fieldBorder)
    static let placeholder = paint(ThemeTokens.hex.placeholder)
    static let accent = paint(ThemeTokens.hex.accent)
    static let onAccent = paint(ThemeTokens.hex.onAccent)
    static let text = paint(ThemeTokens.hex.text)
    static let secondary = paint(ThemeTokens.hex.secondary)
    static let sidebarItem = paint(ThemeTokens.hex.sidebarItem)
    static let warning = paint(ThemeTokens.hex.warning)
    static let dangerBorder = paint(ThemeTokens.hex.dangerBorder)
    static let dangerText = paint(ThemeTokens.hex.dangerText)
    static let toggleOff = paint(ThemeTokens.hex.toggleOff)
    static let toggleOn = paint(ThemeTokens.hex.toggleOn)
    static let mirrorBlack = paint(ThemeTokens.hex.mirror)
    static let qr = paint(ThemeTokens.hex.qr)
    static let drop = paint(ThemeTokens.hex.drop)
    static let connected = paint(ThemeTokens.hex.connected)
    static let failed = paint(ThemeTokens.hex.failed)
    static let knob = paint(ThemeTokens.hex.knob)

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

    let title: String
    var kind: Kind = .secondary
    var height: CGFloat = 40
    var expands: Bool = false
    var dimmed: Bool = false
    var access: String? = nil
    let action: () -> Void

    init(
        _ title: String,
        kind: Kind = .secondary,
        height: CGFloat = 40,
        expands: Bool = false,
        dimmed: Bool = false,
        access: String? = nil,
        action: @escaping () -> Void
    ) {
        self.title = title
        self.kind = kind
        self.height = height
        self.expands = expands
        self.dimmed = dimmed
        self.access = access
        self.action = action
    }

    var body: some View {
        Button(action: action) {
            Text(title)
                .font(Theme.button)
                .foregroundStyle(foreground)
                .lineLimit(1)
                .fixedSize(horizontal: !expands, vertical: false)
                .padding(.horizontal, 14)
                .frame(maxWidth: expands ? .infinity : nil)
                .frame(height: height)
                .background(RoundedRectangle(cornerRadius: 10, style: .continuous).fill(background))
                .overlay(
                    RoundedRectangle(cornerRadius: 10, style: .continuous)
                        .stroke(border, lineWidth: kind == .accent ? 0 : 1)
                )
                .contentShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
        }
        .buttonStyle(.plain)
        .opacity(dimmed ? 0.5 : 1)
        .accessibilityLabel(access ?? title)
        .help(access ?? title)
    }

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
    if bundled.isEmpty { return "BridgeLink 1.1.8" }
    return "BridgeLink \(bundled)"
}
