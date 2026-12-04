import AppKit
import BridgeLinkCore
import SwiftUI

struct MediaButtons: View {
    var model: LinkModel
    @Environment(\.pageStamp) private var pageStamp

    var body: some View {
        let _ = pageStamp
        let parts = DeskWords.nowParts(model.nowPlaying)
        ThemeCard {
            ThemeCardHeader(title: "Music settings") { EmptyView() }
            HStack(spacing: Theme.s12) {
                SongArt(base64: model.nowArt, size: 48)
                VStack(alignment: .leading, spacing: Theme.s2) {
                    Text(parts.title).font(Theme.rowTitle).foregroundStyle(Theme.text).lineLimit(1)
                    if !parts.artist.isEmpty {
                        Text(parts.artist).font(Theme.caption).foregroundStyle(Theme.secondary).lineLimit(1)
                    }
                }
                .accessibilityElement(children: .combine)
                .accessibilityLabel(model.nowPlaying)
                Spacer(minLength: Theme.s0)
            }
            Text("Phone buttons control this Mac. These buttons control the phone. Song art is sent only when it is small.")
                .font(Theme.caption).foregroundStyle(Theme.secondary)
                .fixedSize(horizontal: false, vertical: true)
            HStack(spacing: Theme.s8) {
                ThemeButton("Play", symbol: "play.fill", height: 32, expands: true) { model.sendMedia("play") }
                ThemeButton("Pause", symbol: "pause.fill", height: 32, expands: true) { model.sendMedia("pause") }
            }
            HStack(spacing: Theme.s8) {
                ThemeButton("Previous", symbol: "backward.fill", height: 32, expands: true) { model.sendMedia("previous") }
                ThemeButton("Next", symbol: "forward.fill", height: 32, expands: true) { model.sendMedia("next") }
            }
            PhoneVolume(model: model)
            Text("If the media keys do nothing, allow BridgeLink in Accessibility.")
                .font(Theme.caption).foregroundStyle(Theme.secondary)
                .fixedSize(horizontal: false, vertical: true)
        }
    }
}

/// Clipboard history rows. The page puts them inside its History card.
struct ClipHistoryPane: View {
    var model: LinkModel
    @Environment(\.pageStamp) private var pageStamp

    var body: some View {
        let _ = pageStamp
        let rows = StageFour.search(model.clips, model.clipQuery)
        if rows.isEmpty {
            Text("Nothing in clipboard history yet.")
                .font(Theme.body)
                .foregroundStyle(Theme.secondary)
                .frame(maxWidth: .infinity, minHeight: 80)
        } else {
            LazyVStack(alignment: .leading, spacing: Theme.s0) {
                ForEach(Array(rows.prefix(12).enumerated()), id: \.offset) { index, clip in
                    if index > 0 { ThemeDivider() }
                    HStack(spacing: Theme.s12) {
                        ThemeWell(symbol: symbol(DeskWords.clipKind(clip.text)))
                        VStack(alignment: .leading, spacing: Theme.s2) {
                            Text(clip.text.replacingOccurrences(of: "\n", with: " "))
                                .font(Theme.rowTitle)
                                .foregroundStyle(Theme.text)
                                .lineLimit(1)
                                .truncationMode(.tail)
                            HStack(spacing: Theme.s6) {
                                Text(clipWhen(clip.at))
                                    .font(Theme.caption)
                                    .foregroundStyle(Theme.secondary)
                                if clip.pinned {
                                    ThemeTag(text: "Pinned", symbol: "pin", kind: .mint)
                                }
                            }
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        ThemeIconButton(symbol: clip.pinned ? "pin.slash" : "pin", helpText: clip.pinned ? "Unpin" : "Pin") { model.pinClip(clip.id) }
                        ThemeIconButton(symbol: "doc.on.doc", helpText: "Use") { model.useClip(clip.id) }
                        ThemeIconButton(symbol: "trash", helpText: "Delete", tint: Theme.dangerText) { model.deleteClip(clip.id) }
                    }
                    .padding(.vertical, Theme.s8)
                }
            }
        }
    }

    private func symbol(_ kind: String) -> String {
        switch kind {
        case "link": return "link"
        case "number": return "number"
        default: return "text.alignleft"
        }
    }
}

struct LockPane: View {
    var model: LinkModel
    @Environment(\.pageStamp) private var pageStamp

    var body: some View {
        let _ = pageStamp
        ThemeCard {
            Text("The phone watches this Mac over Bluetooth. A weak signal for a while locks the screen. BridgeLink never unlocks the Mac.")
                .font(Theme.caption)
                .foregroundStyle(Theme.secondary)
                .fixedSize(horizontal: false, vertical: true)
            FlagToggle(
                symbol: "lock",
                title: "Lock when the phone leaves",
                isOn: Binding(get: { model.lockOn }, set: { model.setLock(on: $0) })
            )
            FlagToggle(
                symbol: "desktopcomputer",
                title: "I am at my desk",
                caption: "Skips the lock",
                isOn: Binding(get: { model.atDesk }, set: { model.setDesk($0) })
            )
            HStack(spacing: Theme.s12) {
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
            HStack(spacing: Theme.s12) {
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
            ThemeButton("Save lock settings", symbol: "checkmark", kind: .accent, expands: false) {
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
