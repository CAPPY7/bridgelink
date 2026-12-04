import AppKit
import BridgeLinkCore
import CoreText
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

    /// The same colour in light and dark (file badges, the hero text).
    static func fixed(_ hex: String) -> Color {
        Color(nsColor: cachedColor(hex))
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
    static let heroStart = adaptive(ThemeTokens.hex.heroStart, ThemeTokens.light.heroStart)
    static let heroMid = adaptive(ThemeTokens.hex.heroMid, ThemeTokens.light.heroMid)
    static let heroEnd = adaptive(ThemeTokens.hex.heroEnd, ThemeTokens.light.heroEnd)
    static let mint = adaptive(ThemeTokens.hex.mint, ThemeTokens.light.mint)
    static let mintSoft = adaptive(ThemeTokens.hex.mintSoft, ThemeTokens.light.mintSoft)
    static let well = adaptive(ThemeTokens.hex.well, ThemeTokens.light.well)
    static let faint = adaptive(ThemeTokens.hex.faint, ThemeTokens.light.faint)
    static let selectedText = adaptive(ThemeTokens.hex.selectedText, ThemeTokens.light.selectedText)
    static let okSoft = adaptive(ThemeTokens.hex.okSoft, ThemeTokens.light.okSoft)
    static let indigoSoft = adaptive(ThemeTokens.hex.indigoSoft, ThemeTokens.light.indigoSoft)
    static let indigoText = adaptive(ThemeTokens.hex.indigoText, ThemeTokens.light.indigoText)
    static let onHero = fixed(ThemeTokens.badge.onHero)
    static let heroMuted = fixed(ThemeTokens.badge.onHero).opacity(0.76)
    static let heroGlass = fixed(ThemeTokens.badge.onHero).opacity(0.14)
    static let heroGlassBorder = fixed(ThemeTokens.badge.onHero).opacity(0.2)
    static let glow = fixed(ThemeTokens.badge.glow)
    static let liveDot = fixed(ThemeTokens.badge.liveDot)
    /// The white button on the teal hero. In dark mode it is the bright teal button.
    static let heroButton = adaptive(ThemeTokens.hex.accent, ThemeTokens.badge.onHero)
    static let heroButtonText = adaptive(ThemeTokens.hex.onAccent, ThemeTokens.light.accent)
    /// The teal-to-indigo band on Home and the menu panel. A plain gradient: no blur, no shadow.
    static let hero = LinearGradient(colors: [heroStart, heroMid, heroEnd], startPoint: .topLeading, endPoint: .bottomTrailing)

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

    /// Plus Jakarta Sans when the app bundle carries it, otherwise the system font at the same size.
    static func font(_ size: CGFloat, _ weight: Font.Weight) -> Font {
        BridgeFonts.font(size, weight)
    }

    static let pageTitle = font(26, .bold)
    static let dateLine = font(15, .semibold)
    static let statusTitle = font(20, .bold)
    static let heroTitle = font(24, .bold)
    static let cardTitle = font(13, .bold)
    static let nowPlaying = font(15, .bold)
    static let sectionTitle = font(13, .bold)
    static let bigNumber = font(22, .bold)
    static let pin = font(40, .bold)
    static let body = font(13.5, .medium)
    static let button = font(12.5, .semibold)
    static let caption = font(11.5, .medium)
    static let small = font(10.5, .semibold)
    static let sidebarFont = font(13.5, .semibold)
    static let section = font(10, .bold)
    static let brand = font(15, .bold)
    static let listen = font(12.5, .medium)
    static let mark = font(12.5, .bold)
    static let rowTitle = font(13.5, .semibold)
    static let tileTitle = font(13, .bold)

    static let s0: CGFloat = 0
    static let s2: CGFloat = 2
    static let s4: CGFloat = 4
    static let s6: CGFloat = 6
    static let s8: CGFloat = 8
    static let s10: CGFloat = 10
    static let s12: CGFloat = 12
    static let s14: CGFloat = 14
    static let s16: CGFloat = 16
    static let s20: CGFloat = 20
    static let s22: CGFloat = 22
    static let s24: CGFloat = 24
    static let s28: CGFloat = 28
    static let s32: CGFloat = 32
    static let hit: CGFloat = 28
    static let sideRow: CGFloat = 34
    static let control: CGFloat = 36
    static let bodyPoint: CGFloat = 16
    static let radiusS: CGFloat = 8
    static let radiusM: CGFloat = 10
    static let radiusL: CGFloat = 14
    static let radiusCard: CGFloat = 20
    static let radiusHero: CGFloat = 22
    static let wellSize: CGFloat = 32
    static let badgeSize: CGFloat = 36
    /// Right column on two-column pages (Notifications, Devices, Webcam, Settings).
    static let sideColumn: CGFloat = 300
    static let mirrorColumn: CGFloat = 360
    static let messageList: CGFloat = 280
    /// Below this content width the two columns stack.
    static let twoColumnMin: CGFloat = 820
    /// True when the token pairs this file wraps are at least WCAG AA for text.
    static let textContrastOK: Bool = Contrast.lowestText() >= 4.5
    static let windowMinW: CGFloat = 800
    static let windowMinH: CGFloat = 500
    static let windowMaxW: CGFloat = 1920
    static let windowMaxH: CGFloat = 1200
    static let sidebarMin: CGFloat = 200
    static let sidebarIdeal: CGFloat = 232
    static let sidebarMax: CGFloat = 280
}

