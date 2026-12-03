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
            HStack(alignment: .center, spacing: Theme.s8) {
                LinkDot(phase: model.phase)
                VStack(alignment: .leading, spacing: Theme.s4) {
                    Text(phoneTitle(model.phase)).font(Theme.cardTitle).foregroundStyle(Theme.text)
                    Text(statusLine(model)).font(Theme.caption).foregroundStyle(Theme.secondary).lineLimit(3)
                }
                Spacer()
            }
            HStack {
                Label(model.phoneBattery.isEmpty ? "Phone —" : model.phoneBattery, systemImage: "iphone")
                Spacer()
                Text(model.phoneSignal).font(Theme.caption)
            }
            .font(Theme.caption)
            .foregroundStyle(Theme.text)
            Text(model.latestNote.isEmpty ? "No notification yet" : model.latestNote)
                .font(Theme.caption)
                .foregroundStyle(Theme.secondary)
                .lineLimit(2)
            FlagToggle(
                title: "Pause phone notifications",
                isOn: Binding(get: { model.phonePause }, set: { model.pausePhone($0) })
            )
            FlagToggle(
                title: "Show battery on the icon",
                isOn: Binding(get: { model.menuBattery }, set: { model.setMenuBattery($0) })
            )
            Text("Pause phone notifications follows the phone. Quiet Mac banners while the phone is in Do Not Disturb is a separate switch.")
                .font(Theme.caption).foregroundStyle(Theme.secondary)
            Text(model.nowPlaying).font(Theme.caption).foregroundStyle(Theme.text).lineLimit(2)
            HStack(spacing: Theme.s8) {
                ThemeButton("Play on phone", height: 32, expands: true) { model.sendMedia("play") }
                ThemeButton("Pause", height: 32, expands: true) { model.sendMedia("pause") }
                ThemeButton("Next", height: 32, expands: true) { model.sendMedia("next") }
            }
            PhoneVolume(media: model.media) { model.sendMedia("volume:\($0)") }
            LazyVGrid(columns: [GridItem(.flexible()), GridItem(.flexible())], spacing: Theme.s8) {
                ThemeButton("Send file", height: 32, expands: true) { model.pickFile() }
                ThemeButton("Send clipboard", height: 32, expands: true) { model.sendClipboard() }
                ThemeButton("Ring phone", height: 32, expands: true) { model.ring() }
                ThemeButton("Stop ring", height: 32, expands: true) { model.stopRing() }
                ThemeButton("Mirror screen", height: 32, expands: true) { model.mirrorLater() }
            }
            Text("Recent").font(Theme.cardTitle).foregroundStyle(Theme.text)
            recent
            ThemeButton("Open BridgeLink", kind: .accent, expands: true) { model.showDesk() }
            HStack {
                ThemeButton("Quit", height: 32) { model.quit() }
                Spacer()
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

    @ViewBuilder private var recent: some View {
        if model.shown.isEmpty {
            Text(model.lines.first ?? "Nothing yet. Pair the phone, then send a note or a file.")
                .font(Theme.caption)
                .foregroundStyle(Theme.secondary)
        } else {
            ForEach(Array(model.shown.prefix(5).enumerated()), id: \.offset) { _, line in
                Text(line).font(Theme.caption).foregroundStyle(Theme.text).lineLimit(3)
            }
        }
    }
}
