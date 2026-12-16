import Foundation

/// Round feedback2 (owner photos of 1.3.4): a file send wrote "Sending x — 49%", "— 59%", ... and
/// "Cancelling the file send" into History, so Notifications, Recent and Home filled up with them.
/// A transfer's progress belongs on its card. History keeps one final line per transfer.
public enum ActivityTidy {
    /// "Sending x — 40%" or "Receiving x — 40%": a live progress line, never a History row.
    public static func isProgress(_ line: String) -> Bool {
        let text = line.trimmingCharacters(in: .whitespacesAndNewlines)
        guard text.hasPrefix("Sending ") || text.hasPrefix("Receiving ") else { return false }
        return text.range(of: #" — \d{1,3}%$"#, options: .regularExpression) != nil
    }

    /// Lines that only say a button was pressed. The pop-up shows them; History does not keep them.
    public static let transient: Set<String> = [
        "Cancelling the file send",
        "Cancelling the send…",
    ]

    public static func keep(_ line: String) -> Bool {
        let text = line.trimmingCharacters(in: .whitespacesAndNewlines)
        if text.isEmpty { return false }
        if transient.contains(text) { return false }
        return !isProgress(text)
    }

    /// Drops progress and button lines, and folds a line that repeats the one before it into one row.
    /// Old history files from 1.3.4 are cleaned the same way when they are shown.
    public static func tidy(_ entries: [HistoryFile.Entry]) -> [HistoryFile.Entry] {
        var out: [HistoryFile.Entry] = []
        for entry in entries where keep(entry.line) {
            if let last = out.last, last.line == entry.line { continue }
            out.append(entry)
        }
        return out
    }
}

/// One switch for the Shared Folder feature. Off hides the page and stops all folder sync, without
/// deleting any code. Turn it back on by setting this to true.
public enum SharedFolderGate {
    public static var on = false
}

/// The menu-bar panel must fit a 13-inch MacBook Air without running off the screen.
public enum PopoverFit {
    public static let recentRows = 3
    public static let tallest: Double = 640
    public static let shortest: Double = 360

    /// The panel's tallest height for a screen whose visible area (below the menu bar) is `visible` points.
    public static func height(visible: Double) -> Double {
        if visible <= 0 { return tallest }
        return min(tallest, max(shortest, visible - 48))
    }
}

/// "Ask where to save" for a file that arrives from the other device. The question is asked when the
/// file starts arriving, so the transfer does not wait for the answer. The file moves when both the
/// answer and the finished file are there. No answer or Cancel keeps it in Downloads/BridgeLink.
public final class SaveChoice {
    public enum Outcome: Equatable {
        /// Wait for the other half (the answer or the file).
        case wait
        /// Move the finished file to the place the user picked.
        case move(from: URL, to: URL)
        /// Keep the file where it was saved (Cancel, or nothing was asked).
        case keep(URL)
        /// Nothing to do: the id was not asked about or was already dropped.
        case none
    }

    private enum Pick: Equatable {
        case waiting
        case place(URL)
        case keep
    }

    private var picks: [String: Pick] = [:]
    private var files: [String: URL] = [:]
    private let lock = NSLock()

    public init() {}

    /// The question is on screen for this file.
    public func ask(_ id: String) {
        lock.lock()
        defer { lock.unlock() }
        picks[id] = .waiting
        files[id] = nil
    }

    public func asking(_ id: String) -> Bool {
        lock.lock()
        defer { lock.unlock() }
        return picks[id] == .waiting
    }

    /// The user picked a place (`nil` means Cancel).
    public func picked(_ id: String, _ place: URL?) -> Outcome {
        lock.lock()
        defer { lock.unlock() }
        guard picks[id] != nil else { return .none }
        if let file = files[id] {
            picks[id] = nil
            files[id] = nil
            if let place { return .move(from: file, to: place) }
            return .keep(file)
        }
        picks[id] = place.map { .place($0) } ?? .keep
        return .wait
    }

    /// The file finished and was saved at `file` (Downloads/BridgeLink).
    public func arrived(_ id: String, _ file: URL) -> Outcome {
        lock.lock()
        defer { lock.unlock() }
        switch picks[id] {
        case nil:
            return .keep(file)
        case .waiting:
            files[id] = file
            return .wait
        case .place(let place):
            picks[id] = nil
            return .move(from: file, to: place)
        case .keep:
            picks[id] = nil
            return .keep(file)
        }
    }

    /// The transfer was cancelled or failed. Returns true when a question was still open.
    @discardableResult
    public func drop(_ id: String) -> Bool {
        lock.lock()
        defer { lock.unlock() }
        let open = picks[id] == .waiting
        picks[id] = nil
        files[id] = nil
        return open
    }
}

/// Short pop-up words for the Mac buttons (round feedback2: every button answers at once).
public enum ButtonWords {
    public static let notConnected = "Connect your phone first"
    public static let ringing = "Ringing your phone"
    public static let ringStopped = "Asked the phone to stop ringing"
    public static let cancelling = "Cancelling the send…"
    public static let nothingSending = "Nothing is sending"
    public static let phoneStopped = "The phone stopped the file"
    public static let mirrorOpen = "Opening Mirror. Allow the screen on the phone."

    public static func sending(_ name: String) -> String { "Sending \(name) to the phone" }

    /// The pop-up for the end of a send: the same words as the History line, but short.
    public static func sendDone(_ line: String) -> String {
        if line == "File send cancelled." { return "Send cancelled" }
        return line
    }

    public static func saved(_ name: String, folder: String) -> String { "Saved \(name) in \(folder)" }
}
