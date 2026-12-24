import AppKit
import BridgeLinkCore
import SwiftUI


/// When the Home page is as narrow as the 800 pt window, hide the hero art and put the four tiles in two rows.
enum HomeLayout {
    /// Phone / lock / Mac art needs this much width, or the status line is cut off.
    static let artMinWidth: CGFloat = 700
    /// Four tiles in a row need this much width, or the captions are cut off.
    static let fourTilesMinWidth: CGFloat = 680
    /// Status and pills keep at least this width, so the art shrinks away first on an 800 pt window.
    static let textMinWidth: CGFloat = 300

    static func showsHeroArt(width: CGFloat) -> Bool {
        width.isFinite && width >= artMinWidth
    }

    static func tileColumns(width: CGFloat) -> Int {
        width.isFinite && width >= fourTilesMinWidth ? 4 : 2
    }
}

/// Four Home tiles in a row when there is room, or two by two when the window is at its minimum.
struct TileGrid: Layout {
    var spacing: CGFloat = Theme.s12

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let plan = arrange(width: finite(proposal.width), subviews: subviews)
        return CGSize(width: plan.width, height: plan.height)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        let plan = arrange(width: bounds.width, subviews: subviews)
        for (index, frame) in plan.frames.enumerated() where index < subviews.count {
            subviews[index].place(
                at: CGPoint(x: bounds.minX + frame.minX, y: bounds.minY + frame.minY),
                proposal: ProposedViewSize(width: frame.width, height: frame.height)
            )
        }
    }

    private func arrange(width: CGFloat, subviews: Subviews) -> (frames: [CGRect], width: CGFloat, height: CGFloat) {
        let columns = max(1, HomeLayout.tileColumns(width: width))
        let count = subviews.count
        guard count > 0 else { return ([], width, 0) }
        let tileWidth = max(0, (width - spacing * CGFloat(columns - 1)) / CGFloat(columns))
        var sizes: [CGSize] = []
        var rowHeights: [CGFloat] = []
        for index in 0..<count {
            let size = subviews[index].sizeThatFits(ProposedViewSize(width: tileWidth, height: nil))
            sizes.append(CGSize(width: tileWidth, height: size.height))
            let row = index / columns
            if row == rowHeights.count { rowHeights.append(0) }
            rowHeights[row] = max(rowHeights[row], size.height)
        }
        var frames: [CGRect] = []
        var y: CGFloat = 0
        for index in 0..<count {
            let row = index / columns
            let col = index % columns
            if col == 0 && row > 0 { y += rowHeights[row - 1] + spacing }
            frames.append(CGRect(
                x: CGFloat(col) * (tileWidth + spacing),
                y: y,
                width: tileWidth,
                height: rowHeights[row]
            ))
        }
        let height = y + (rowHeights.last ?? 0)
        return (frames, width, height)
    }

    private func finite(_ value: CGFloat?) -> CGFloat {
        let width = value ?? HomeLayout.fourTilesMinWidth
        return width.isFinite ? width : HomeLayout.fourTilesMinWidth
    }
}

/// The native status card at the top of Home: phone, the locked bridge, this Mac, the status and the batteries.
struct HomeHero: View {
    let phase: Phase
    let host: String
    let port: UInt16
    let phoneBattery: String
    let macBattery: String
    var pairedCount = 1
    let openDevices: () -> Void

    var body: some View {
        let look = MacLinkFace.look(phase, paired: pairedCount)
        HStack(alignment: .center, spacing: Theme.s20) {
            // Lowest priority, can shrink to zero. Clipped so it does not draw over the status line.
            HStack(spacing: Theme.s0) {
                device("iphone.gen3", phoneName)
                bridge(paired)
                device("laptopcomputer", "This Mac")
            }
            .accessibilityHidden(true)
            .layoutPriority(-1)
            .frame(minWidth: 0)
            .clipped()
            VStack(alignment: .leading, spacing: Theme.s6) {
                HStack(spacing: Theme.s8) {
                    Circle()
                        .fill(paired ? Theme.connected : Theme.warning)
                        .frame(width: 10, height: 10)
                        .accessibilityLabel(MacLinkFace.label(look))
                    Text(title)
                        .font(Theme.heroTitle)
                        .foregroundStyle(Theme.text)
                        .lineLimit(1)
                }
                Text(MacLinkFace.explain(phase, host: host, port: port, paired: pairedCount))
                    .font(Theme.listen)
                    .foregroundStyle(Theme.secondary)
                    .lineLimit(2)
                    .fixedSize(horizontal: false, vertical: true)
                let pills = DeskWords.heroPills(phoneBattery: phoneBattery, macBattery: macBattery)
                if !pills.isEmpty {
                    HStack(spacing: Theme.s6) {
                        ForEach(pills, id: \.self) { pill in
                            Text(pill)
                                .font(Theme.small)
                                .foregroundStyle(Theme.selectedText)
                                .lineLimit(1)
                                .padding(.horizontal, Theme.s10)
                                .frame(height: 24)
                                .background(Capsule().fill(Theme.mintSoft))
                                .overlay(Capsule().stroke(Theme.cardBorder, lineWidth: 1))
                        }
                    }
                }
            }
            .frame(minWidth: HomeLayout.textMinWidth, maxWidth: .infinity, alignment: .leading)
            .layoutPriority(1)
            Button(action: openDevices) {
                HStack(spacing: Theme.s6) {
                    Image(systemName: paired ? "iphone.gen3" : "qrcode").accessibilityHidden(true)
                    Text(paired ? "Devices" : "Pair a phone").lineLimit(1)
                }
                .font(Theme.button)
                .foregroundStyle(Theme.onAccent)
                .padding(.horizontal, Theme.s16)
                .frame(height: Theme.control)
                .background(RoundedRectangle(cornerRadius: Theme.radiusM, style: .continuous).fill(Theme.accent))
                .contentShape(Rectangle())
                .fixedSize()
            }
            .buttonStyle(.plain)
            .help(paired ? "Devices" : "Pair a phone")
            .accessibilityLabel(paired ? "Devices" : "Pair a phone")
        }
        .padding(Theme.s20)
        .frame(maxWidth: .infinity, minHeight: 138, alignment: .leading)
        .background(Theme.card)
        .clipShape(RoundedRectangle(cornerRadius: Theme.radiusHero, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: Theme.radiusHero, style: .continuous)
                .stroke(Theme.cardBorder, lineWidth: 1)
        )
        .accessibilityElement(children: .contain)
    }

