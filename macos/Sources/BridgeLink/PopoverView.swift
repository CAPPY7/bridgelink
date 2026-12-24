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
        VStack(alignment: .leading, spacing: Theme.s6) {
            header
            // Plain middle: it keeps its own height. The old ScrollView, and later a max-height
            // frame, grew to the cap and left an empty gap; a custom Layout drew Recent under
            // the Open BridgeLink button. The middle is short: compact rows and at most 3 Recent rows.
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
        .padding(Theme.s10)
        .frame(width: 360)
        .background(Theme.window)
        .tint(Theme.accent)
        .bridgeDrop(model)
        .overlay(alignment: .bottom) { ToastView(store: model.toast) }
        .onAppear { model.refreshMacBatteryLabel() }
    }

    private var middle: some View {
        VStack(alignment: .leading, spacing: Theme.s6) {
            Text(MenuPanelCopy.latest(model.latestNote))
                .font(Theme.caption)
                .foregroundStyle(Theme.secondary)
                .lineLimit(1)
            transfers
            // Five actions in one row.
            HStack(spacing: Theme.s6) {
                action("arrow.up.doc", "Send file") { model.pickFile() }
                action("doc.on.clipboard", "Clipboard") { model.sendClipboard() }
                action("bell.and.waves.left.and.right", "Ring phone") { model.ring() }
                action("bell.slash", "Stop ring") { model.stopRing() }
                action("rectangle.on.rectangle", "Mirror") { model.mirrorLater() }
            }
            // Both switches in one compact row. The long explanation lives in the main window.
            ThemeCard(pad: 6) {
                HStack(spacing: Theme.s8) {
                    compactSwitch("Pause alerts", isOn: Binding(get: { model.phonePause }, set: { model.pausePhone($0) }))
                    Divider().frame(height: 20)
                    compactSwitch("Battery icon", isOn: Binding(get: { model.menuBattery }, set: { model.setMenuBattery($0) }))
                }
            }
            // Song, play controls and the phone volume in one row.
            ThemeCard(pad: 6) {
                HStack(spacing: Theme.s6) {
                    SongArt(base64: model.nowArt, size: 22)
                    Text(model.nowPlaying).font(Theme.caption).foregroundStyle(Theme.text).lineLimit(1)
                        .frame(maxWidth: 70, alignment: .leading)
                    ThemeRoundButton(symbol: "play.fill", helpText: "Play on phone") { model.sendMedia("play") }
                    ThemeRoundButton(symbol: "pause.fill", helpText: "Pause") { model.sendMedia("pause") }
                    ThemeRoundButton(symbol: "forward.fill", helpText: "Next") { model.sendMedia("next") }
                }
                // Volume on its own slim row: beside the song and buttons it made the panel wider than 360.
                PhoneVolume(model: model)
            }
            Text("RECENT")
                .font(Theme.section)
                .kerning(0.8)
                .foregroundStyle(Theme.faint)
                .accessibilityLabel("Recent")
                .accessibilityAddTraits(.isHeader)
            recent
        }
    }

    private func compactSwitch(_ title: String, isOn: Binding<Bool>) -> some View {
        Toggle(isOn: isOn) {
            // fixedSize: the short label keeps its full width, so it is never cut to "Battery on ic…".
            Text(title).font(Theme.caption).foregroundStyle(Theme.text).lineLimit(1).fixedSize(horizontal: true, vertical: false)
        }
        .toggleStyle(PillToggleStyle())
        .accessibilityLabel(title)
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
        VStack(alignment: .leading, spacing: Theme.s6) {
            HStack(alignment: .center, spacing: Theme.s10) {
                LinkDot(phase: model.phase, onHero: false)
                VStack(alignment: .leading, spacing: Theme.s2) {
                    Text(phoneTitle(model.phase)).font(Theme.nowPlaying).foregroundStyle(Theme.text)
                    Text(statusLine(model)).font(Theme.caption).foregroundStyle(Theme.secondary).lineLimit(3)
                }
                Spacer(minLength: Theme.s0)
            }
            HStack(spacing: Theme.s6) {
                pill("iphone.gen3", MenuPanelCopy.battery(model.phoneBattery))
                pill("antenna.radiowaves.left.and.right", MenuPanelCopy.signal(model.phoneSignal))
            }
        }
        .padding(.horizontal, Theme.s12)
        .padding(.vertical, Theme.s8)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Theme.card)
        .clipShape(RoundedRectangle(cornerRadius: Theme.radiusCard, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: Theme.radiusCard, style: .continuous)
                .stroke(Theme.cardBorder, lineWidth: 1)
        )
    }

    private func pill(_ symbol: String, _ text: String) -> some View {
        HStack(spacing: Theme.s4) {
            Image(systemName: symbol).accessibilityHidden(true)
            Text(text).lineLimit(1)
        }
        .font(Theme.small)
        .foregroundStyle(Theme.selectedText)
        .padding(.horizontal, Theme.s10)
        .frame(height: 24)
        .background(Capsule().fill(Theme.mintSoft))
        .overlay(Capsule().stroke(Theme.cardBorder, lineWidth: 1))
    }

    private func action(_ symbol: String, _ title: String, _ run: @escaping () -> Void) -> some View {
        Button(action: run) {
            VStack(spacing: Theme.s2) {
                ThemeWell(symbol: symbol, size: 22)
                Text(title)
                    .font(Theme.small)
                    .foregroundStyle(Theme.text)
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
            }
            .padding(.vertical, Theme.s4)
            .frame(maxWidth: .infinity, minHeight: 44)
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
                    FileBadge(kind: DeskWords.fileKind(DeskWords.fileName(parts.title)), size: 20)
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