/// Registers the bundled Plus Jakarta Sans once (CTFontManagerRegisterFontsForURL).
/// build.sh copies the four TTF files to BridgeLink.app/Contents/Resources/Fonts.
/// `swift test` has no app bundle, so tests and any missing file fall back to the system font.
enum BridgeFonts {
    static let ready: Bool = register()

    static func register() -> Bool {
        guard let folder = Bundle.main.resourceURL?.appendingPathComponent("Fonts", isDirectory: true),
              let files = try? FileManager.default.contentsOfDirectory(at: folder, includingPropertiesForKeys: nil)
        else { return false }
        var count = 0
        for file in files where file.pathExtension.lowercased() == "ttf" {
            if CTFontManagerRegisterFontsForURL(file as CFURL, .process, nil) { count += 1 }
        }
        return count == 4
    }

    static func postScriptName(_ weight: Font.Weight) -> String {
        switch weight {
        case .bold, .heavy, .black: return "PlusJakartaSans-Bold"
        case .semibold: return "PlusJakartaSans-SemiBold"
        case .medium: return "PlusJakartaSans-Medium"
        default: return "PlusJakartaSans-Regular"
        }
    }

    static func font(_ size: CGFloat, _ weight: Font.Weight) -> Font {
        if ready { return .custom(postScriptName(weight), size: size) }
        return .system(size: size, weight: weight)
    }
}

struct ThemePage<Content: View>: View {
    @ViewBuilder var content: () -> Content

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                content()
            }
            .padding(.horizontal, 28)
            .padding(.top, 10)
            .padding(.bottom, 24)
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(Theme.window)
    }
}

/// The date line, then the page title with an optional grey line or buttons on the right.
struct ThemeTitle<Trailing: View>: View {
    let text: String
    @ViewBuilder var trailing: () -> Trailing

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(DeskWords.dateLine())
                .font(Theme.dateLine)
                .foregroundStyle(Theme.secondary)
                .accessibilityHidden(true)
            HStack(alignment: .center, spacing: 12) {
                Text(text)
                    .font(Theme.pageTitle)
                    .foregroundStyle(Theme.text)
                    .accessibilityAddTraits(.isHeader)
                Spacer(minLength: 8)
                trailing()
            }
        }
    }
}

/// Grey line on the right of a title, such as "Sent and received".
struct ThemeMeta: View {
    let text: String

    var body: some View {
        Text(text)
            .font(Theme.listen)
            .foregroundStyle(Theme.secondary)
            .lineLimit(1)
    }
}

struct ThemeCard<Content: View>: View {
    var pad: CGFloat = 16
    var minHeight: CGFloat? = nil
    @ViewBuilder var content: () -> Content

    var body: some View {
        VStack(alignment: .leading, spacing: 12, content: content)
            .padding(pad)
            .frame(maxWidth: .infinity, minHeight: minHeight, alignment: .leading)
            .background(Theme.card)
            .clipShape(RoundedRectangle(cornerRadius: Theme.radiusCard, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: Theme.radiusCard, style: .continuous).stroke(Theme.cardBorder, lineWidth: 1))
    }
}

/// Card heading with something on the right (a Clear button, a switch).
struct ThemeCardHeader<Trailing: View>: View {
    let title: String
    @ViewBuilder var trailing: () -> Trailing

