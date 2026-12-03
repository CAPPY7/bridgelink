import BridgeLinkCore
import SwiftUI

struct MessagesPane: View {
    var model: LinkModel
    @Environment(\.pageStamp) private var pageStamp

    var body: some View {
        let _ = pageStamp
        MessagesList(model: model, board: model.texts)
    }
}

private struct MessagesList: View {
    var model: LinkModel
    @ObservedObject var board: InboxBoard
    @Environment(\.pageStamp) private var pageStamp

    var body: some View {
        let _ = pageStamp
        ThemePage {
            ThemeTitle(text: "Messages") {
                ThemeButton("Refresh") { model.askSms() }
            }
            Text("Texts from the paired phone. Allow SMS on the phone first. A sideloaded phone may need Allow restricted settings.")
                .font(Theme.listen)
                .foregroundStyle(Theme.secondary)
                .fixedSize(horizontal: false, vertical: true)
            LoadStatus(sentence: model.loads.sentence("messages"), failed: model.loads.failed("messages")) {
                model.askSms()
            }
            ThemeCard {
                Text("New text").font(Theme.cardTitle).foregroundStyle(Theme.text)
                ThemeField(placeholder: "Phone number", text: Binding(get: { model.smsTo }, set: { model.smsTo = $0 }))
                ThemeField(placeholder: "Message", text: Binding(get: { model.smsBody }, set: { model.smsBody = $0 }), axis: .vertical)
                HStack(spacing: Theme.s12) {
                    ThemeButton("Send text", kind: .accent, expands: false) { model.sendSms() }
                    Spacer(minLength: Theme.s8)
                    if model.simCount > 1 {
                        Picker("SIM", selection: Binding(get: { model.smsSim }, set: { model.smsSim = $0 })) {
                            Text("SIM 1").tag(0)
                            Text("SIM 2").tag(1)
                        }
                        .pickerStyle(.segmented)
                        .frame(maxWidth: 220)
                        .accessibilityLabel("SIM")
                    }
                }
            }
            if board.messages.isEmpty && !model.loads.failed("messages") && !model.loads.loading("messages") {
                ThemeEmpty(
                    title: "No texts yet",
                    line: "Turn texts on from the phone Messages page, then tap Refresh.",
                    height: 178
                )
            } else {
                ThemeCard {
                    LazyVStack(alignment: .leading, spacing: Theme.s0) {
                        ForEach(Array(board.messages.prefix(40).enumerated()), id: \.offset) { index, sms in
                            if index > 0 { ThemeDivider().padding(.vertical, Theme.s8) }
                            VStack(alignment: .leading, spacing: Theme.s4) {
                                Text((sms.incoming ? "From " : "To ") + sms.address)
                                    .font(Theme.cardTitle)
                                    .foregroundStyle(Theme.text)
                                Text(sms.body)
                                    .font(Theme.body)
                                    .foregroundStyle(Theme.secondary)
                                    .lineLimit(4)
                            }
                        }
                    }
                }
            }
        }
    }
}

struct SharedPane: View {
    var model: LinkModel
    @Environment(\.pageStamp) private var pageStamp

    var body: some View {
        let _ = pageStamp
        ThemePage {
            ThemeTitle(text: "Shared Folder") { EmptyView() }
            ThemeCard {
                Text("This Mac folder stays in sync with the phone folder. A file that changed on both sides is kept, and the other copy is saved with BridgeLink conflict in the name. Files over 32 MB are skipped.")
                    .font(Theme.body)
                    .foregroundStyle(Theme.secondary)
                    .fixedSize(horizontal: false, vertical: true)
                Text(model.folderPath.isEmpty ? "BridgeLink Shared in your home folder" : model.folderPath)
                    .font(Theme.caption)
                    .foregroundStyle(Theme.text)
                    .textSelection(.enabled)
                FlagToggle(
                    title: "Sync the shared folder",
                    isOn: Binding(get: { model.folderOn }, set: { model.setShared($0) })
                )
                FlagToggle(
                    title: "Pause",
                    isOn: Binding(get: { model.folderPaused }, set: { model.setFolderPaused($0) })
                )
                HStack(spacing: Theme.s12) {
                    ThemeButton("Sync now") { model.pushFolder() }
                    ThemeButton("Show in Finder") { model.revealFolder() }
                }
            }
        }
    }
}