    private var paired: Bool {
        if case .paired = phase { return true }
        return false
    }

    private var title: String {
        if case .paired(let name) = phase { return name }
        return MacLinkFace.label(MacLinkFace.look(phase, paired: pairedCount))
    }

    private var phoneName: String {
        if case .paired(let name) = phase { return name }
        return "Your phone"
    }

    private func device(_ symbol: String, _ name: String) -> some View {
        VStack(spacing: Theme.s6) {
            Image(systemName: symbol)
                .font(Theme.statusTitle)
                .foregroundStyle(paired ? Theme.accent : Theme.secondary)
                .frame(width: 44, height: 44)
                .background(RoundedRectangle(cornerRadius: Theme.radiusL, style: .continuous).fill(Theme.well))
            Text(name)
                .font(Theme.small)
                .foregroundStyle(Theme.secondary)
                .lineLimit(1)
                .truncationMode(.tail)
        }
        .frame(width: 84)
    }

    private func bridge(_ on: Bool) -> some View {
        ZStack {
            Rectangle()
                .fill(on ? Theme.accent.opacity(0.45) : Theme.cardBorder)
                .frame(width: 44, height: 2)
            Image(systemName: on ? "lock.fill" : "lock.open")
                .font(Theme.small)
                .foregroundStyle(on ? Theme.accent : Theme.faint)
                .frame(width: 22, height: 22)
                .background(Circle().fill(on ? Theme.mint : Theme.well))
        }
        .padding(.bottom, Theme.s20)
    }
}


/// One of the four quick-action tiles on Home.
struct QuickTile: View {
    let symbol: String
    let title: String
    let caption: String
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            VStack(alignment: .leading, spacing: Theme.s8) {
                ThemeWell(symbol: symbol, size: Theme.badgeSize)
                VStack(alignment: .leading, spacing: Theme.s2) {
                    Text(title).font(Theme.tileTitle).foregroundStyle(Theme.text).lineLimit(1)
                    Text(caption).font(Theme.caption).foregroundStyle(Theme.secondary).lineLimit(1)
                }
            }
            .padding(Theme.s14)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(RoundedRectangle(cornerRadius: Theme.radiusL + 2, style: .continuous).fill(Theme.card))
            .overlay(RoundedRectangle(cornerRadius: Theme.radiusL + 2, style: .continuous).stroke(Theme.cardBorder, lineWidth: 1))
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .help(title)
        .accessibilityLabel(title)
    }
}

/// Song art or a soft square with a music note.
struct SongArt: View {
    let base64: String
    var size: CGFloat = 56

    var body: some View {
        Group {
            if let data = Data(base64Encoded: base64), !data.isEmpty, let image = NSImage(data: data) {
                Image(nsImage: image)
                    .resizable()
                    .scaledToFill()
                    .accessibilityLabel("Song art")
            } else {
                ZStack {
                    Theme.mintSoft
                    Image(systemName: "music.note")
                        .font(Theme.statusTitle)
                        .foregroundStyle(Theme.accent)
                }
                .overlay(
                    RoundedRectangle(cornerRadius: Theme.radiusL, style: .continuous)
                        .stroke(Theme.cardBorder, lineWidth: 1)
                )
                .accessibilityHidden(true)
            }
        }
        .frame(width: size, height: size)
        .clipShape(RoundedRectangle(cornerRadius: Theme.radiusL, style: .continuous))
    }
}