    var body: some View {
        HStack(alignment: .center, spacing: 8) {
            Text(title).font(Theme.cardTitle).foregroundStyle(Theme.text).accessibilityAddTraits(.isHeader)
            Spacer(minLength: 8)
            trailing()
        }
        .frame(minHeight: 28)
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
            .padding(.top, 4)
            .accessibilityAddTraits(.isHeader)
    }
}

struct ThemeEmpty: View {
    let title: String
    let line: String
    var height: CGFloat = 178

    var body: some View {
        VStack(spacing: 6) {
            Text(title).font(Theme.tileTitle).foregroundStyle(Theme.text)
            Text(line)
                .font(Theme.caption)
                .foregroundStyle(Theme.secondary)
                .multilineTextAlignment(.center)
        }
        .frame(maxWidth: .infinity)
        .frame(height: height)
        .padding(.horizontal, 18)
        .background(Theme.card)
        .clipShape(RoundedRectangle(cornerRadius: Theme.radiusCard, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: Theme.radiusCard, style: .continuous).stroke(Theme.cardBorder, lineWidth: 1))
    }
}

struct ThemeButton: View {
    enum Kind { case accent, secondary, danger, soft }
    enum Preview { case rest, hover, pressed, focused }

    let title: String
    var symbol: String? = nil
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
        symbol: String? = nil,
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
        self.symbol = symbol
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
                HStack(spacing: 7) {
                    if let symbol {
                        Image(systemName: symbol)
                            .font(Theme.button)
                            .accessibilityHidden(true)
                    }
                    Text(title)
                        .font(Theme.button)
                        .lineLimit(1)
                }
                .foregroundStyle(foreground)
                .opacity(loading ? 0 : 1)
                if loading {
                    ProgressView().controlSize(.small)
                }
            }
            .fixedSize(horizontal: !expands, vertical: false)
            .padding(.horizontal, 14)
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
        case .secondary, .soft: return Theme.text
        case .danger: return Theme.dangerText
        }
    }

    private var background: Color {
        switch kind {
        case .accent: return Theme.accent
        case .secondary, .danger: return Theme.secondaryButton
        case .soft: return Theme.mintSoft
        }
    }

    private var border: Color {
        switch kind {
        case .accent: return Theme.accent
        case .secondary, .soft: return Theme.secondaryBorder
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

/// A small square icon button (trash, copy, send). The label is the help text.
struct ThemeIconButton: View {
    let symbol: String
    let helpText: String
    var tint: Color? = nil
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Image(systemName: symbol)
                .font(Theme.rowTitle)
                .foregroundStyle(tint ?? Theme.secondary)
                .frame(width: 30, height: 30)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .help(helpText)
        .accessibilityLabel(helpText)
    }
}

/// Round media button. The middle one is teal.
struct ThemeRoundButton: View {
    let symbol: String
    let helpText: String
    var primary = false
    let action: () -> Void

    var body: some View {
        let size: CGFloat = primary ? 44 : 36
        Button(action: action) {
            Image(systemName: symbol)
                .font(primary ? Theme.nowPlaying : Theme.rowTitle)
                .foregroundStyle(primary ? Theme.onAccent : Theme.text)
                .frame(width: size, height: size)
                .background(Circle().fill(primary ? Theme.accent : Theme.mintSoft))
                .contentShape(Circle())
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
            Text(title).font(Theme.body).foregroundStyle(selected ? Theme.selectedText : Theme.text)
            Spacer(minLength: Theme.s0)
        }
        .padding(.horizontal, Theme.s12)
        .frame(maxWidth: .infinity, minHeight: Theme.hit, alignment: .leading)
        .background(selected ? Theme.selected : Color.clear)
        .clipShape(RoundedRectangle(cornerRadius: Theme.radiusM, style: .continuous))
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
    var symbol: String? = nil
    @FocusState private var local: Bool

    var body: some View {
        // macOS draws a TextField prompt in its own dim system colour and ignores foregroundColor,
        // so the hint is drawn here as a grey label behind the empty field.
        HStack(spacing: 8) {
            if let symbol {
                Image(systemName: symbol)
                    .font(Theme.listen)
                    .foregroundStyle(Theme.faint)
                    .accessibilityHidden(true)
            }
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
                .focused($local)
        }
        .padding(.horizontal, 14)
        .padding(.vertical, axis == .vertical ? 10 : 0)
        .frame(minHeight: 40)
        .frame(height: axis == .horizontal ? CGFloat(40) : nil)
        .background(Theme.fieldBg)
        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 12, style: .continuous).stroke(Theme.fieldBorder, lineWidth: 1))
        .accessibilityElement(children: .contain)
        .accessibilityLabel(placeholder)
        .onChange(of: focus) { value in
            if value { local = true }
        }
        .onSubmit { onSubmit?() }
    }
}

