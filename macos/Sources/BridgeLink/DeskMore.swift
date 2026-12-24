import AppKit
import BridgeLinkCore
import SwiftUI

/// Clipboard, Devices and Settings. Same DeskDetail, split out so each file stays short.
extension DeskDetail {
    var clipboard: some View {
        ThemePage {
            ThemeTitle(text: "Clipboard") {
                ThemeButton("Send clipboard", symbol: "paperplane", kind: .accent) { model.sendClipboard() }
            }
            ThemeCard {
                ThemeCardHeader(title: "Clipboard from phone") {
                    ThemeChoices(
                        options: [("Off", "off"), ("Auto", "auto"), ("Manual", "ask")],
                        value: Binding(get: { model.clipboardMode }, set: { model.setClipboardMode($0) }),
                        access: "Clipboard from phone"
                    )
                    .frame(width: 260)
                }
                Text("Auto sends text and pictures. Passwords and card numbers are skipped.")
                    .font(Theme.caption)
                    .foregroundStyle(Theme.secondary)
                    .fixedSize(horizontal: false, vertical: true)
                ThemeDivider()
                FlagToggle(
                    symbol: "link",
                    title: "Open links from the phone right away",
                    isOn: Binding(get: { model.linksAlways }, set: { model.setLinksAlways($0) })
                )
            }
            if !model.pendingClipboard.isEmpty || !model.pendingLink.isEmpty {
                ThemeCard {
                    if !model.pendingClipboard.isEmpty {
                        ThemeButton("Use phone clipboard", symbol: "doc.on.clipboard", kind: .accent, expands: false) { model.acceptClipboard() }
                    }
                    if !model.pendingLink.isEmpty {
                        ThemeButton("Open link from phone", symbol: "link", kind: .accent, expands: false) { model.openPendingLink() }
                        Text(model.pendingLink).font(Theme.caption).foregroundStyle(Theme.secondary).lineLimit(2).textSelection(.enabled)
                    }
                }
            }
            ThemeCard {
                ThemeCardHeader(title: "History") {
                    ThemeButton("Clear history", symbol: "trash", height: 32) { model.clearClipHistory() }
                }
                Text("Last 100 copies stay on this Mac")
                    .font(Theme.caption)
                    .foregroundStyle(Theme.secondary)
                Text("Passwords, card numbers, and codes are not kept.")
                    .font(Theme.caption)
                    .foregroundStyle(Theme.secondary)
                FlagToggle(
                    symbol: "clock.arrow.circlepath",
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
                ThemeField(
                    placeholder: "Search history",
                    text: Binding(get: { model.clipQuery }, set: { model.clipQuery = $0 }),
                    focus: model.searchFocus,
                    symbol: "magnifyingglass"
                )
                if model.clipHistoryOn {
                    ClipHistoryPane(model: model)
                } else {
                    Text("Clipboard history is off.")
                        .font(Theme.body)
                        .foregroundStyle(Theme.secondary)
                        .frame(maxWidth: .infinity, minHeight: 80)
                }
            }
        }
    }

    var devices: some View {
        ThemePage {
            ThemeTitle(text: "Devices") {
                ThemeMeta(text: model.phoneList.count == 1 ? "1 paired phone" : "\(model.phoneList.count) paired phones")
            }
            SplitColumns {
                VStack(alignment: .leading, spacing: Theme.s16) {
                    phoneCard
                    detailsCard
                }
                pairCard
            }
        }
    }

    private var pairedName: String? {
        if case .paired(let name) = model.phase { return name }
        return nil
    }

    var devicesFace: DevicesFace {
        model.devicesFace(battery: phoneBatteryValue)
    }

    private var phoneCard: some View {
        let face = devicesFace
        let target = model.phoneList.first(where: { $0.id == face.targetId })
        return ThemeCard(pad: 20) {
            HStack(alignment: .top, spacing: Theme.s16) {
                Image(systemName: face.state == .noPhone ? "iphone.slash" : "iphone.gen3")
                    .font(Theme.pin)
                    .foregroundStyle(face.state == .noPhone ? Theme.faint : Theme.accent)
                    .frame(width: 72, height: 96)
                    .background(RoundedRectangle(cornerRadius: Theme.radiusL + 2, style: .continuous).fill(Theme.mintSoft))
                    .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: Theme.s6) {
                    HStack(spacing: Theme.s8) {
                        Text(face.title)
                            .font(Theme.statusTitle)
                            .foregroundStyle(Theme.text)
                            .lineLimit(1)
                        ThemeTag(text: face.tag, kind: face.state == .connected ? .ok : .plain)
                    }
                    Text(face.line)
                        .font(Theme.body)
                        .foregroundStyle(face.state == .connected ? Theme.connected : Theme.secondary)
                        .fixedSize(horizontal: false, vertical: true)
                    if let target, face.state == .waiting {
                        Text(model.deviceLine(target))
                            .font(Theme.caption)
                            .foregroundStyle(Theme.secondary)
                    }
                    Text(verbatim: DeviceLabels.thisMac(host: listenHost, port: model.listenPort))
                        .font(Theme.caption)
                        .foregroundStyle(Theme.secondary)
                        .textSelection(.enabled)
                    HStack(spacing: Theme.s8) {
                        if face.showRing {
                            ThemeButton("Ring phone", symbol: "bell.and.waves.left.and.right", kind: .soft) { model.ring() }
                        }
                        if let id = face.targetId {
                            ThemeButton("Forget phone", kind: .danger, expands: false) { model.forgetSaved(id) }
                        }
                        if face.state == .noPhone && !model.pairingOpen {
                            ThemeButton("Pair new phone", symbol: "qrcode", kind: .accent, expands: false) { model.openPairing() }
                        }
                    }
                    .padding(.top, Theme.s4)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            if face.state != .noPhone {
                ThemeDivider()
                VStack(alignment: .leading, spacing: Theme.s8) {
                    HStack {
                        Text("Phone battery").font(Theme.caption).foregroundStyle(Theme.secondary)
                        Spacer(minLength: Theme.s8)
                        Text(face.battery).font(Theme.rowTitle).foregroundStyle(Theme.text)
                    }
                    ThemeDivider()
                    HStack {
                        Text("Paired phones").font(Theme.caption).foregroundStyle(Theme.secondary)
                        Spacer(minLength: Theme.s8)
                        Text("\(model.phoneList.count)").font(Theme.rowTitle).foregroundStyle(Theme.text)
                    }
                }
            }
            if let id = face.targetId {
                HStack(spacing: Theme.s12) {
                    ThemeField(
                        placeholder: "New name for \(face.title)",
                        text: Binding(get: { model.renameDraft }, set: { model.renameDraft = $0 }),
                        onSubmit: { model.renamePhone(id: id) },
                        symbol: "pencil"
                    )
                    ThemeButton("Rename phone", height: 40) { model.renamePhone(id: id) }
                        .disabled(model.renameDraft.trimmingCharacters(in: .whitespaces).isEmpty)
                }
            }
        }
    }

    private var pairCard: some View {
        ThemeCard(pad: 20) {
            ThemeCardHeader(title: "Pair a new phone") {
                ThemeTag(text: model.pairingOpen ? "Open" : "Closed", symbol: "lock", kind: model.pairingOpen ? .indigo : .plain)
            }
            if model.pairingOpen {
                HStack {
                    Spacer(minLength: Theme.s0)
                    qrTile
                    Spacer(minLength: Theme.s0)
                }
                Text("Pairing PIN").font(Theme.caption).foregroundStyle(Theme.secondary)
                Text(groupedCode(model.pin))
                    .font(Theme.pin)
                    .foregroundStyle(Theme.text)
                    .lineLimit(1)
                    .minimumScaleFactor(0.6)
                    .accessibilityLabel("Pairing PIN \(groupedCode(model.pin))")
                Text("Pairing closes in \(model.pinLeft) seconds")
                    .font(Theme.listen)
                    .foregroundStyle(Theme.warning)
                Text("Scan this QR on the phone. That is the safe way to pair. Pairing closes after one phone is added.")
                    .font(Theme.caption)
                    .foregroundStyle(Theme.secondary)
                    .fixedSize(horizontal: false, vertical: true)
                if !model.matchCode.isEmpty {
                    let shown = model.matchCode
                    Text("Match code \(groupedCode(shown))")
                        .font(Theme.statusTitle)
                        .foregroundStyle(Theme.text)
                    ThemeButton("Codes match", kind: .accent, expands: false) { model.confirmMatch(shown: shown) }
                }
                HStack(spacing: Theme.s8) {
                    ThemeButton("New PIN", symbol: "arrow.clockwise", kind: .accent, expands: true) { model.newPin() }
                    ThemeButton("Cancel", expands: false) { model.closePairing(PairWords.cancelled) }
                }
            } else {
                Text(PairWords.closed)
                    .font(Theme.body)
                    .foregroundStyle(Theme.text)
                    .fixedSize(horizontal: false, vertical: true)
                Text("Phones you already paired still connect. Strangers on the same Wi-Fi cannot pair while this is closed.")
                    .font(Theme.caption)
                    .foregroundStyle(Theme.secondary)
                    .fixedSize(horizontal: false, vertical: true)
                ThemeButton("Pair new phone", symbol: "qrcode", kind: .accent, expands: true) { model.openPairing() }
            }
        }
    }

    private var detailsCard: some View {
        ThemeCard {
            ThemeCardHeader(title: "Paired phones") { EmptyView() }
            if model.phoneList.isEmpty {
                Text("No phone is paired with this Mac.")
                    .font(Theme.body)
                    .foregroundStyle(Theme.secondary)
            }
            ForEach(model.phoneList) { phone in
                HStack(spacing: Theme.s8) {
                    ThemeWell(symbol: "iphone.gen3")
                    Text(phone.name).font(Theme.rowTitle).foregroundStyle(Theme.text).lineLimit(1)
                    Text(model.deviceLine(phone))
                        .font(Theme.caption)
                        .foregroundStyle(model.deviceLine(phone) == DeviceLine.connected ? Theme.connected : Theme.secondary)
                        .lineLimit(1)
                    if phone.id == model.liveDeviceId, pairedName != nil {
                        ThemeTag(text: "Linked", kind: .mint)
                    }
                    Spacer(minLength: Theme.s8)
                    ThemeButton("Forget", height: 32, access: "Forget \(phone.name)") { model.forgetSaved(phone.id) }
                }
            }
            if !model.phoneList.isEmpty {
                ForgetAllButton(model: model)
            }
            if model.pairingOpen && model.addressChoices.count > 1 {
                Picker("Address in the QR", selection: Binding(get: { model.chosenAddress }, set: { model.chosenAddress = $0 })) {
                    ForEach(model.addressChoices, id: \.self) { Text($0).tag($0) }
                }
                .pickerStyle(.menu)
                .foregroundStyle(Theme.text)
                .frame(maxWidth: 360)
                .accessibilityLabel("Address in the QR")
            }
            ThemeDivider()
            Text(DeviceHelp.keyChanged)
                .font(Theme.caption)
                .foregroundStyle(Theme.secondary)
                .fixedSize(horizontal: false, vertical: true)
            if let link = DeviceHelp.pairingLink(open: model.pairingOpen, pin: model.pin, text: pairingText(model)) {
                Text(link)
                    .font(Theme.caption)
                    .foregroundStyle(Theme.secondary)
                    .textSelection(.enabled)
                    .lineLimit(3)
            }
            if !model.fingerprint.isEmpty {
                Text("Mac key \(model.fingerprint)")
                    .font(Theme.caption)
                    .foregroundStyle(Theme.secondary)
                    .textSelection(.enabled)
                    .fixedSize(horizontal: false, vertical: true)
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
                    .padding(Theme.s12)
            }
        }
        .frame(width: 196, height: 196)
        .background(Theme.qr)
        .clipShape(RoundedRectangle(cornerRadius: Theme.radiusL, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: Theme.radiusL, style: .continuous).stroke(Theme.cardBorder, lineWidth: 1))
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Pairing QR code")
    }

    var settings: some View {
        ThemePage {
            ThemeTitle(text: "Settings") { ThemeMeta(text: bridgeVersionLine()) }
            SplitColumns(fixed: Theme.sideColumn + 60) {
                VStack(alignment: .leading, spacing: Theme.s16) {
                    generalCard
                    ThemeCard {
                        ThemeCardHeader(title: "Auto-stop") { EmptyView() }
                        Text("Stop mirror, camera, phone control, and the trackpad when they are not used.")
                            .font(Theme.caption)
                            .foregroundStyle(Theme.secondary)
                            .fixedSize(horizontal: false, vertical: true)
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
                            symbol: "hand.point.up.left",
                            title: "Let the phone move the pointer and type",
                            caption: "Needs BridgeLink under System Settings, Privacy and Security, Accessibility.",
                            isOn: Binding(get: { model.trackpadOn }, set: { model.setTrackpad($0) })
                        )
                        ThemeButton("Show the Accessibility steps", expands: false) { model.explainPointer() }
                    }
                }
                VStack(alignment: .leading, spacing: Theme.s16) {
                    shortcutsCard
                    aboutCard
                }
            }
        }
    }

    private var generalCard: some View {
        ThemeCard {
            ThemeCardHeader(title: "General") { EmptyView() }
            VStack(alignment: .leading, spacing: Theme.s0) {
                FlagToggle(
                    symbol: "power",
                    title: "Launch at login",
                    isOn: Binding(get: { model.launchAtLogin }, set: { _ in model.toggleLogin() })
                )
                .padding(.vertical, Theme.s8)
                ThemeDivider()
                FlagToggle(
                    symbol: "doc.viewfinder",
                    title: "Open scans automatically",
                    caption: "Other files stay closed until you press Open on the notification.",
                    isOn: Binding(
                        get: { openScans },
                        set: {
                            openScans = $0
                            UserDefaults.standard.set($0, forKey: "openScans")
                            model.toast.show($0 ? "Scans open automatically" : "Scans wait until you open them")
                        }
                    )
                )
                .padding(.vertical, Theme.s8)
                ThemeDivider()
                FlagToggle(
                    symbol: "phone",
                    title: "Show call alerts",
                    isOn: Binding(get: { model.callsOn }, set: { model.setCalls($0) })
                )
                .padding(.vertical, Theme.s8)
                ThemeDivider()
                FlagToggle(
                    symbol: "photo",
                    title: "Show phone photos",
                    isOn: Binding(get: { model.photosOn }, set: { model.setPhotos($0) })
                )
                .padding(.vertical, Theme.s8)
            }
        }
    }

    private var shortcutsCard: some View {
        ThemeCard {
            ThemeCardHeader(title: "Keyboard shortcuts") { EmptyView() }
            VStack(alignment: .leading, spacing: Theme.s0) {
                ForEach(Array(DeskWords.shortcuts.enumerated()), id: \.offset) { index, item in
                    if index > 0 { ThemeDivider() }
                    HStack(spacing: Theme.s8) {
                        Text(item.title).font(Theme.body).foregroundStyle(Theme.text)
                        Spacer(minLength: Theme.s8)
                        KeyCaps(keys: item.keys)
                    }
                    .padding(.vertical, Theme.s6)
                    .accessibilityElement(children: .combine)
                }
            }
        }
    }

    private var aboutCard: some View {
        ThemeCard {
            ThemeCardHeader(title: "About") { EmptyView() }
            Text(bridgeVersionLine())
                .font(Theme.rowTitle)
                .foregroundStyle(Theme.text)
            Text("Links this Mac to a paired Android phone on the local network. Traffic uses TLS. The phone pins this Mac's key after the first PIN.")
                .font(Theme.caption)
                .foregroundStyle(Theme.secondary)
                .fixedSize(horizontal: false, vertical: true)
            HStack(spacing: Theme.s8) {
                ThemeButton("Send diagnostics", expands: true) { model.saveDiagnostics() }
                ThemeButton("Show setup again", expands: true) { model.replaySetup() }
            }
            Text("Right-click a file in Finder, then Quick Actions or Services, then Send to phone. Put BridgeLink in Applications. macOS 13, 14, and 15 use the same Services list.")
                .font(Theme.caption)
                .foregroundStyle(Theme.secondary)
                .fixedSize(horizontal: false, vertical: true)
            ThemeButton("Open Keyboard Shortcuts", expands: false) { model.openFinderServices() }
            Text(StageFive.pointerSteps)
                .font(Theme.caption)
                .foregroundStyle(Theme.secondary)
                .fixedSize(horizontal: false, vertical: true)
            Text("The first open needs one extra step because this app is not from the Mac App Store. macOS 13 or 14: right-click the app, choose Open, then Open. macOS 15 or newer: System Settings, Privacy and Security, Open Anyway.")
                .font(Theme.caption)
                .foregroundStyle(Theme.secondary)
                .fixedSize(horizontal: false, vertical: true)
            HStack(spacing: Theme.s8) {
                ResetBridgeButton(model: model)
                Spacer(minLength: Theme.s8)
                ThemeButton("Quit", expands: false) { model.quit() }
            }
        }
    }
}

struct ForgetAllButton: View {
    var model: LinkModel
    @State private var confirm = false

