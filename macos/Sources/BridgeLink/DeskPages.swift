import AppKit
import SwiftUI
import BridgeLinkCore

struct DeskDetail: View {
    var model: LinkModel
    @Binding var tab: DeskTab
    @State private var inboxFilter = "All"
    @State private var inboxQuery = ""
    @State private var openScans = UserDefaults.standard.object(forKey: "openScans") as? Bool ?? false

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
            SharedWatch(fileArea: model.fileArea) { SharedPane(model: model) }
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
                    Text("Mac battery \(model.macBattery)")
                        .font(Theme.caption)
                        .foregroundStyle(Theme.secondary)
                }
            }
            statusCard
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
                ThemeCard {
                    Text(model.transfer.label.isEmpty ? "Sending…" : model.transfer.label)
                        .font(Theme.body)
                        .foregroundStyle(Theme.text)
                    Text(model.transfer.detail)
                        .font(Theme.caption)
                        .foregroundStyle(Theme.secondary)
                    if !model.transfer.sizeLine.isEmpty {
                        Text(model.transfer.sizeLine)
                            .font(Theme.caption)
                            .foregroundStyle(Theme.secondary)
                    }
                    ProgressView(value: Double(model.transfer.percent), total: 100)
                        .tint(Theme.accent)
                    if model.transfer.failed {
                        Text("Could not send that file.")
                            .font(Theme.body)
                            .foregroundStyle(Theme.text)
                    } else if model.transfer.done {
                        Text("Sent. Show in Finder from Files.")
                            .font(Theme.body)
                            .foregroundStyle(Theme.text)
                    }
                    ThemeButton("Cancel", expands: false) { model.cancelSend() }
                }
            }
            statRow
            quickActions
            HStack(alignment: .top, spacing: Theme.s16) {
                recentCard
                nowPlayingCard
            }
            // Phone volume uses the same quieter / slider / louder control as the menu bar.
        }
    }

    private var statusCard: some View {
        ThemeCard(pad: 24, minHeight: 94) {
            HStack(spacing: Theme.s16) {
                Circle()
                    .fill(pairedNow ? Theme.connected : Theme.warning)
                    .frame(width: 12, height: 12)
                    .accessibilityLabel(MacLinkFace.label(MacLinkFace.look(model.phase)))
                VStack(alignment: .leading, spacing: Theme.s4) {
                    Text(statusTitle).font(Theme.statusTitle).foregroundStyle(Theme.text)
                    Text(statusCaption)
                        .font(Theme.listen)
                        .foregroundStyle(Theme.secondary)
                        .fixedSize(horizontal: false, vertical: true)
                }
                Spacer(minLength: Theme.s12)
                if case .paired = model.phase {
                    ThemeButton("Devices", kind: .secondary, expands: false) { tab = .devices }
                } else {
                    ThemeButton("Pair a phone", kind: .accent, expands: false) { tab = .devices }
                }
            }
        }
    }

    private var pairedNow: Bool {
        if case .paired = model.phase { return true }
        return false
    }

    private var statusTitle: String {
        if case .paired(let name) = model.phase { return name }
        return MacLinkFace.label(MacLinkFace.look(model.phase))
    }

    private var statusCaption: String {
        MacLinkFace.explain(model.phase, host: listenHost, port: model.listenPort)
    }

    private var listenHost: String {
        if !model.chosenAddress.isEmpty && model.chosenAddress != "No Wi-Fi address yet" { return model.chosenAddress }
        if !model.addresses.isEmpty { return model.addresses }
        return "this Mac"
    }

    private var statRow: some View {
        HStack(spacing: Theme.s16) {
            statCard("Phone battery", phoneBatteryValue, Theme.text)
            if !model.macBattery.isEmpty {
                statCard("Mac battery", model.macBattery, Theme.text)
            }
            statCard("Connection", connectionValue.0, connectionValue.1)
        }
    }

    private var phoneBatteryValue: String {
        let raw = model.phoneBattery
        if raw.isEmpty { return "–" }
        if let range = raw.range(of: #"\d+%"#, options: .regularExpression) {
            return String(raw[range])
        }
        return raw
    }

    private var connectionValue: (String, Color) {
        let look = MacLinkFace.look(model.phase)
        let color: Color
        switch look {
        case .connected: color = Theme.connected
        case .failed: color = Theme.failed
        default: color = Theme.warning
        }
        return (MacLinkFace.label(look), color)
    }

    private func statCard(_ title: String, _ value: String, _ color: Color) -> some View {
        VStack(alignment: .leading, spacing: Theme.s8) {
            Text(title).font(Theme.caption).foregroundStyle(Theme.secondary)
            Text(value).font(Theme.bigNumber).foregroundStyle(color).lineLimit(1).minimumScaleFactor(0.6)
        }
        .padding(Theme.s16)
        .frame(maxWidth: .infinity, minHeight: 94, alignment: .leading)
        .background(Theme.card)
        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 14, style: .continuous).stroke(Theme.cardBorder, lineWidth: 1))
    }

    private var quickActions: some View {
        ThemeCard {
            Text("Quick actions").font(Theme.caption).foregroundStyle(Theme.secondary)
            HStack(spacing: Theme.s12) {
                ThemeButton("Send file", expands: true) { model.pickFile() }
                ThemeButton("Send clipboard", expands: true) { model.sendClipboard() }
                ThemeButton("Ring phone", expands: true) { model.ring() }
                ThemeButton("Stop ring", expands: true) { model.stopRing() }
            }
            HStack(spacing: Theme.s12) {
                ThemeField(placeholder: "Type a note or paste a link for your phone", text: Binding(get: { model.draft }, set: { model.draft = $0 }), onSubmit: { model.sendNoteOrLink() }, focus: model.searchFocus)
                ThemeButton("Send", kind: .accent, expands: false) { model.sendNoteOrLink() }
            }
        }
    }

    private var recentCard: some View {
        ThemeCard {
            HStack(spacing: Theme.s8) {
                Text("Recent activity").font(Theme.caption).foregroundStyle(Theme.secondary)
                Spacer(minLength: Theme.s8)
                ActivityClear { ActivityActions.onClear(model) }
            }
            if model.activity.isEmpty {
                Text(model.lines.first ?? "Nothing yet.").font(Theme.body).foregroundStyle(Theme.secondary)
            } else {
                ForEach(Array(model.activity.prefix(3).enumerated()), id: \.offset) { _, entry in
                    ActivityLine(shown: HistoryWords.row(line: entry.line, at: entry.at)) {
                        ActivityActions.onRow(model, line: entry.line)
                    }
                }
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private var nowPlayingCard: some View {
        let playing = model.nowPlaying.hasPrefix("Playing")
        let title = model.nowPlaying.trimmingCharacters(in: .whitespacesAndNewlines)
        return ThemeCard {
            Text("Now playing").font(Theme.caption).foregroundStyle(Theme.secondary)
            Text(title.isEmpty ? "Nothing is playing" : title)
                .font(Theme.nowPlaying)
                .foregroundStyle(Theme.text)
                .lineLimit(2)
            // At the smallest window the card is narrow: the volume moves under the buttons
            // instead of squeezing "Previous" and "Pause" into "Pre…" and "Pa…".
            // One of each control. ViewThatFits built both arrangements, so the slider existed twice.
            BesideOrBelow(spacing: Theme.s8) {
                HStack(spacing: Theme.s8) { mediaButtons(playing) }
                PhoneVolume(model: model)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    @ViewBuilder
    private func mediaButtons(_ playing: Bool) -> some View {
        ThemeButton("Previous", height: 30) { model.sendMedia("previous") }
        ThemeButton(playing ? "Pause" : "Play", kind: .accent, height: 30) {
            model.sendMedia(playing ? "pause" : "play")
        }
        ThemeButton("Next", height: 30) { model.sendMedia("next") }
    }

    private var inboxFilterChoices: some View {
        ThemeChoices(
            options: [
                ("All", "All"),
                ("Notifications", "Notifications"),
                ("Messages", "Messages"),
                ("Files", "Files"),
            ],
            value: $inboxFilter,
            access: "Inbox filter"
        )
        .frame(minWidth: 440, maxWidth: 460)
    }

    private var inboxSearch: some View {
        ThemeField(placeholder: "Search (passwords and codes are never shown)", text: $inboxQuery, focus: model.searchFocus)
    }

    private var notifications: some View {
        ThemePage {
            ThemeTitle(text: "Notifications") {
                HStack(spacing: Theme.s8) {
                    ThemeButton("Dismiss on the phone") { model.dismissNotification() }
                    ThemeButton("Allow notifications", kind: .accent) { model.notifications() }
                }
            }
            ThemeCard {
                VStack(alignment: .leading, spacing: Theme.s0) {
                    FlagToggle(
                        title: "Mirror notifications",
                        caption: "Show phone notifications on this Mac",
                        isOn: Binding(get: { model.mirrorOn }, set: { model.setMirror($0) })
                    )
                    .padding(.vertical, Theme.s8)
                    ThemeDivider()
                    FlagToggle(
                        title: "Show notification text",
                        caption: "Only while this Mac is unlocked. Otherwise just the app name shows.",
                        isOn: Binding(get: { model.showNotificationText }, set: { model.setShowNotificationText($0) })
                    )
                    .padding(.vertical, Theme.s8)
                    ThemeDivider()
                    FlagToggle(
                        title: "Quiet while the phone is in Do Not Disturb",
                        isOn: Binding(get: { model.dndSync }, set: { model.setDndSync($0) })
                    )
                    .padding(.vertical, Theme.s8)
                }
            }
            // At the smallest window the search box moves under the filter, so "Notifications" is never cut to "Notificati…".
            ViewThatFits(in: .horizontal) {
                HStack(spacing: Theme.s12) {
                    inboxFilterChoices
                    inboxSearch.frame(minWidth: 280)
                }
                VStack(alignment: .leading, spacing: Theme.s12) {
                    inboxFilterChoices
                    inboxSearch
                }
            }
            LoadStatus(sentence: model.loads.sentence("notifications"), failed: model.loads.failed("notifications")) {
                model.reloadNotes()
            }
            inboxList
            ThemeSection(text: "More")
            ThemeCard {
                if model.canReply {
                    ThemeField(placeholder: "Reply", text: Binding(get: { model.replyDraft }, set: { model.replyDraft = $0 }))
                    ThemeButton("Send reply", kind: .accent, expands: false) { model.replyToNotification() }
                }
                Text("Notification text is shown only while this Mac is unlocked and that switch is on. Otherwise only the app name is shown.")
                    .font(Theme.caption).foregroundStyle(Theme.secondary)
                Text("When Do Not Disturb sync is on and macOS has allowed Focus, this Mac tells the phone. If Focus is not allowed, nothing is sent.")
                    .font(Theme.caption).foregroundStyle(Theme.secondary)
            }
        }
    }

    private var inboxList: some View {
        let rows = inboxLines()
        return Group {
            if rows.isEmpty && !model.loads.failed("notifications") && !model.loads.loading("notifications") {
                ThemeEmpty(
                    title: "Nothing in the inbox yet",
                    line: "Notifications, texts and received files show up here.",
                    height: 178
                )
            } else {
                ThemeCard {
                    LazyVStack(alignment: .leading, spacing: Theme.s0) {
                        ForEach(Array(rows.prefix(40).enumerated()), id: \.offset) { index, line in
                            if index > 0 { ThemeDivider().padding(.vertical, Theme.s8) }
                            Text(line).font(Theme.body).foregroundStyle(Theme.text).lineLimit(3)
                        }
                    }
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
            ThemeTitle(text: "Files") { EmptyView() }
            dropZone
            LoadStatus(sentence: model.loads.sentence("files"), failed: model.loads.failed("files")) {
                model.pickFile()
            }
            if model.fileSending {
                ThemeCard {
                    Text(model.transfer.label.isEmpty ? "Sending…" : model.transfer.label)
                        .font(Theme.body)
                        .foregroundStyle(Theme.text)
                    Text(model.transfer.detail)
                        .font(Theme.caption)
                        .foregroundStyle(Theme.secondary)
                    if !model.transfer.sizeLine.isEmpty {
                        Text(model.transfer.sizeLine)
                            .font(Theme.caption)
                            .foregroundStyle(Theme.secondary)
                    }
                    ProgressView(value: Double(model.transfer.percent), total: 100)
                        .tint(Theme.accent)
                    ThemeButton("Cancel", kind: .danger, expands: false) { model.cancelSend() }
                }
            }
            HStack {
                Text("Transfers").font(Theme.cardTitle).foregroundStyle(Theme.text)
                Spacer()
                ThemeButton(
                    "Cancel send",
                    kind: .danger,
                    expands: false,
                    dimmed: !model.fileSending
                ) { model.cancelSend() }
            }
            fileList
        }
    }

    private var dropZone: some View {
        VStack(spacing: Theme.s8) {
            Text("Drop files here")
                .font(Theme.rowTitle)
                .foregroundStyle(Theme.text)
            Text("Anywhere on this window, the menu-bar icon or the drop zone. Folders are sent as a zip. Up to 4 GB per file.")
                .font(Theme.caption)
                .foregroundStyle(Theme.secondary)
                .multilineTextAlignment(.center)
                .frame(maxWidth: 560)
            HStack(spacing: Theme.s12) {
                ThemeButton("Choose files", kind: .accent) { model.pickFile() }
                ThemeButton("Show drop zone") { model.showDropZone() }
            }
        }
        .padding(.horizontal, Theme.s16)
        .frame(maxWidth: .infinity)
        .frame(height: 160)
        .background(Theme.card)
        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: 14, style: .continuous)
                .stroke(Theme.drop, style: StrokeStyle(lineWidth: 1, dash: [6, 4]))
        )
        .bridgeDrop(model)
        .accessibilityElement(children: .contain)
        .accessibilityLabel("Drop files here")
    }

    private var fileList: some View {
        let lines = model.activity.filter { entry in
            let lower = entry.line.lowercased()
            return lower.contains("file") && !Features.sensitiveText(entry.line) && !looksSensitive(entry.line)
        }.map { HistoryWords.row(line: $0.line, at: $0.at) }
        return Group {
            if lines.isEmpty && !model.loads.failed("files") && !model.loads.loading("files") {
                ThemeEmpty(title: "No files yet", line: "Files you send and receive will show here.", height: 178)
            } else {
                ThemeCard {
                    LazyVStack(alignment: .leading, spacing: Theme.s8) {
                        ForEach(Array(lines.prefix(8).enumerated()), id: \.offset) { _, line in
                            HStack(spacing: Theme.s8) {
                                Image(systemName: FileNameFit.symbol(line))
                                    .accessibilityLabel(FileNameFit.symbol(line))
                                Text(FileNameFit.middle(line, max: 64))
                                    .font(Theme.body)
                                    .foregroundStyle(Theme.text)
                                    .lineLimit(2)
                            }
                        }
                    }
                }
            }
        }
    }

    private var clipboard: some View {
        ThemePage {
            ThemeTitle(text: "Clipboard") {
                ThemeButton("Send clipboard", kind: .accent) { model.sendClipboard() }
            }
            ThemeCard {
                HStack(alignment: .center, spacing: Theme.s16) {
                    VStack(alignment: .leading, spacing: Theme.s4) {
                        Text("Clipboard from phone").font(Theme.cardTitle).foregroundStyle(Theme.text)
                        Text("Auto sends text and pictures. Passwords and card numbers are skipped.")
                            .font(Theme.caption)
                            .foregroundStyle(Theme.secondary)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    Spacer(minLength: Theme.s12)
                    ThemeChoices(
                        options: [("Off", "off"), ("Auto", "auto"), ("Manual", "ask")],
                        value: Binding(get: { model.clipboardMode }, set: { model.setClipboardMode($0) }),
                        access: "Clipboard from phone"
                    )
                    .frame(width: 280)
                }
                Toggle(isOn: Binding(get: { model.linksAlways }, set: { model.setLinksAlways($0) })) {
                    Text("Open links from the phone right away")
                        .font(Theme.body)
                        .foregroundStyle(Theme.text)
                }
                .toggleStyle(.checkbox)
                .tint(Theme.accent)
                .accessibilityLabel("Open links from the phone right away")
                .accessibilityValue(model.linksAlways ? "On" : "Off")
            }
            if !model.pendingClipboard.isEmpty || !model.pendingLink.isEmpty {
                ThemeCard {
                    if !model.pendingClipboard.isEmpty {
                        ThemeButton("Use phone clipboard", kind: .accent, expands: false) { model.acceptClipboard() }
                    }
                    if !model.pendingLink.isEmpty {
                        ThemeButton("Open link from phone", kind: .accent, expands: false) { model.openPendingLink() }
                        Text(model.pendingLink).font(Theme.caption).foregroundStyle(Theme.secondary).lineLimit(2).textSelection(.enabled)
                    }
                }
            }
            HStack(alignment: .center, spacing: Theme.s12) {
                VStack(alignment: .leading, spacing: Theme.s4) {
                    Text("History").font(Theme.cardTitle).foregroundStyle(Theme.text)
                    Text("Last 100 copies stay on this Mac")
                        .font(Theme.caption)
                        .foregroundStyle(Theme.secondary)
                    Text("Passwords, card numbers, and codes are not kept.")
                        .font(Theme.caption)
                        .foregroundStyle(Theme.secondary)
                }
                Spacer(minLength: Theme.s12)
                FlagToggle(
                    title: "Keep clipboard history",
                    isOn: Binding(
                        get: { model.clipHistoryOn },
                        set: {
                            model.clipHistoryOn = $0
                            UserDefaults.standard.set($0, forKey: "clipHistoryOn")
                            if !$0 { model.clearClipHistory() }
                        }
                    )
                )
                .frame(maxWidth: 280)
                ThemeButton("Clear history", height: 32) { model.clearClipHistory() }
            }
            ThemeField(placeholder: "Search history", text: Binding(get: { model.clipQuery }, set: { model.clipQuery = $0 }), focus: model.searchFocus)
            if model.clipHistoryOn {
                ClipHistoryPane(model: model)
            } else {
                ThemeCard {
                    Text("Clipboard history is off.")
                        .font(Theme.body)
                        .foregroundStyle(Theme.secondary)
                        .frame(maxWidth: .infinity, minHeight: 80)
                }
            }
        }
    }

    private var devices: some View {
        ThemePage {
            ThemeTitle(text: "Devices") { EmptyView() }
            ThemeCard(minHeight: 297) {
                HStack(alignment: .top, spacing: Theme.s32) {
                    qrTile
                    VStack(alignment: .leading, spacing: Theme.s8) {
                        Text("Pairing PIN").font(Theme.caption).foregroundStyle(Theme.secondary)
                        Text(groupedCode(model.pin))
                            .font(Theme.pin)
                            .foregroundStyle(Theme.text)
                            .accessibilityLabel("Pairing PIN \(groupedCode(model.pin))")
                        Text("Expires in \(model.pinLeft) seconds")
                            .font(Theme.listen)
                            .foregroundStyle(Theme.warning)
                        Text("Scan this QR on the phone. That is the safe way to pair. If a phone stops linking, forget it and scan again.")
                            .font(Theme.listen)
                            .foregroundStyle(Theme.secondary)
                            .fixedSize(horizontal: false, vertical: true)
                        if !model.matchCode.isEmpty {
                            Text("Match code \(groupedCode(model.matchCode))")
                                .font(Theme.statusTitle)
                                .foregroundStyle(Theme.text)
                            ThemeButton("Codes match", kind: .accent, expands: false) { model.confirmMatch() }
                        }
                        HStack(spacing: Theme.s12) {
                            ThemeButton("New PIN", kind: .accent, expands: false) { model.newPin() }
                            ThemeButton("Forget phone", kind: .danger, expands: false) { model.forget() }
                        }
                        .padding(.top, Theme.s4)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                }
            }
            ThemeCard {
                Text("Paired phone").font(Theme.cardTitle).foregroundStyle(Theme.text)
                Text(verbatim: DeviceLabels.thisMac(host: listenHost, port: model.listenPort))
                    .font(Theme.caption)
                    .foregroundStyle(Theme.secondary)
                    .textSelection(.enabled)
                if let live = model.phoneList.first(where: { $0.id == model.liveDeviceId }) {
                    Text(model.deviceLine(live))
                        .font(Theme.body)
                        .foregroundStyle(model.deviceLine(live) == DeviceLine.connected ? Theme.connected : Theme.secondary)
                }
                HStack(spacing: Theme.s12) {
                    ThemeField(
                        placeholder: "Rename the paired phone",
                        text: Binding(get: { model.renameDraft }, set: { model.renameDraft = $0 }),
                        onSubmit: { model.renamePhone() }
                    )
                    ThemeButton("Rename phone", height: 32) { model.renamePhone() }
                }
            }
            ThemeSection(text: "Details")
            ThemeCard {
                if model.addressChoices.count > 1 {
                    Picker("Address in the QR", selection: Binding(get: { model.chosenAddress }, set: { model.chosenAddress = $0 })) {
                        ForEach(model.addressChoices, id: \.self) { Text($0).tag($0) }
                    }
                    .pickerStyle(.menu)
                    .foregroundStyle(Theme.text)
                    .environment(\.colorScheme, .dark)
                    .frame(maxWidth: 360)
                    .accessibilityLabel("Address in the QR")
                }
                if !model.pairedSummary.isEmpty {
                    Text("Paired phones: \(model.pairedSummary)")
                        .font(Theme.body)
                        .foregroundStyle(Theme.text)
                }
                ForEach(model.phoneList) { phone in
                    HStack {
                        Text(phone.name).font(Theme.body).foregroundStyle(Theme.text)
                        Text(model.deviceLine(phone))
                            .font(Theme.caption)
                            .foregroundStyle(model.deviceLine(phone) == DeviceLine.connected ? Theme.connected : Theme.secondary)
                        if phone.id == model.liveDeviceId {
                            Text("Linked").font(Theme.caption).foregroundStyle(Theme.secondary)
                        }
                        Spacer()
                        ThemeButton("Forget", height: 32, access: "Forget \(phone.name)") { model.forgetSaved(phone.id) }
                    }
                }
                Text("If this Mac key changed, forget the phone and scan the QR again. That is the safe re-pair.")
                    .font(Theme.caption)
                    .foregroundStyle(Theme.secondary)
                Text(pairingText(model))
                    .font(Theme.caption)
                    .foregroundStyle(Theme.secondary)
                    .textSelection(.enabled)
                    .lineLimit(3)
                Text("Key \(model.fingerprint)")
                    .font(Theme.caption)
                    .foregroundStyle(Theme.secondary)
                    .textSelection(.enabled)
            }
        }
    }

    private var qrTile: some View {
        ZStack {
            if let image = qrCode(pairingText(model)) {
                Image(nsImage: image)
                    .interpolation(.none)
                    .resizable()
                    .scaledToFit()
                    .padding(Theme.s16)
            }
        }
        .frame(width: 240, height: 240)
        .background(Theme.qr)
        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Pairing QR code")
    }

    private var settings: some View {
        ThemePage {
            ThemeTitle(text: "Settings") { EmptyView() }
            ThemeCard {
                VStack(alignment: .leading, spacing: Theme.s0) {
                    FlagToggle(
                        title: "Launch at login",
                        isOn: Binding(get: { model.launchAtLogin }, set: { _ in model.toggleLogin() })
                    )
                    .padding(.vertical, Theme.s8)
                    ThemeDivider()
                    FlagToggle(
                        title: "Open scans automatically",
                        caption: "Other files stay closed until you press Open on the notification.",
                        isOn: Binding(
                            get: { openScans },
                            set: {
                                openScans = $0
                                UserDefaults.standard.set($0, forKey: "openScans")
                            }
                        )
                    )
                    .padding(.vertical, Theme.s8)
                }
            }
            ThemeSection(text: "Auto-stop")
            ThemeCard {
                Text("Stop mirror, camera, phone control, and the trackpad when they are not used.")
                    .font(Theme.caption)
                    .foregroundStyle(Theme.secondary)
                ThemeChoices(
                    options: [("5 min", "5"), ("10 min", "10"), ("30 min", "30"), ("Never", "0")],
                    value: Binding(get: { model.autoChoice }, set: { model.setAutoChoice($0) }),
                    access: "Auto-stop"
                )
            }
            ThemeSection(text: "Lock the Mac when you leave")
            LockPane(model: model)
            ThemeSection(text: "Phone trackpad")
            TrackpadAskBanner(model: model)
            ThemeCard {
                FlagToggle(
                    title: "Let the phone move the pointer and type",
                    caption: "Needs BridgeLink under System Settings, Privacy and Security, Accessibility.",
                    isOn: Binding(get: { model.trackpadOn }, set: { model.setTrackpad($0) })
                )
                ThemeButton("Show the Accessibility steps", expands: false) { model.explainPointer() }
            }
            ThemeCard {
                HStack(alignment: .center, spacing: Theme.s12) {
                    ThemeButton("Send diagnostics") { model.saveDiagnostics() }
                    ThemeButton("Show setup again") { model.replaySetup() }
                    Spacer(minLength: Theme.s8)
                    ResetBridgeButton(model: model)
                }
            }
            Text(bridgeVersionLine())
                .font(Theme.caption)
                .foregroundStyle(Theme.secondary)
            ThemeSection(text: "More")
            ThemeCard {
                FlagToggle(
                    title: "Show call alerts",
                    isOn: Binding(get: { model.callsOn }, set: { model.setCalls($0) })
                )
                FlagToggle(
                    title: "Show phone photos",
                    isOn: Binding(get: { model.photosOn }, set: { model.setPhotos($0) })
                )
                Text("Right-click a file in Finder, then Quick Actions or Services, then Send to phone. Put BridgeLink in Applications. macOS 13, 14, and 15 use the same Services list.")
                    .font(Theme.caption)
                    .foregroundStyle(Theme.secondary)
                ThemeButton("Open Keyboard Shortcuts", expands: false) { model.openFinderServices() }
                Text(StageFive.pointerSteps)
                    .font(Theme.caption)
                    .foregroundStyle(Theme.secondary)
                Text("The first open needs one extra step because this app is not from the Mac App Store. macOS 13 or 14: right-click the app, choose Open, then Open. macOS 15 or newer: System Settings, Privacy and Security, Open Anyway.")
                    .font(Theme.caption)
                    .foregroundStyle(Theme.secondary)
                Text("Links this Mac to a paired Android phone on the local network. Traffic uses TLS. The phone pins this Mac's key after the first PIN.")
                    .font(Theme.body)
                    .foregroundStyle(Theme.secondary)
                ThemeButton("Quit", expands: false) { model.quit() }
            }
            MediaButtons(model: model)
        }
    }
}

/// Buttons beside the volume when the row is wide enough, otherwise the volume sits underneath.
/// Both pieces are built once. The old ViewThatFits row built each one twice.
private struct BesideOrBelow: Layout {
    var spacing: CGFloat

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let limit = proposal.width ?? .infinity
        let fitted = fit(subviews, width: limit)
        return CGSize(width: fitted.width, height: fitted.height)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        let fitted = fit(subviews, width: bounds.width)
        guard subviews.count == 2 else {
            subviews.first?.place(at: bounds.origin, proposal: proposal)
            return
        }
        if fitted.beside {
            subviews[0].place(
                at: CGPoint(x: bounds.minX, y: bounds.midY - fitted.first.height / 2),
                proposal: ProposedViewSize(width: fitted.first.width, height: fitted.first.height)
            )
            subviews[1].place(
                at: CGPoint(x: bounds.maxX - fitted.second.width, y: bounds.midY - fitted.second.height / 2),
                proposal: ProposedViewSize(width: fitted.second.width, height: fitted.second.height)
            )
        } else {
            subviews[0].place(
                at: bounds.origin,
                proposal: ProposedViewSize(width: fitted.first.width, height: fitted.first.height)
            )
            subviews[1].place(
                at: CGPoint(x: bounds.minX, y: bounds.minY + fitted.first.height + spacing),
                proposal: ProposedViewSize(width: fitted.second.width, height: fitted.second.height)
            )
        }
    }

    private func fit(_ subviews: Subviews, width: CGFloat) -> (beside: Bool, width: CGFloat, height: CGFloat, first: CGSize, second: CGSize) {
        guard subviews.count == 2 else {
            let only = subviews.first?.sizeThatFits(ProposedViewSize(width: width, height: nil)) ?? .zero
            return (false, only.width, only.height, only, .zero)
        }
        let first = subviews[0].sizeThatFits(.unspecified)
        let secondIdeal = subviews[1].sizeThatFits(.unspecified)
        let beside = first.width + spacing + secondIdeal.width <= width
        if beside {
            let row = width.isFinite ? width : first.width + spacing + secondIdeal.width
            let secondWidth = max(secondIdeal.width, row - first.width - spacing)
            let second = subviews[1].sizeThatFits(ProposedViewSize(width: secondWidth, height: nil))
            return (true, row, max(first.height, second.height), first, CGSize(width: secondWidth, height: second.height))
        }
        let row = width.isFinite ? width : max(first.width, secondIdeal.width)
        let second = subviews[1].sizeThatFits(ProposedViewSize(width: row, height: nil))
        return (false, row, first.height + spacing + second.height, first, CGSize(width: row, height: second.height))
    }
}

private struct ResetBridgeButton: View {
    var model: LinkModel
    @State private var confirm = false

    var body: some View {
        ThemeButton("Reset BridgeLink", kind: .danger, expands: false) { confirm = true }
            .accessibilityLabel("Reset BridgeLink")
            .confirmationDialog("Are you sure?", isPresented: $confirm, titleVisibility: .visible) {
                Button("Reset BridgeLink", role: .destructive) { model.resetBridgeLink() }
                Button("Cancel", role: .cancel) {}
            } message: {
                Text("This removes the saved phone, the settings, and the pairing keys.")
            }
    }
}