/// Segmented control: mint track, the chosen one on white with teal text.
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
                        .foregroundStyle(on ? Theme.selectedText : Theme.secondary)
                        .lineLimit(1)
                        .padding(.horizontal, 12)
                        .frame(maxWidth: .infinity)
                        .frame(height: 28)
                        .background(on ? Theme.card : Color.clear)
                        .clipShape(RoundedRectangle(cornerRadius: 8, style: .continuous))
                        .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityLabel(option.label)
                .accessibilityAddTraits(on ? AccessibilityTraits.isSelected : AccessibilityTraits())
            }
        }
        .padding(3)
        .background(Theme.mint)
        .clipShape(RoundedRectangle(cornerRadius: 11, style: .continuous))
        .accessibilityElement(children: .contain)
        .accessibilityLabel(access)
    }
}

/// Filter chip: white with a hairline, teal when chosen.
struct ThemeChip: View {
    let title: String
    let on: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(title)
                .font(Theme.button)
                .foregroundStyle(on ? Theme.onAccent : Theme.secondary)
                .lineLimit(1)
                .padding(.horizontal, 12)
                .frame(height: 30)
                .background(Capsule().fill(on ? Theme.accent : Theme.card))
                .overlay(Capsule().stroke(on ? Theme.accent : Theme.cardBorder, lineWidth: 1))
                .contentShape(Capsule())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(title)
        .accessibilityAddTraits(on ? AccessibilityTraits.isSelected : AccessibilityTraits())
    }
}

/// Small rounded tag: "Connected", "Mac", "In sync".
struct ThemeTag: View {
    enum Kind { case ok, mint, indigo, plain }
    let text: String
    var symbol: String? = nil
    var kind: Kind = .mint

    var body: some View {
        HStack(spacing: 5) {
            if kind == .ok {
                Circle().fill(Theme.connected).frame(width: 7, height: 7).accessibilityHidden(true)
            }
            if let symbol {
                Image(systemName: symbol).font(Theme.small).accessibilityHidden(true)
            }
            Text(text).font(Theme.small).lineLimit(1)
        }
        .foregroundStyle(foreground)
        .padding(.horizontal, 8)
        .frame(height: 22)
        .background(RoundedRectangle(cornerRadius: 7, style: .continuous).fill(background))
    }

    private var foreground: Color {
        switch kind {
        case .ok: return Theme.connected
        case .mint: return Theme.selectedText
        case .indigo: return Theme.indigoText
        case .plain: return Theme.secondary
        }
    }

    private var background: Color {
        switch kind {
        case .ok: return Theme.okSoft
        case .mint: return Theme.mint
        case .indigo: return Theme.indigoSoft
        case .plain: return Theme.mintSoft
        }
    }
}

/// Mint square with a teal line icon, in front of setting rows and quick actions.
struct ThemeWell: View {
    let symbol: String
    var size: CGFloat = Theme.wellSize

    var body: some View {
        Image(systemName: symbol)
            .font(Theme.rowTitle)
            .foregroundStyle(Theme.accent)
            .frame(width: size, height: size)
            .background(RoundedRectangle(cornerRadius: 10, style: .continuous).fill(Theme.well))
            .accessibilityHidden(true)
    }
}

/// Label and value in a soft tile ("Battery / 86%").
struct ThemeStat: View {
    let label: String
    let value: String
    var valueColor: Color? = nil

    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(label).font(Theme.caption).foregroundStyle(Theme.secondary).lineLimit(1)
            Text(value)
                .font(Theme.rowTitle)
                .foregroundStyle(valueColor ?? Theme.text)
                .lineLimit(1)
                .minimumScaleFactor(0.7)
                .textSelection(.enabled)
        }
        .padding(.horizontal, 12)
        .padding(.vertical, 10)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(RoundedRectangle(cornerRadius: Theme.radiusL, style: .continuous).fill(Theme.mintSoft))
        .overlay(RoundedRectangle(cornerRadius: Theme.radiusL, style: .continuous).stroke(Theme.cardBorder, lineWidth: 1))
        .accessibilityElement(children: .combine)
    }
}

