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
            media: model.media
        ) { popoverBody }
    }

    private var popoverBody: some View {
        VStack(alignment: .leading, spacing: Theme.s12) {
            header
            Text(MenuPanelCopy.latest(model.latestNote))
                .font(Theme.caption)
                .foregroundStyle(Theme.secondary)
                .lineLimit(2)
            LazyVGrid(columns: [GridItem(.flexible(), spacing: Theme.s8), GridItem(.flexible(), spacing: Theme.s8)], spacing: Theme.s8) {
                action("arrow.up.doc", "Send file") { model.pickFile() }
                action("doc.on.clipboard", "Send clipboard") { model.sendClipboard() }
                action("bell.and.waves.left.and.right", "Ring phone") { model.ring() }
                action("bell.slash", "Stop ring") { model.stopRing() }
                action("rectangle.on.rectangle", "Mirror screen") { model.mirrorLater() }
            }
            ThemeCard(pad: 12) {
                FlagToggle(
                    symbol: "bell.slash",
                    title: "Pause phone notifications",
                    isOn: Binding(get: { model.phonePause }, set: { model.pausePhone($0) })
                )
                FlagToggle(
                    symbol: "battery.75",
                    title: "Show battery on the icon",
                    isOn: Binding(get: { model.menuBattery }, set: { model.setMenuBattery($0) })
                )
                Text("Pause phone notifications follows the phone. Quiet Mac banners while the phone is in Do Not Disturb is a separate switch.")
                    .font(Theme.caption).foregroundStyle(Theme.secondary)
                    .fixedSize(horizontal: false, vertical: true)
            }
            ThemeCard(pad: 12) {
                HStack(spacing: Theme.s10) {
                    SongArt(base64: model.nowArt, size: 36)
                    Text(model.nowPlaying).font(Theme.caption).foregroundStyle(Theme.text).lineLimit(2)
                    Spacer(minLength: Theme.s0)
                }
                HStack(spacing: Theme.s8) {
                    ThemeButton("Play on phone", symbol: "play.fill", height: 32, expands: true) { model.sendMedia("play") }
                    ThemeButton("Pause", symbol: "pause.fill", height: 32, expands: true) { model.sendMedia("pause") }
                    ThemeButton("Next", symbol: "forward.fill", height: 32, expands: true) { model.sendMedia("next") }
                }
                PhoneVolume(model: model)
            }
            Text("RECENT")
                .font(Theme.section)
                .kerning(0.8)
                .foregroundStyle(Theme.faint)
                .accessibilityLabel("Recent")
                .accessibilityAddTraits(.isHeader)
            recent
            ThemeButton("Open BridgeLink", symbol: "macwindow", kind: .accent, expands: true) { model.showDesk() }
            HStack {
                ThemeButton("Quit", height: 32) { model.quit() }
                Spacer()
                KeyCaps(keys: ["⌘", "⇧", "D"])
                    .accessibilityHidden(true)
                Text("Command-Shift-D").font(Theme.caption).foregroundStyle(Theme.secondary)
            }
        }
        .padding(Theme.s16)
        .frame(width: 360)
        .background(Theme.window)
        .tint(Theme.accent)
        .bridgeDrop(model)
        .overlay(alignment: .bottom) { ToastView(store: model.toast) }
        .onAppear { model.refreshMacBatteryLabel() }
    }

    private var header: some View {
        VStack(alignment: .leading, spacing: Theme.s10) {
            HStack(alignment: .center, spacing: Theme.s10) {
                LinkDot(phase: model.phase)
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
            HStack(spacing: Theme.s8) {
                ThemeWell(symbol: symbol, size: 28)
                Text(title).font(Theme.button).foregroundStyle(Theme.text).lineLimit(1)
                Spacer(minLength: Theme.s0)
            }
            .padding(Theme.s6)
            .frame(maxWidth: .infinity, minHeight: 40, alignment: .leading)
            .background(RoundedRectangle(cornerRadius: Theme.radiusL, style: .continuous).fill(Theme.card))
            .overlay(RoundedRectangle(cornerRadius: Theme.radiusL, style: .continuous).stroke(Theme.cardBorder, lineWidth: 1))
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .help(title)
        .accessibilityLabel(title)
    }

    @ViewBuilder private var recent: some View {
        if model.shown.isEmpty {
            Text(model.lines.first ?? "Nothing yet. Pair the phone, then send a note or a file.")
                .font(Theme.caption)
                .foregroundStyle(Theme.secondary)
        } else {
            ForEach(Array(model.shown.prefix(5).enumerated()), id: \.offset) { _, line in
                let parts = DeskWords.rowParts(line)
                HStack(spacing: Theme.s8) {
                    FileBadge(kind: DeskWords.fileKind(DeskWords.fileName(parts.title)), size: 28)
                    VStack(alignment: .leading, spacing: Theme.s0) {
                        Text(parts.title).font(Theme.caption).foregroundStyle(Theme.text).lineLimit(2)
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
