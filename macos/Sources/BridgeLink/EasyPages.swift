import AppKit
import BridgeLinkCore
import SwiftUI

struct MediaButtons: View {
    @EnvironmentObject private var model: LinkModel
    @Environment(\.pageStamp) private var pageStamp

    var body: some View {
        let _ = pageStamp
        ThemeCard {
            Text("Music settings").font(Theme.cardTitle).foregroundStyle(Theme.text)
            HStack(spacing: 10) {
                if let data = Data(base64Encoded: model.nowArt), let image = NSImage(data: data) {
                    Image(nsImage: image)
                        .resizable()
                        .frame(width: 48, height: 48)
                        .clipShape(RoundedRectangle(cornerRadius: 8, style: .continuous))
                        .accessibilityLabel("Song art")
                }
                Text(model.nowPlaying).font(Theme.body).foregroundStyle(Theme.text)
            }
            Text("Phone buttons control this Mac. These buttons control the phone. Song art is sent only when it is small.")
                .font(Theme.caption).foregroundStyle(Theme.secondary)
            HStack(spacing: 8) {
                ThemeButton("Play", height: 32) { model.sendMedia("play") }
                ThemeButton("Pause", height: 32) { model.sendMedia("pause") }
                ThemeButton("Next", height: 32) { model.sendMedia("next") }
                ThemeButton("Previous", height: 32) { model.sendMedia("previous") }
            }
            HStack(spacing: 12) {
                ThemeField(placeholder: "Volume 0 to 100", text: Binding(get: { model.volumeText }, set: { model.volumeText = $0 }))
                    .frame(maxWidth: 220)
                ThemeButton("Set phone volume", height: 32) { model.sendMedia("volume:" + model.volumeText) }
            }
            Text("If the media keys do nothing, allow BridgeLink in Accessibility.")
                .font(Theme.caption).foregroundStyle(Theme.secondary)
        }
    }
}

struct ClipHistoryPane: View {
    @EnvironmentObject private var model: LinkModel
    @Environment(\.pageStamp) private var pageStamp

    var body: some View {
        let _ = pageStamp
        let rows = StageFour.search(model.clips, model.clipQuery)
        ThemeCard {
            if rows.isEmpty {
                Text("Nothing in clipboard history yet.")
                    .font(Theme.body)
                    .foregroundStyle(Theme.secondary)
                    .frame(maxWidth: .infinity, minHeight: 80)
            } else {
                VStack(alignment: .leading, spacing: 0) {
                    ForEach(Array(rows.prefix(12).enumerated()), id: \.offset) { index, clip in
                        if index > 0 { ThemeDivider().padding(.vertical, 8) }
                        HStack(spacing: 8) {
                            Text(clip.text.replacingOccurrences(of: "\n", with: " "))
                                .font(Theme.body)
                                .foregroundStyle(Theme.text)
                                .lineLimit(1)
                                .truncationMode(.tail)
                                .frame(maxWidth: .infinity, alignment: .leading)
                            Text(clipWhen(clip.at))
                                .font(Theme.caption)
                                .foregroundStyle(Theme.secondary)
                                .layoutPriority(1)
                            ThemeButton(clip.pinned ? "Unpin" : "Pin", height: 32) { model.pinClip(clip.id) }
                            ThemeButton("Use", height: 32) { model.useClip(clip.id) }
                            ThemeButton("Delete", height: 32) { model.deleteClip(clip.id) }
                        }
                    }
                }
            }
        }
    }
}

struct LockPane: View {
    @EnvironmentObject private var model: LinkModel
    @Environment(\.pageStamp) private var pageStamp

    var body: some View {
        let _ = pageStamp
        ThemeCard {
            Text("The phone watches this Mac over Bluetooth. A weak signal for a while locks the screen. BridgeLink never unlocks the Mac.")
                .font(Theme.caption)
                .foregroundStyle(Theme.secondary)
                .fixedSize(horizontal: false, vertical: true)
            FlagToggle(
                title: "Lock when the phone leaves",
                isOn: Binding(get: { model.lockOn }, set: { model.setLock(on: $0) })
            )
            FlagToggle(
                title: "I am at my desk",
                caption: "Skips the lock",
                isOn: Binding(get: { model.atDesk }, set: { model.setDesk($0) })
            )
            HStack(spacing: 12) {
                Text("How far (40 close, 95 far)")
                    .font(Theme.body)
                    .foregroundStyle(Theme.text)
                Slider(
                    value: Binding(get: { Double(model.lockFar) }, set: { model.lockFar = Int($0.rounded()) }),
                    in: 40...95
                )
                .tint(Theme.accent)
                .accessibilityLabel("How far (40 close, 95 far)")
                .accessibilityValue("\(model.lockFar)")
                Text("\(model.lockFar)")
                    .font(Theme.cardTitle)
                    .foregroundStyle(Theme.text)
                    .frame(minWidth: 28, alignment: .trailing)
            }
            HStack(spacing: 12) {
                Text("Wait before locking")
                    .font(Theme.body)
                    .foregroundStyle(Theme.text)
                ThemeChoices(
                    options: [("15 s", "15"), ("30 s", "30"), ("60 s", "60")],
                    value: Binding(
                        get: { String(LockDelay.snap(model.lockDelay)) },
                        set: { model.lockDelay = Int($0) ?? 30 }
                    ),
                    access: "Wait before locking"
                )
                .frame(maxWidth: 280)
            }
            ThemeButton("Save lock settings", expands: false) {
                model.lockDelay = LockDelay.snap(model.lockDelay)
                model.pushLock()
            }
            Text("If the screen does not lock, allow BridgeLink in Accessibility. The phone also needs Bluetooth allowed.")
                .font(Theme.caption)
                .foregroundStyle(Theme.secondary)
            Text(model.lockOn ? "On. The Mac locks when your phone walks away." : "Off. Turn on to lock the Mac when your phone walks away.")
                .font(Theme.caption)
                .foregroundStyle(Theme.secondary)
                .accessibilityLabel(model.lockOn ? "Lock when you leave is on" : "Lock when you leave is off")
        }
    }
}
