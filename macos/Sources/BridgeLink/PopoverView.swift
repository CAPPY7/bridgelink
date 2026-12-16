import BridgeLinkCore
import SwiftUI

/// The menu-bar panel. The full window is a separate button. System scheme, same accent.
struct PopoverView: View {
    var model: LinkModel

    var body: some View {
        PopoverWatch(
            session: model.session,
            notes: model.notes,
            settings: model.settings,
            media: model.media,
            fileArea: model.fileArea
        ) { popoverBody }
    }

    /// Round feedback2: the panel "stretched like Mount Everest" off the bottom of a 13-inch screen.
    /// Now the middle scrolls inside a capped height, Recent shows 3 rows, the switches have no
    /// long caption, and Open BridgeLink always stays visible at the bottom.
    private var popoverBody: some View {
        VStack(alignment: .leading, spacing: Theme.s10) {
            header
            // No ScrollView here: the screenshot tool (ImageRenderer) draws a ScrollView, or a
            // ViewThatFits that picks one, as an empty box. The middle is already short (3 Recent
            // rows, small tiles), and the cap below stops it from growing past the screen.
            // Plain middle: it keeps its own height. The old ScrollView, and later a max-height
            // frame, grew to the cap and left an empty gap; a custom Layout drew Recent under
            // the Open BridgeLink button. The middle is short now (3 Recent rows, small tiles).
            middle
            ThemeButton("Open BridgeLink", symbol: "macwindow", kind: .accent, expands: true) { model.showDesk() }
            HStack {
                ThemeButton("Quit", height: 32) { model.quit() }
                Spacer()
                KeyCaps(keys: ["⌘", "⇧", "D"])
                    .accessibilityHidden(true)
                Text("Command-Shift-D").font(Theme.caption).foregroundStyle(Theme.secondary)
            }
        }
        .padding(Theme.s14)
        .frame(width: 360)
        .background(Theme.window)
        .tint(Theme.accent)
        .bridgeDrop(model)
        .overlay(alignment: .bottom) { ToastView(store: model.toast) }
        .onAppear { model.refreshMacBatteryLabel() }
    }

    /// A send or a file from the phone, with its bar and Cancel, so progress shows here too.
    @ViewBuilder private var transfers: some View {
        if model.fileSending {
            miniTransfer(
                title: model.transfer.label.isEmpty ? "Sending…" : model.transfer.label,
                line: [DeskWords.toPhone(phoneTitle(model.phase)), model.transfer.amountLine].filter { !$0.isEmpty }.joined(separator: " · "),
                percent: model.transfer.percent
            ) { model.cancelSend() }
        }
        if !model.fileArea.receiveId.isEmpty {
            let pace = model.fileArea.receive
            miniTransfer(
                title: pace.label.isEmpty ? "Receiving from the phone…" : pace.label,
                line: [DeskWords.fromPhone(phoneTitle(model.phase)), pace.amountLine].filter { !$0.isEmpty }.joined(separator: " · "),
                percent: pace.percent
            ) { model.cancelReceive() }
        }
    }

    private func miniTransfer(title: String, line: String, percent: Int, cancel: @escaping () -> Void) -> some View {
        ThemeCard(pad: 10) {
            HStack(spacing: Theme.s8) {
                VStack(alignment: .leading, spacing: Theme.s2) {
                    Text(title).font(Theme.caption).foregroundStyle(Theme.text).lineLimit(1).truncationMode(.middle)
                    Text(line).font(Theme.small).foregroundStyle(Theme.secondary).lineLimit(1)
                }
                Spacer(minLength: Theme.s4)
                ThemeButton("Cancel", kind: .danger, height: 28, expands: false, action: cancel)
            }
            ProgressView(value: Double(percent), total: 100).tint(Theme.accent)
        }
    }

    private var header: some View {
        VStack(alignment: .leading, spacing: Theme.s10) {
            HStack(alignment: .center, spacing: Theme.s10) {
                LinkDot(phase: model.phase, onHero: true)
                VStack(alignment: .leading, spacing: Theme.s2) {
                    Text(phoneTitle(model.phase)).font(Theme.nowPlaying).foregroundStyle(Theme.onHero)
                    Text(statusLine(model)).font(Theme.caption).foregroundStyle(Theme.heroMuted).lineLimit(3)
                }
                Spacer(minLength: Theme.s0)
            }
            HStack(spacing: Theme.s6) {
                pill("iphone.gen3", MenuPanelCopy.battery(model.phoneBattery))
                pill("antenna.radiowaves.left.and.right", MenuPanelCopy.signal(model.phoneSignal))
            }
        }
        .padding(Theme.s14)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Theme.hero)
        .clipShape(RoundedRectangle(cornerRadius: Theme.radiusCard, style: .continuous))
    }

    private func pill(_ symbol: String, _ text: String) -> some View {
        HStack(spacing: Theme.s4) {
            Image(systemName: symbol).accessibilityHidden(true)
            Text(text).lineLimit(1)
        }
        .font(Theme.small)
        .foregroundStyle(Theme.onHero)
        .padding(.horizontal, Theme.s10)
        .frame(height: 24)
        .background(Capsule().fill(Theme.heroGlass))
        .overlay(Capsule().stroke(Theme.heroGlassBorder, lineWidth: 1))
    }

    private func action(_ symbol: String, _ title: String, _ run: @escaping () -> Void) -> some View {
        Button(action: run) {
            VStack(spacing: Theme.s4) {
                ThemeWell(symbol: symbol, size: 26)
                Text(title)
                    .font(Theme.small)
                    .foregroundStyle(Theme.text)
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
            }
            .padding(.vertical, Theme.s6)
            .frame(maxWidth: .infinity, minHeight: 54)
            .background(RoundedRectangle(cornerRadius: Theme.radiusL, style: .continuous).fill(Theme.card))
            .overlay(RoundedRectangle(cornerRadius: Theme.radiusL, style: .continuous).stroke(Theme.cardBorder, lineWidth: 1))
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(title)
    }

    @ViewBuilder private var recent: some View {
        if model.shown.isEmpty {
            Text(model.lines.first ?? "Nothing yet. Pair the phone, then send a note or a file.")
                .font(Theme.caption)
                .foregroundStyle(Theme.secondary)
        } else {
            ForEach(Array(model.shown.prefix(PopoverFit.recentRows).enumerated()), id: \.offset) { _, line in
                let parts = DeskWords.rowParts(line)
                HStack(spacing: Theme.s8) {
                    FileBadge(kind: DeskWords.fileKind(DeskWords.fileName(parts.title)), size: 28)
                    VStack(alignment: .leading, spacing: Theme.s0) {
                        Text(parts.title).font(Theme.caption).foregroundStyle(Theme.text).lineLimit(1)
                        if !parts.sub.isEmpty {
                            Text(parts.sub).font(Theme.small).foregroundStyle(Theme.secondary).lineLimit(1)
                        }
                    }
                }
                .accessibilityElement(children: .combine)
            }
        }
    }
}