/// Coloured file badge: red PDF, blue document, purple audio, a small landscape for photos.
struct FileBadge: View {
    let kind: DeskWords.FileKind
    var size: CGFloat = Theme.badgeSize

    var body: some View {
        ZStack {
            if kind == .photo {
                VStack(spacing: 0) {
                    Theme.fixed(ThemeTokens.badge.photoSky)
                    Theme.fixed(ThemeTokens.badge.photoGrass)
                }
                Circle()
                    .fill(Theme.fixed(ThemeTokens.badge.photoSun))
                    .frame(width: size * 0.34, height: size * 0.34)
                    .offset(x: -size * 0.18, y: -size * 0.02)
            } else {
                Theme.fixed(fill)
                Image(systemName: symbol)
                    .font(Theme.rowTitle)
                    .foregroundStyle(Theme.onHero)
            }
        }
        .frame(width: size, height: size)
        .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
        .accessibilityHidden(true)
    }

    private var fill: String {
        switch kind {
        case .pdf: return ThemeTokens.badge.pdf
        case .doc: return ThemeTokens.badge.doc
        case .sheet: return ThemeTokens.badge.sheet
        case .audio: return ThemeTokens.badge.audio
        case .video: return ThemeTokens.badge.video
        case .zip: return ThemeTokens.badge.zip
        case .link: return ThemeTokens.badge.link
        case .folder: return ThemeTokens.badge.folder
        case .note, .photo: return ThemeTokens.badge.note
        }
    }

    private var symbol: String {
        switch kind {
        case .pdf, .doc: return "doc.text"
        case .sheet: return "tablecells"
        case .audio: return "waveform"
        case .video: return "film"
        case .zip: return "doc.zipper"
        case .link: return "link"
        case .folder: return "folder"
        case .note, .photo: return "note.text"
        }
    }
}

/// Key caps for the shortcuts card.
struct KeyCaps: View {
    let keys: [String]