    var body: some View {
        ThemeButton("Forget all phones", kind: .danger, expands: false) { confirm = true }
            .accessibilityLabel("Forget all phones")
            .confirmationDialog("Forget all phones?", isPresented: $confirm, titleVisibility: .visible) {
                Button("Forget all phones", role: .destructive) { model.forgetAllPhones() }
                Button("Cancel", role: .cancel) {}
            } message: {
                Text("Every phone must pair again with Pair new phone.")
            }
    }
}

struct ResetBridgeButton: View {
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

/// Words and rules for the Devices details box. Pure, so tests can check them.
enum DeviceHelp {
    static let keyChanged = "If this Mac key changed, forget the phone, press Pair new phone, and scan the new QR on the phone."

    /// The pairing link shows only while pairing is open and has a real PIN. Never with an empty pin=.
    static func pairingLink(open: Bool, pin: String, text: String) -> String? {
        guard open, !pin.isEmpty, !text.hasSuffix("pin=") else { return nil }
        return text
    }
}

extension LinkModel {
    /// What the Devices card shows, from the same fields the page reads.
    func devicesFace(battery: String) -> DevicesFace {
        var connected: String?
        if case .paired(let name) = phase { connected = name }
        return DevicesFace.make(
            connectedName: connected,
            phones: phoneList.map { (id: $0.id, name: $0.name) },
            liveDeviceId: liveDeviceId,
            battery: battery
        )
    }
}
