import AppKit
import SwiftUI
import BridgeLinkCore

struct DeskDetail: View {
    var model: LinkModel
    @Binding var tab: DeskTab
    @State var inboxFilter = "Notifications"
    @State var inboxQuery = ""
    @State var fileFilter = "all"
    @State var openScans = UserDefaults.standard.object(forKey: "openScans") as? Bool ?? false

    var body: some View {
        content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(Theme.window)
    }

    @ViewBuilder private var content: some View {
        switch tab {
        case .home:
            HomeWatch(
                session: model.session,
                notes: model.notes,
                fileArea: model.fileArea,
                media: model.media,
                settings: model.settings,
                track: model.track,
                loads: model.loads
            ) { home }
        case .notifications:
            NotifyWatch(notify: model.notify, notes: model.notes, loads: model.loads) { notifications }
        case .messages:
            MessageWatch(sms: model.sms, loads: model.loads, board: model.texts) { MessagesPane(model: model) }
        case .files:
            FileWatch(fileArea: model.fileArea, notes: model.notes, loads: model.loads) { files }
        case .photos:
            PhotoWatch(photos: model.photos, grid: model.photoGrid, loads: model.loads) { PhotosPane(model: model) }
        case .clipboard:
            ClipWatch(clips: model.clipsArea, notify: model.notify, notes: model.notes) { clipboard }
        case .shared:
            SharedWatch(fileArea: model.fileArea, session: model.session) { SharedPane(model: model) }
        case .mirror:
            MirrorPane(model: model)
        case .webcam:
            WebcamPane(model: model)
        case .devices:
            DeviceWatch(session: model.session, settings: model.settings) { devices }
        case .settings:
            SettingsWatch(settings: model.settings, track: model.track, photos: model.photos, media: model.media) { settings }
        }
    }

    private var home: some View {
        ThemePage {
            ThemeTitle(text: "Home") {
                if !model.macBattery.isEmpty {
                    ThemeMeta(text: "Mac battery \(model.macBattery)")
                }
            }
            HomeHero(
                phase: model.phase,
                host: listenHost,
                port: model.listenPort,
                phoneBattery: model.phoneBattery,
                macBattery: model.macBattery,
                pairedCount: model.phoneList.count
            ) { tab = .devices }
            .accessibilityLabel(MacLinkFace.line(model.phase, host: listenHost, port: model.listenPort, paired: model.phoneList.count))
            if TrackpadAsk.shows(model.trackpadAsk) {
                TrackpadAskBanner(model: model)
            }
            if !model.autoBanner.isEmpty {
                ThemeCard {
                    Text(model.autoBanner).font(Theme.body).foregroundStyle(Theme.text)
                    ThemeButton("Keep on", expands: false) { model.keepAutoOn() }
                }
            }
            if model.fileSending {
                sendingCard(cancelKind: .secondary, showsResult: true)
            }
            if !model.fileArea.receiveId.isEmpty {
                receivingCard(cancelKind: .secondary)
            }
            quickActions
            SplitColumns(fixed: Theme.sideColumn + 40) {
                recentCard
                nowPlayingCard
            }
        }
    }

    /// The transfer card on Home and Files.
    func sendingCard(cancelKind: ThemeButton.Kind, showsResult: Bool) -> some View {
        ThemeCard {
            HStack(spacing: Theme.s12) {
                FileBadge(kind: DeskWords.fileKind(model.transfer.label))
                VStack(alignment: .leading, spacing: Theme.s2) {
                    Text(model.transfer.label.isEmpty ? "Sending…" : model.transfer.label)
                        .font(Theme.rowTitle)
                        .foregroundStyle(Theme.text)
                        .lineLimit(1)
                        .truncationMode(.middle)
                    Text(model.transfer.detail)
                        .font(Theme.caption)
                        .foregroundStyle(Theme.secondary)
                    Text(DeskWords.toPhone(phoneTitle(model.phase)))
                        .font(Theme.caption)
                        .foregroundStyle(Theme.secondary)
                    if !model.transfer.amountLine.isEmpty {
                        Text(model.transfer.amountLine)
                            .font(Theme.caption)
                            .foregroundStyle(Theme.secondary)
                    }
                }
                Spacer(minLength: Theme.s8)
                ThemeButton("Cancel", kind: cancelKind, expands: false) { model.cancelSend() }
            }
            ProgressView(value: Double(model.transfer.percent), total: 100)
                .tint(Theme.accent)
            if showsResult && model.transfer.failed {
                Text("Could not send that file.")
                    .font(Theme.body)
                    .foregroundStyle(Theme.text)
            } else if showsResult && model.transfer.done {
                Text("Sent. Show in Finder from Files.")
                    .font(Theme.body)
                    .foregroundStyle(Theme.text)
            }
        }
    }

