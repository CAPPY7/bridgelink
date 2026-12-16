import BridgeLinkCore
import Foundation
import ServiceManagement

/// Connection fields. A text or a photo must not republish this object.
@MainActor
final class LinkSessionStore: ObservableObject {
    @Published var pin = ""
    @Published var pinLeft = 120
    @Published var matchCode = ""
    /// Pairing mode. The QR and PIN show only while this is on.
    @Published var pairingOpen = false
    @Published var phase: Phase = .idle { didSet { onPhase?() } }
    @Published var addresses = ""
    @Published var addressChoices: [String] = []
    @Published var chosenAddress = ""
    @Published var listenPort: UInt16 = 8787
    @Published var pairedSummary = ""
    @Published var fingerprint = ""
    @Published var phoneList: [PairedDevice] = []
    @Published var phoneBattery = ""
    @Published var phoneSignal = "Signal —"
    @Published var phonePause = false
    var onPhase: (() -> Void)?
}

/// Home note, activity lines, and the search-focus flag.
@MainActor
final class NoteStore: ObservableObject {
    @Published var draft = ""
    @Published var lines: [String] = ["Waiting for the phone."]
    @Published var activity: [HistoryFile.Entry] = []
    @Published var shown: [String] = []
    @Published var latestNote = ""
    @Published var pendingLink = ""
    @Published var linkDraft = ""
    @Published var searchFocus = false
}

/// Notification switches. Not the mirror picture.
@MainActor
final class NotifyStore: ObservableObject {
    @Published var mirrorOn: Bool
    @Published var showNotificationText: Bool
    @Published var linksAlways: Bool
    @Published var dndSync: Bool
    @Published var phoneQuiet = false
    @Published var lastNotifyKey = ""
    @Published var canReply = false
    @Published var replyDraft = ""

    init() {
        let flags = UserDefaults.standard.string(forKey: "flags") ?? ""
        mirrorOn = Features.enabled(flags, "notify", fallback: false)
        showNotificationText = UserDefaults.standard.bool(forKey: "showNotificationText")
        linksAlways = UserDefaults.standard.bool(forKey: "linksAlways")
        dndSync = UserDefaults.standard.bool(forKey: "dndSync")
    }
}

/// Now playing and the phone volume field.
@MainActor
final class MediaStore: ObservableObject {
    @Published var nowPlaying = "Nothing is playing"
    @Published var nowArt = ""
    @Published var volumeText = "40"
}

/// Clipboard mode and history.
@MainActor
final class ClipStore: ObservableObject {
    @Published var clipboardMode: String
    @Published var clipHistoryOn: Bool
    @Published var pendingClipboard = ""
    @Published var clips: [StageFour.Clip] = []
    @Published var clipQuery = ""

    init() {
        clipboardMode = UserDefaults.standard.string(forKey: "clipboardMode") ?? "off"
        clipHistoryOn = UserDefaults.standard.object(forKey: "clipHistoryOn") == nil
            ? false
            : UserDefaults.standard.bool(forKey: "clipHistoryOn")
    }
}

/// Phone photo list. The grid selection lives on PhotoGridModel.
@MainActor
final class PhotoArea: ObservableObject {
    @Published var photosOn: Bool
    /// The phone said its own Phone photos switch is off. The page says so instead of staying empty.
    @Published var phoneSaysOff = false
    @Published var phonePhotos: [PhonePhoto] = []
    @Published var photoMore = false
    @Published var photoPicked: Set<String> = []

    init() {
        let flags = UserDefaults.standard.string(forKey: "flags") ?? ""
        photosOn = Features.enabled(flags, "photos", fallback: false)
    }
}

/// Trackpad switches. Sleep pauses live use and does not write the saved flag.
@MainActor
final class TrackStore: ObservableObject {
    @Published var trackpadOn = false
    @Published var trackpadAsk = false
    @Published var trackpadPaused = false
    @Published var accessTrusted = false
}

/// Shared folder and the file send card.
@MainActor
final class FileArea: ObservableObject {
    @Published var folderOn = false { didSet { onFolder?() } }
    @Published var folderPaused = false { didSet { onFolder?() } }
    @Published var folderPath = ""
    @Published var transfer = TransferPace()
    @Published var fileSending = false
    /// A file the phone is sending to this Mac. Empty id means nothing is arriving.
    @Published var receive = TransferPace()
    @Published var receiveId = ""
    var receiveName = ""
    var receiveStartMs: Int64 = 0
    var receiveShownMs: Int64 = 0
    var onFolder: (() -> Void)?
}

/// Settings, lock, auto-stop, and the Mac battery label.
@MainActor
final class SettingsArea: ObservableObject {
    @Published var launchAtLogin: Bool
    @Published var menuBattery: Bool
    @Published var macBattery = "—"
    @Published var lockOn: Bool
    @Published var atDesk: Bool
    @Published var lockFar: Int
    @Published var lockDelay: Int
    @Published var autoChoice: String
    @Published var autoBanner = ""
    @Published var callsOn: Bool
    @Published var renameDraft = ""

    init() {
        let flags = UserDefaults.standard.string(forKey: "flags") ?? ""
        launchAtLogin = SMAppService.mainApp.status == .enabled
        menuBattery = UserDefaults.standard.bool(forKey: "menuBattery")
        lockOn = UserDefaults.standard.bool(forKey: "lockOn")
        atDesk = UserDefaults.standard.bool(forKey: "atDesk")
        lockFar = savedLockInt("lockFar", 70)
        lockDelay = savedLockInt("lockDelay", 30)
        autoChoice = UserDefaults.standard.string(forKey: "autoStopMin") ?? "10"
        callsOn = Features.enabled(flags, "calls", fallback: false)
    }
}

/// The new-text form.
@MainActor
final class SmsArea: ObservableObject {
    @Published var smsTo = ""
    @Published var smsBody = ""
    @Published var smsSim = 0
    @Published var simCount = 1
}

/// Loading and error sentences for pages that fetch data.
@MainActor
final class LoadBoard: ObservableObject {
    public struct State: Equatable {
        public var loading = false
        public var failed = false
    }

    @Published public private(set) var pages: [String: State] = [:]

    public func begin(_ page: String) {
        pages[page] = State(loading: true, failed: false)
    }

    public func ready(_ page: String) {
        pages[page] = State(loading: false, failed: false)
    }

    public func fail(_ page: String) {
        pages[page] = State(loading: false, failed: true)
    }

    public func loading(_ page: String) -> Bool {
        pages[page]?.loading == true
    }

    public func failed(_ page: String) -> Bool {
        pages[page]?.failed == true
    }

    public func sentence(_ page: String) -> String {
        if failed(page) { return EmptyCopy.failed }
        if loading(page) { return EmptyCopy.loading }
        return ""
    }
}


/// A short confirmation at the bottom of the window, like "Notifications allowed". It hides by itself.
@MainActor
final class ToastStore: ObservableObject {
    @Published private(set) var text = ""
    private var seq = 0

    func show(_ line: String) {
        let clean = line.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty else { return }
        seq += 1
        let mine = seq
        text = clean
        DispatchQueue.main.asyncAfter(deadline: .now() + ToastWords.seconds) { [weak self] in
            guard let self, self.seq == mine else { return }
            self.text = ""
        }
    }
}