    var body: some View {
        HStack(spacing: 3) {
            ForEach(Array(keys.enumerated()), id: \.offset) { _, key in
                Text(key)
                    .font(Theme.mark)
                    .foregroundStyle(Theme.text)
                    .padding(.horizontal, 6)
                    .frame(minWidth: 24, minHeight: 24)
                    .background(RoundedRectangle(cornerRadius: 7, style: .continuous).fill(Theme.mintSoft))
                    .overlay(RoundedRectangle(cornerRadius: 7, style: .continuous).stroke(Theme.cardBorder, lineWidth: 1))
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(keys.joined(separator: " "))
    }
}

/// Two columns side by side when there is room, one under the other when there is not.
/// A Layout, so each column is built once (ViewThatFits built both arrangements).
struct SplitColumns: Layout {
    enum Side { case leading, trailing }
    var fixed: CGFloat = Theme.sideColumn
    var side: Side = .trailing
    var spacing: CGFloat = 16
    var minimum: CGFloat = Theme.twoColumnMin

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let asked = proposal.width ?? minimum
        let width = asked.isFinite ? asked : minimum
        let plan = arrange(width: width, subviews: subviews)
        return CGSize(width: width, height: plan.height)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        let plan = arrange(width: bounds.width, subviews: subviews)
        for (index, subview) in subviews.enumerated() where index < plan.frames.count {
            let frame = plan.frames[index]
            subview.place(
                at: CGPoint(x: bounds.minX + frame.minX, y: bounds.minY + frame.minY),
                proposal: ProposedViewSize(width: frame.width, height: frame.height)
            )
        }
    }

    private func arrange(width: CGFloat, subviews: Subviews) -> (frames: [CGRect], height: CGFloat) {
        guard subviews.count == 2 else {
            var frames: [CGRect] = []
            var y: CGFloat = 0
            for subview in subviews {
                let size = subview.sizeThatFits(ProposedViewSize(width: width, height: nil))
                frames.append(CGRect(x: 0, y: y, width: width, height: size.height))
                y += size.height + spacing
            }
            return (frames, max(0, y - spacing))
        }
        if width >= minimum {
            let flexible = max(0, width - fixed - spacing)
            let firstWidth = side == .leading ? fixed : flexible
            let secondWidth = side == .leading ? flexible : fixed
            let first = subviews[0].sizeThatFits(ProposedViewSize(width: firstWidth, height: nil))
            let second = subviews[1].sizeThatFits(ProposedViewSize(width: secondWidth, height: nil))
            return (
                [
                    CGRect(x: 0, y: 0, width: firstWidth, height: first.height),
                    CGRect(x: firstWidth + spacing, y: 0, width: secondWidth, height: second.height),
                ],
                max(first.height, second.height)
            )
        }
        let first = subviews[0].sizeThatFits(ProposedViewSize(width: width, height: nil))
        let second = subviews[1].sizeThatFits(ProposedViewSize(width: width, height: nil))
        return (
            [
                CGRect(x: 0, y: 0, width: width, height: first.height),
                CGRect(x: 0, y: first.height + spacing, width: width, height: second.height),
            ],
            first.height + spacing + second.height
        )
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
                    .frame(width: 40, height: 24)
                    .overlay(alignment: configuration.isOn ? .trailing : .leading) {
                        Circle()
                            .fill(Theme.knob)
                            .frame(width: 18, height: 18)
                            .padding(3)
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

/// A switch row. With a symbol it gets the mint well, like the design's setting rows.
struct FlagToggle: View {
    var symbol: String? = nil
    let title: String
    var caption: String? = nil
    @Binding var isOn: Bool

    var body: some View {
        Toggle(isOn: $isOn) {
            HStack(alignment: .center, spacing: 12) {
                if let symbol { ThemeWell(symbol: symbol) }
                VStack(alignment: .leading, spacing: 1) {
                    Text(title).font(Theme.rowTitle).foregroundStyle(Theme.text)
                    if let caption {
                        Text(caption)
                            .font(Theme.caption)
                            .foregroundStyle(Theme.secondary)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                }
            }
            .frame(minHeight: 34)
        }
        .toggleStyle(PillToggleStyle())
        .accessibilityLabel(title)
        .accessibilityValue(isOn ? "On" : "Off")
    }
}

/// A setting row with a well, a title, a grey line, and anything on the right.
struct ThemeSettingRow<Trailing: View>: View {
    let symbol: String
    let title: String
    var caption: String? = nil
    @ViewBuilder var trailing: () -> Trailing

    var body: some View {
        HStack(alignment: .center, spacing: 12) {
            ThemeWell(symbol: symbol)
            VStack(alignment: .leading, spacing: 1) {
                Text(title).font(Theme.rowTitle).foregroundStyle(Theme.text)
                if let caption {
                    Text(caption)
                        .font(Theme.caption)
                        .foregroundStyle(Theme.secondary)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            Spacer(minLength: 8)
            trailing()
        }
        .frame(minHeight: 46)
        .accessibilityElement(children: .contain)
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
    if bundled.isEmpty { return "BridgeLink 1.3.0" }
    return "BridgeLink \(bundled)"
}

/// States of the shared components. ShotBook writes this. Not a product page.
struct ComponentBoard: View {
    var body: some View {
        VStack(alignment: .leading, spacing: Theme.s16) {
            Text("Components").font(Theme.pageTitle).foregroundStyle(Theme.text)
            Text(Theme.textContrastOK ? "Contrast AA" : "Contrast low")
                .font(Theme.caption)
                .foregroundStyle(Theme.secondary)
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
                ThemeButton("Danger", symbol: "trash", kind: .danger) {}
                ThemeIconButton(symbol: "bell", helpText: "Notifications") {}
            }
            HStack(spacing: Theme.s8) {
                ThemeChip(title: "All", on: true) {}
                ThemeChip(title: "Files", on: false) {}
                ThemeTag(text: "Connected", kind: .ok)
                ThemeTag(text: "Mac", symbol: "laptopcomputer", kind: .mint)
                KeyCaps(keys: ["⌘", "F"])
            }
            ThemeField(placeholder: "Note", text: .constant(""))
            ThemeCard {
                ThemeSection(text: "Section")
                Text("Card").font(Theme.body).foregroundStyle(Theme.text)
                FlagToggle(symbol: "bell", title: "Switch", caption: "With a well", isOn: .constant(true))
            }
            ThemeEmpty(title: "Empty", line: "Nothing here yet.", height: 120)
            ThemeRow(title: "List row", selected: true)
            ThemeRow(title: "Other row", selected: false)
            HStack(spacing: Theme.s8) {
                LinkDot(phase: .paired("Pixel"))
                LinkDot(phase: .listening)
                LinkDot(phase: .failed("Off"))
                FileBadge(kind: .pdf)
                FileBadge(kind: .photo)
                FileBadge(kind: .audio)
            }
        }
        .padding(Theme.s24)
        .frame(width: 880, alignment: .leading)
        .background(Theme.window)
    }
}