    /// A file the phone is sending here: name, percent, speed, time left, and Cancel.
    func receivingCard(cancelKind: ThemeButton.Kind) -> some View {
        let pace = model.fileArea.receive
        return ThemeCard {
            HStack(spacing: Theme.s12) {
                FileBadge(kind: DeskWords.fileKind(model.fileArea.receiveName))
                VStack(alignment: .leading, spacing: Theme.s2) {
                    Text(pace.label.isEmpty ? "Receiving from the phone…" : pace.label)
                        .font(Theme.rowTitle)
                        .foregroundStyle(Theme.text)
                        .lineLimit(1)
                        .truncationMode(.middle)
                    Text(pace.detail)
                        .font(Theme.caption)
                        .foregroundStyle(Theme.secondary)
                    Text(DeskWords.fromPhone(phoneTitle(model.phase)))
                        .font(Theme.caption)
                        .foregroundStyle(Theme.secondary)
                    if !pace.amountLine.isEmpty {
                        Text(pace.amountLine)
                            .font(Theme.caption)
                            .foregroundStyle(Theme.secondary)
                    }
                }
                Spacer(minLength: Theme.s8)
                ThemeButton("Cancel", kind: cancelKind, expands: false) { model.cancelReceive() }
                    .help("Stop this file on both devices")
            }
            ProgressView(value: Double(pace.percent), total: 100)
                .tint(Theme.accent)
            Text(DeskWords.receiveHint)
                .font(Theme.caption)
                .foregroundStyle(Theme.secondary)
        }
    }

    var listenHost: String {
        if !model.chosenAddress.isEmpty && model.chosenAddress != "No Wi-Fi address yet" { return model.chosenAddress }
        if !model.addresses.isEmpty { return model.addresses }
        return "this Mac"
    }

    var phoneBatteryValue: String {
        let raw = model.phoneBattery
        if raw.isEmpty { return "–" }
        if let range = raw.range(of: #"\d+%"#, options: .regularExpression) {
            return String(raw[range])
        }
        return raw
    }

    private var quickActions: some View {
        VStack(alignment: .leading, spacing: Theme.s12) {
            TileGrid {
                QuickTile(symbol: "arrow.up.doc", title: "Send file", caption: "To your phone") { model.pickFile() }
                QuickTile(symbol: "doc.on.clipboard", title: "Send clipboard", caption: "What you copied") { model.sendClipboard() }
                QuickTile(symbol: "bell.and.waves.left.and.right", title: "Ring phone", caption: "Find it nearby") { model.ring() }
                QuickTile(symbol: "bell.slash", title: "Stop ring", caption: "Quiet the phone") { model.stopRing() }
            }
            HStack(spacing: Theme.s12) {
                ThemeField(
                    placeholder: "Type a note or paste a link for your phone",
                    text: Binding(get: { model.draft }, set: { model.draft = $0 }),
                    onSubmit: { model.sendNoteOrLink() },
                    focus: model.searchFocus,
                    symbol: "note.text"
                )
                ThemeButton("Send", symbol: "paperplane", kind: .accent, height: 40, expands: false) { model.sendNoteOrLink() }
            }
        }
    }

