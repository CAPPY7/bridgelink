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
    @State private var chosen = ""
    @State private var query = ""
    @State private var composing = false

    var body: some View {
        let _ = pageStamp
        let all = DeskWords.conversations(board.messages)
        let shown = DeskWords.searchConversations(all, query)
        let current = all.contains(where: { $0.address == chosen }) ? chosen : (all.first?.address ?? "")
        ThemePage {
            ThemeTitle(text: "Messages") {
                HStack(spacing: Theme.s8) {
                    ThemeButton("New text", symbol: "square.and.pencil", kind: composing ? .soft : .secondary) {
                        composing.toggle()
                    }
                    ThemeButton("Refresh", symbol: "arrow.clockwise") { model.askSms() }
                }
            }
            Text("Texts from the paired phone. Allow SMS on the phone first. A sideloaded phone may need Allow restricted settings.")
                .font(Theme.listen)
                .foregroundStyle(Theme.secondary)
                .fixedSize(horizontal: false, vertical: true)
            LoadStatus(sentence: model.loads.sentence("messages"), failed: model.loads.failed("messages")) {
                model.askSms()
            }
            if composing || all.isEmpty {
                newText
            }
            if all.isEmpty && !model.loads.failed("messages") && !model.loads.loading("messages") {
                ThemeEmpty(
                    title: "No texts yet",
                    line: "Turn texts on from the phone Messages page, then tap Refresh.",
                    height: 178
                )
            } else if !all.isEmpty {
                SplitColumns(fixed: Theme.messageList, side: .leading, minimum: 640) {
                    conversationList(shown, current: current)
                    threadCard(current)
                }
            }
        }
    }

    private var newText: some View {
        ThemeCard {
            ThemeCardHeader(title: "New text") { EmptyView() }
            ThemeField(placeholder: "Phone number", text: Binding(get: { model.smsTo }, set: { model.smsTo = $0 }), symbol: "phone")
            ThemeField(placeholder: "Message", text: Binding(get: { model.smsBody }, set: { model.smsBody = $0 }), axis: .vertical)
            HStack(spacing: Theme.s12) {
                ThemeButton("Send text", symbol: "paperplane", kind: .accent, expands: false) { model.sendSms() }
                Spacer(minLength: Theme.s8)
                simPicker
            }
        }
    }

    @ViewBuilder private var simPicker: some View {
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

    private func conversationList(_ list: [DeskWords.Conversation], current: String) -> some View {
        ThemeCard(pad: 12) {
            ThemeField(placeholder: "Search texts", text: $query, focus: model.searchFocus, symbol: "magnifyingglass")
            // Round feedback2: the list scrolls in its own box instead of stretching the page.
            ScrollView {
            LazyVStack(alignment: .leading, spacing: Theme.s2) {
                ForEach(list.prefix(40)) { item in
                    Button {
                        chosen = item.address
                    } label: {
                        HStack(spacing: Theme.s10) {
                            SmsAvatar(address: item.address)
                            VStack(alignment: .leading, spacing: Theme.s2) {
                                HStack(spacing: Theme.s6) {
                                    Text(item.address)
                                        .font(Theme.rowTitle)
                                        .foregroundStyle(item.address == current ? Theme.selectedText : Theme.text)
                                        .lineLimit(1)
                                    Spacer(minLength: Theme.s4)
                                    Text(DeskWords.smsTime(item.last.at))
                                        .font(Theme.small)
                                        .foregroundStyle(Theme.faint)
                                }
                                Text(item.last.body)
                                    .font(Theme.caption)
                                    .foregroundStyle(Theme.secondary)
                                    .lineLimit(1)
                            }
                        }
                        .padding(.horizontal, Theme.s8)
                        .padding(.vertical, Theme.s8)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(
                            RoundedRectangle(cornerRadius: Theme.radiusL, style: .continuous)
                                .fill(item.address == current ? Theme.selected : Color.clear)
                        )
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .accessibilityElement(children: .combine)
                    .accessibilityLabel("Texts with \(item.address)")
                    .accessibilityAddTraits(item.address == current ? AccessibilityTraits.isSelected : AccessibilityTraits())
                }
            }
            }
            .frame(maxHeight: ListBox.height)
        }
    }

    private func threadCard(_ address: String) -> some View {
        let texts = DeskWords.thread(board.messages, address: address).suffix(40)
        return ThemeCard(pad: 0) {
            HStack(spacing: Theme.s10) {
                SmsAvatar(address: address)
                VStack(alignment: .leading, spacing: Theme.s2) {
                    Text(address).font(Theme.rowTitle).foregroundStyle(Theme.text).lineLimit(1)
                    Text(texts.count == 1 ? "1 text" : "\(texts.count) texts")
                        .font(Theme.caption)
                        .foregroundStyle(Theme.secondary)
                }
                Spacer(minLength: Theme.s0)
            }
            .padding(.horizontal, Theme.s16)
            .padding(.top, Theme.s14)
            ThemeDivider()
            ScrollViewReader { reader in
                ScrollView {
                    LazyVStack(alignment: .leading, spacing: Theme.s8) {
                        ForEach(Array(texts)) { sms in
                            SmsBubble(sms: sms).id(sms.id)
                        }
                    }
                    .padding(.horizontal, Theme.s16)
                }
                .frame(maxHeight: ListBox.height)
                // The newest text is at the bottom, like Messages.
                .onAppear { if let last = texts.last { reader.scrollTo(last.id, anchor: .bottom) } }
                .onChange(of: texts.count) { _ in if let last = texts.last { reader.scrollTo(last.id, anchor: .bottom) } }
            }
            ThemeDivider()
            HStack(spacing: Theme.s8) {
                ThemeField(
                    placeholder: "Text \(address)",
                    text: Binding(get: { model.smsBody }, set: { model.smsBody = $0 }),
                    onSubmit: { send(to: address) }
                )
                simPicker
                ThemeButton("Send text", symbol: "paperplane", kind: .accent, height: 40, expands: false) { send(to: address) }
            }
            .padding(.horizontal, Theme.s16)
            .padding(.bottom, Theme.s14)
        }
    }

    private func send(to address: String) {
        model.smsTo = address
        model.sendSms()
    }
}

/// Round initials (or a person) in a colour picked from the number.
private struct SmsAvatar: View {
    let address: String

    var body: some View {
        let colors = ThemeTokens.badge.avatars
        let fill = colors[DeskWords.colorIndex(address, count: colors.count)]
        let letters = DeskWords.initials(address)
        ZStack {
            Circle().fill(Theme.fixed(fill))
            if letters.isEmpty {
                Image(systemName: "person.fill").font(Theme.rowTitle)
            } else {
                Text(letters).font(Theme.mark)
            }
        }
        .foregroundStyle(Theme.onHero)
        .frame(width: 36, height: 36)
        .accessibilityHidden(true)
    }
}

/// A text in the thread: from the phone on the left, sent from here on the right in teal.
private struct SmsBubble: View {
    let sms: StageFive.Sms

    var body: some View {
        HStack(spacing: Theme.s0) {
            if !sms.incoming { Spacer(minLength: Theme.s32 * 2) }
            VStack(alignment: sms.incoming ? .leading : .trailing, spacing: Theme.s2) {
                Text(sms.body)
                    .font(Theme.body)
                    .foregroundStyle(sms.incoming ? Theme.text : Theme.onAccent)
                    .padding(.horizontal, Theme.s12)
                    .padding(.vertical, Theme.s8)
                    .background(
                        RoundedRectangle(cornerRadius: Theme.radiusL + 2, style: .continuous)
                            .fill(sms.incoming ? Theme.mintSoft : Theme.accent)
                    )
                    .textSelection(.enabled)
                Text(DeskWords.smsTime(sms.at))
                    .font(Theme.small)
                    .foregroundStyle(Theme.faint)
            }
            if sms.incoming { Spacer(minLength: Theme.s32 * 2) }
        }
        .accessibilityElement(children: .combine)
        .accessibilityLabel((sms.incoming ? "From " : "To ") + sms.address + ": " + sms.body)
    }
}

struct SharedPane: View {
    var model: LinkModel
    @Environment(\.pageStamp) private var pageStamp

    var body: some View {
        let _ = pageStamp
        let state = DeskWords.folderState(on: model.folderOn, paused: model.folderPaused)
        let path = model.folderPath.isEmpty ? "BridgeLink Shared in your home folder" : model.folderPath
        ThemePage {
            ThemeTitle(text: "Shared Folder") {
                ThemeTag(text: state, kind: state == "In sync" ? .ok : .plain)
            }
            ThemeCard(pad: 20) {
                HStack(alignment: .center, spacing: Theme.s16) {
                    folderTile("laptopcomputer", "This Mac", (path as NSString).lastPathComponent)
                    VStack(spacing: Theme.s6) {
                        Image(systemName: "arrow.triangle.2.circlepath")
                            .font(Theme.statusTitle)
                            .foregroundStyle(Theme.accent)
                            .frame(width: 56, height: 56)
                            .background(Circle().fill(Theme.mint))
                        Text(state).font(Theme.small).foregroundStyle(Theme.secondary)
                    }
                    .accessibilityElement(children: .ignore)
                    .accessibilityLabel("Shared folder \(state)")
                    folderTile("iphone.gen3", "Phone", "BridgeLink Shared")
                }
                Text(path)
                    .font(Theme.caption)
                    .foregroundStyle(Theme.text)
                    .textSelection(.enabled)
                HStack(spacing: Theme.s12) {
                    ThemeButton("Show in Finder", symbol: "folder") { model.revealFolder() }
                    ThemeButton("Sync now", symbol: "arrow.triangle.2.circlepath", kind: .accent) { model.pushFolder() }
                }
            }
            ThemeCard {
                VStack(alignment: .leading, spacing: Theme.s0) {
                    FlagToggle(
                        symbol: "arrow.triangle.2.circlepath",
                        title: "Sync the shared folder",
                        isOn: Binding(get: { model.folderOn }, set: { model.setShared($0) })
                    )
                    .padding(.vertical, Theme.s8)
                    ThemeDivider()
                    FlagToggle(
                        symbol: "pause",
                        title: "Pause",
                        isOn: Binding(get: { model.folderPaused }, set: { model.setFolderPaused($0) })
                    )
                    .padding(.vertical, Theme.s8)
                }
            }
            ThemeCard {
                ThemeCardHeader(title: "How it works") { EmptyView() }
                Text("This Mac folder stays in sync with the phone folder. A file that changed on both sides is kept, and the other copy is saved with conflict in its name. Files over 4 GB are skipped.")
                    .font(Theme.body)
                    .foregroundStyle(Theme.secondary)
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
    }

    private func folderTile(_ symbol: String, _ title: String, _ line: String) -> some View {
        HStack(spacing: Theme.s12) {
            ThemeWell(symbol: symbol, size: 44)
            VStack(alignment: .leading, spacing: Theme.s2) {
                Text(title).font(Theme.tileTitle).foregroundStyle(Theme.text)
                Text(line).font(Theme.caption).foregroundStyle(Theme.secondary).lineLimit(1).truncationMode(.middle)
            }
        }
        .padding(Theme.s12)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(RoundedRectangle(cornerRadius: Theme.radiusL + 2, style: .continuous).fill(Theme.mintSoft))
        .overlay(RoundedRectangle(cornerRadius: Theme.radiusL + 2, style: .continuous).stroke(Theme.cardBorder, lineWidth: 1))
        .accessibilityElement(children: .combine)
    }
}