    private var recentCard: some View {
        ThemeCard {
            ThemeCardHeader(title: "Recent activity") {
                ActivityClear { ActivityActions.onClear(model) }
            }
            if model.activity.isEmpty {
                Text(model.lines.first ?? "Nothing yet.").font(Theme.body).foregroundStyle(Theme.secondary)
            } else {
                VStack(alignment: .leading, spacing: Theme.s0) {
                    ForEach(Array(model.activity.prefix(3).enumerated()), id: \.offset) { index, entry in
                        if index > 0 { ThemeDivider() }
                        ActivityLine(shown: HistoryWords.row(line: entry.line, at: entry.at)) {
                            ActivityActions.onRow(model, line: entry.line)
                        }
                        .padding(.vertical, Theme.s8)
                    }
                }
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private var nowPlayingCard: some View {
        let parts = DeskWords.nowParts(model.nowPlaying)
        return ThemeCard {
            ThemeCardHeader(title: "Now playing") { EmptyView() }
            HStack(spacing: Theme.s12) {
                SongArt(base64: model.nowArt)
                VStack(alignment: .leading, spacing: Theme.s2) {
                    Text(parts.title)
                        .font(Theme.nowPlaying)
                        .foregroundStyle(Theme.text)
                        .lineLimit(2)
                    if !parts.artist.isEmpty {
                        Text(parts.artist)
                            .font(Theme.caption)
                            .foregroundStyle(Theme.secondary)
                            .lineLimit(1)
                    }
                }
                .accessibilityElement(children: .combine)
                Spacer(minLength: Theme.s0)
            }
            HStack(spacing: Theme.s14) {
                Spacer(minLength: Theme.s0)
                ThemeRoundButton(symbol: "backward.fill", helpText: "Previous") { model.sendMedia("previous") }
                ThemeRoundButton(symbol: parts.playing ? "pause.fill" : "play.fill", helpText: parts.playing ? "Pause" : "Play", primary: true) {
                    model.sendMedia(parts.playing ? "pause" : "play")
                }
                ThemeRoundButton(symbol: "forward.fill", helpText: "Next") { model.sendMedia("next") }
                Spacer(minLength: Theme.s0)
            }
            // Phone volume uses the same quieter / slider / louder control as the menu bar.
            PhoneVolume(model: model)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private var notifications: some View {
        ThemePage {
            ThemeTitle(text: "Notifications") {
                HStack(spacing: Theme.s8) {
                    ThemeButton("Dismiss on the phone", symbol: "bell.slash") { model.dismissNotification() }
                    ThemeButton("Allow notifications", kind: .accent) { model.notifications() }
                }
            }
            // Chips, not a ViewThatFits: each piece is built once so the page switch stays fast.
            HStack(spacing: Theme.s8) {
                ForEach(["Notifications", "All", "Messages", "Files"], id: \.self) { name in
                    ThemeChip(title: name, on: inboxFilter == name) { inboxFilter = name }
                }
            }
            .accessibilityElement(children: .contain)
            .accessibilityLabel("Inbox filter")
            SplitColumns {
                VStack(alignment: .leading, spacing: Theme.s12) {
                    ThemeField(
                        placeholder: "Search (passwords and codes are never shown)",
                        text: $inboxQuery,
                        focus: model.searchFocus,
                        symbol: "magnifyingglass"
                    )
                    LoadStatus(sentence: model.loads.sentence("notifications"), failed: model.loads.failed("notifications")) {
                        model.reloadNotes()
                    }
                    inboxList
                }
                VStack(alignment: .leading, spacing: Theme.s16) {
                    ThemeCard {
                        ThemeCardHeader(title: "Settings") { EmptyView() }
                        VStack(alignment: .leading, spacing: Theme.s0) {
                            FlagToggle(
                                symbol: "bell.badge",
                                title: "Mirror notifications",
                                caption: "Show phone notifications on this Mac",
                                isOn: Binding(get: { model.mirrorOn }, set: { model.setMirror($0) })
                            )
                            .padding(.vertical, Theme.s8)
                            ThemeDivider()
                            FlagToggle(
                                symbol: "text.bubble",
                                title: "Show notification text",
                                caption: "Only while this Mac is unlocked. Otherwise just the app name shows.",
                                isOn: Binding(get: { model.showNotificationText }, set: { model.setShowNotificationText($0) })
                            )
                            .padding(.vertical, Theme.s8)
                            ThemeDivider()
                            FlagToggle(
                                symbol: "moon",
                                title: "Quiet while the phone is in Do Not Disturb",
                                isOn: Binding(get: { model.dndSync }, set: { model.setDndSync($0) })
                            )
                            .padding(.vertical, Theme.s8)
                        }
                    }
                    ThemeCard {
                        ThemeCardHeader(title: "More") { EmptyView() }
                        if model.canReply {
                            ThemeField(placeholder: "Reply", text: Binding(get: { model.replyDraft }, set: { model.replyDraft = $0 }))
                            ThemeButton("Send reply", symbol: "arrowshape.turn.up.left", kind: .accent, expands: false) { model.replyToNotification() }
                        }
                        Text("Notification text is shown only while this Mac is unlocked and that switch is on. Otherwise only the app name is shown.")
                            .font(Theme.caption).foregroundStyle(Theme.secondary)
                            .fixedSize(horizontal: false, vertical: true)
                        Text("When Do Not Disturb sync is on and macOS has allowed Focus, this Mac tells the phone. If Focus is not allowed, nothing is sent.")
                            .font(Theme.caption).foregroundStyle(Theme.secondary)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                }
            }
        }
    }

    private var inboxList: some View {
        let rows = inboxLines()
        return Group {
            if rows.isEmpty && !model.loads.failed("notifications") && !model.loads.loading("notifications") {
                ThemeEmpty(
                    title: inboxFilter == "Notifications" ? "No phone notifications yet" : "Nothing in the inbox yet",
                    line: inboxFilter == "Notifications"
                        ? "When notification mirroring is on, new alerts from your phone appear here."
                        : "Notifications, texts and received files show up here.",
                    height: 178
                )
            } else {
                // Round feedback2: the list scrolls inside its own box, so the page stays one screen.
                ThemeCard {
                    ScrollView {
                        LazyVStack(alignment: .leading, spacing: Theme.s0) {
                            ForEach(Array(rows.prefix(ListBox.rows).enumerated()), id: \.offset) { index, line in
                                if index > 0 { ThemeDivider() }
                                InboxRow(shown: line)
                            }
                        }
                    }
                    .frame(maxHeight: ListBox.height)
                }
            }
        }
    }

    private func inboxLines() -> [String] {
        let query = inboxQuery.trimmingCharacters(in: .whitespacesAndNewlines)
        return model.activity.compactMap { entry in
            let line = entry.line
            if Features.sensitiveText(line) || looksSensitive(line) { return nil }
            if !query.isEmpty && !line.localizedCaseInsensitiveContains(query) { return nil }
            let lower = line.lowercased()
            let keep: Bool
            switch inboxFilter {
            case "Notifications":
                keep = lower.contains("notification") || lower.contains("notify") || lower.contains("banner")
            case "Messages":
                keep = lower.contains("text") || lower.contains("message") || lower.contains("sms")
            case "Files":
                keep = lower.contains("file")
            default:
                keep = true
            }
            return keep ? HistoryWords.row(line: line, at: entry.at) : nil
        }
    }

    private var files: some View {
        ThemePage {
            ThemeTitle(text: "Files") { ThemeMeta(text: "Sent and received") }
            sendBar
            LoadStatus(sentence: model.loads.sentence("files"), failed: model.loads.failed("files")) {
                model.pickFile()
            }
            if model.fileSending {
                sendingCard(cancelKind: .danger, showsResult: false)
            }
            if !model.fileArea.receiveId.isEmpty {
                receivingCard(cancelKind: .danger)
            }
            HStack(spacing: Theme.s12) {
                Text("Transfers").font(Theme.cardTitle).foregroundStyle(Theme.text).accessibilityAddTraits(.isHeader)
                ThemeChoices(
                    options: [("All", "all"), ("Received", "received"), ("Sent", "sent")],
                    value: $fileFilter,
                    access: "Show files"
                )
                .frame(width: 260)
                Spacer()
            }
            fileList
        }
    }

    /// Round feedback2: the big dashed "Drop files here" box is gone. One plain row and one button.
    /// Dropping on the window or the menu-bar icon still sends.
    private var sendBar: some View {
        ThemeCard {
            HStack(spacing: Theme.s12) {
                ThemeWell(symbol: "arrow.up.doc")
                VStack(alignment: .leading, spacing: Theme.s2) {
                    Text("Send files to your phone")
                        .font(Theme.rowTitle)
                        .foregroundStyle(Theme.text)
                    Text("Folders are sent as a zip. Up to 4 GB per file. The phone asks where to save.")
                        .font(Theme.caption)
                        .foregroundStyle(Theme.secondary)
                        .fixedSize(horizontal: false, vertical: true)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                ThemeButton("Choose files", symbol: "folder", kind: .accent, expands: false) { model.pickFile() }
            }
        }
    }

    private var fileList: some View {
        let lines = model.activity.filter { entry in
            let lower = entry.line.lowercased()
            return lower.contains("file") && !Features.sensitiveText(entry.line) && !looksSensitive(entry.line)
        }
        .map { HistoryWords.row(line: $0.line, at: $0.at) }
        .filter { DeskWords.fileMatches($0, filter: fileFilter) }
        return Group {
            if lines.isEmpty && !model.loads.failed("files") && !model.loads.loading("files") {
                ThemeEmpty(title: "No files yet", line: "Files you send and receive will show here.", height: 178)
            } else {
                ThemeCard {
                    ScrollView {
                        LazyVStack(alignment: .leading, spacing: Theme.s0) {
                            ForEach(Array(lines.prefix(ListBox.rows).enumerated()), id: \.offset) { index, line in
                                if index > 0 { ThemeDivider() }
                                FileRow(shown: line)
                            }
                        }
                    }
                    .frame(maxHeight: ListBox.height)
                }
            }
        }
    }
}

/// Lists that grow (Notifications, Files, Messages) scroll inside a box of this height.
enum ListBox {
    static let height: CGFloat = 420
    static let rows = 100
}

/// One inbox line: a well for the kind, the title, and the time underneath.
struct InboxRow: View {
    let shown: String

    var body: some View {
        let parts = DeskWords.rowParts(shown)
        HStack(alignment: .center, spacing: Theme.s12) {
            ThemeWell(symbol: symbol)
            VStack(alignment: .leading, spacing: Theme.s2) {
                Text(parts.title)
                    .font(Theme.rowTitle)
                    .foregroundStyle(Theme.text)
                    .lineLimit(2)
                if !parts.sub.isEmpty {
                    Text(parts.sub)
                        .font(Theme.caption)
                        .foregroundStyle(Theme.secondary)
                        .lineLimit(1)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .padding(.vertical, Theme.s8)
        .accessibilityElement(children: .combine)
    }

    private var symbol: String {
        let lower = shown.lowercased()
        if lower.contains("file") { return "doc" }
        if lower.contains("text") || lower.contains("message") || lower.contains("sms") { return "message" }
        if lower.contains("call") { return "phone" }
        return "bell"
    }
}

/// One file in the Transfers list: the coloured badge, the name cut in the middle, and the line under it.
struct FileRow: View {
    let shown: String

    var body: some View {
        let parts = DeskWords.rowParts(shown)
        let name = DeskWords.fileName(parts.title)
        HStack(alignment: .center, spacing: Theme.s12) {
            FileBadge(kind: DeskWords.fileKind(name))
            VStack(alignment: .leading, spacing: Theme.s2) {
                Text(FileNameFit.middle(parts.title, max: 64))
                    .font(Theme.rowTitle)
                    .foregroundStyle(Theme.text)
                    .lineLimit(2)
                if !parts.sub.isEmpty {
                    Text(parts.sub)
                        .font(Theme.caption)
                        .foregroundStyle(Theme.secondary)
                        .lineLimit(1)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .padding(.vertical, Theme.s8)
        .accessibilityElement(children: .combine)
    }
}

