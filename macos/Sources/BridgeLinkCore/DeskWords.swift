import Foundation

/// Words and small decisions for the 1.3 Mac pages. Pure, so the tests read them without a window.
public enum DeskWords {
    /// File badge kinds, picked from a file name.
    public enum FileKind: String, Equatable {
        case pdf, doc, sheet, audio, video, zip, photo, note, link, folder
    }

    /// "report.pdf\nFrom the phone · File · 12 KB · Today, 9:00 AM" -> title and the grey line.
    public static func rowParts(_ shown: String) -> (title: String, sub: String) {
        let parts = shown.split(separator: "\n", maxSplits: 1, omittingEmptySubsequences: false)
        let title = parts.first.map(String.init) ?? ""
        let sub = parts.count > 1 ? String(parts[1]) : ""
        return (title.trimmingCharacters(in: .whitespaces), sub.trimmingCharacters(in: .whitespaces))
    }

    public static func fileKind(_ name: String) -> FileKind {
        let lower = name.lowercased().trimmingCharacters(in: .whitespacesAndNewlines)
        if lower.hasPrefix("http://") || lower.hasPrefix("https://") || lower.contains("link") && !lower.contains(".") {
            return .link
        }
        let ext = lower.split(separator: ".").last.map(String.init) ?? ""
        if !lower.contains(".") { return .note }
        switch ext {
        case "pdf": return .pdf
        case "doc", "docx", "txt", "rtf", "pages", "md": return .doc
        case "xls", "xlsx", "csv", "numbers": return .sheet
        case "mp3", "m4a", "wav", "aac", "flac", "ogg": return .audio
        case "mp4", "mov", "mkv", "webm", "3gp": return .video
        case "zip", "rar", "7z", "gz", "tar": return .zip
        case "jpg", "jpeg", "png", "heic", "gif", "webp": return .photo
        default: return .doc
        }
    }

    /// The name inside an activity title such as "Sent report.pdf" or "Received file report.pdf · 2 MB".
    public static func fileName(_ title: String) -> String {
        var text = title
        for prefix in ["Received file ", "Received ", "Sent file ", "Sent ", "Saved "] where text.hasPrefix(prefix) {
            text = String(text.dropFirst(prefix.count))
            break
        }
        if let mark = text.range(of: " · ") { text = String(text[..<mark.lowerBound]) }
        if let mark = text.range(of: " in ", options: .backwards) { text = String(text[..<mark.lowerBound]) }
        return text.trimmingCharacters(in: .whitespaces)
    }

    /// Files page direction filter on the shown row text.
    /// Where a file is going, under its name on the transfer card (round feedback2).
    public static func toPhone(_ name: String) -> String {
        let clean = name.trimmingCharacters(in: .whitespacesAndNewlines)
        return clean.isEmpty || clean == "No phone" ? "To your phone" : "To \(clean)"
    }

    public static func fromPhone(_ name: String) -> String {
        let clean = name.trimmingCharacters(in: .whitespacesAndNewlines)
        return clean.isEmpty || clean == "No phone" ? "From your phone" : "From \(clean)"
    }

    public static let receiveHint = "A save window asks where to put it. Cancel keeps it in Downloads/BridgeLink."

    public static func fileMatches(_ shown: String, filter: String) -> Bool {
        let lower = shown.lowercased()
        switch filter {
        case "received":
            return lower.contains("from the phone") || lower.contains("received") || lower.contains("saved ")
        case "sent":
            return lower.contains("to the phone") || lower.hasPrefix("sent") || lower.contains("\nsent")
        default:
            return true
        }
    }

    /// "Friday 4 December" over every page title.
    public static func dateLine(_ date: Date = Date()) -> String {
        dayFormatter.string(from: date)
    }

    private static let dayFormatter: DateFormatter = {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_GB")
        formatter.dateFormat = "EEEE d MMMM"
        return formatter
    }()

    /// Clipboard history icon: a link, a number, or plain text.
    public static func clipKind(_ text: String) -> String {
        let clean = text.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        if clean.hasPrefix("http://") || clean.hasPrefix("https://") || clean.hasPrefix("www.") { return "link" }
        let digits = clean.filter(\.isNumber).count
        let letters = clean.filter(\.isLetter).count
        if digits >= 4 && digits >= letters { return "number" }
        return "text"
    }

    /// Shared folder state word under the sync circle.
    public static func folderState(on: Bool, paused: Bool) -> String {
        if !on { return "Off" }
        return paused ? "Paused" : "In sync"
    }

    /// Initials for an avatar. A phone number gets none (the view shows a person icon).
    public static func initials(_ name: String) -> String {
        let words = name.split(separator: " ").filter { word in word.first?.isLetter == true }
        if words.isEmpty { return "" }
        let letters = words.prefix(2).compactMap { $0.first.map { String($0).uppercased() } }
        return letters.joined()
    }

    /// Same address, same avatar colour.
    public static func colorIndex(_ address: String, count: Int) -> Int {
        guard count > 0 else { return 0 }
        var total = 0
        for scalar in address.unicodeScalars { total = (total &* 31 &+ Int(scalar.value)) & 0x7FFF_FFFF }
        return total % count
    }

    /// One row per phone number: the newest text first.
    public struct Conversation: Equatable, Identifiable {
        public let address: String
        public let last: StageFive.Sms
        public let count: Int
        public var id: String { address }
    }

    public static func conversations(_ messages: [StageFive.Sms]) -> [Conversation] {
        var newest: [String: StageFive.Sms] = [:]
        var counts: [String: Int] = [:]
        var order: [String] = []
        for sms in messages {
            let key = sms.address
            counts[key, default: 0] += 1
            if let seen = newest[key] {
                if sms.at > seen.at { newest[key] = sms }
            } else {
                newest[key] = sms
                order.append(key)
            }
        }
        return order.compactMap { key in
            guard let last = newest[key] else { return nil }
            return Conversation(address: key, last: last, count: counts[key] ?? 1)
        }
        .sorted { $0.last.at > $1.last.at }
    }

    /// The texts with one number, oldest first, like a chat.
    public static func thread(_ messages: [StageFive.Sms], address: String) -> [StageFive.Sms] {
        messages.filter { $0.address == address }.sorted { $0.at < $1.at }
    }

    public static func searchConversations(_ list: [Conversation], _ query: String) -> [Conversation] {
        let clean = query.trimmingCharacters(in: .whitespacesAndNewlines)
        if clean.isEmpty { return list }
        return list.filter {
            $0.address.localizedCaseInsensitiveContains(clean) || $0.last.body.localizedCaseInsensitiveContains(clean)
        }
    }

    /// Time on a text. `at` is milliseconds. Zero means the phone sent no time.
    public static func smsTime(_ at: Int64, now: Date = Date()) -> String {
        if at <= 0 { return "" }
        let date = Date(timeIntervalSince1970: TimeInterval(at) / 1000)
        if Calendar.current.isDate(date, inSameDayAs: now) { return timeFormatter.string(from: date) }
        if Calendar.current.isDateInYesterday(date) { return "Yesterday" }
        return shortDay.string(from: date)
    }

    private static let timeFormatter: DateFormatter = {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_GB")
        formatter.dateFormat = "HH:mm"
        return formatter
    }()

    private static let shortDay: DateFormatter = {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_GB")
        formatter.dateFormat = "d MMM"
        return formatter
    }()

    /// The keyboard shortcuts the Pages menu really has. Settings shows these.
    public static let shortcuts: [(title: String, keys: [String])] = [
        ("Settings", ["⌘", ","]),
        ("Go to page 1–\(ShortcutMap.order.count)", ["⌘", "1…\(ShortcutMap.order.count)"]),
        ("Search", ["⌘", "F"]),
        ("Send note", ["⌘", "↩"]),
        ("Close window", ["⌘", "W"]),
        ("Open the menu panel", ["⌘", "⇧", "D"]),
    ]

    /// Pills on the Home hero: only the batteries we really know.
    public static func heroPills(phoneBattery: String, macBattery: String) -> [String] {
        var pills: [String] = []
        let phone = phoneBattery.trimmingCharacters(in: .whitespacesAndNewlines)
        if !phone.isEmpty {
            pills.append(phone.lowercased().hasPrefix("phone") ? phone : "Phone battery \(phone)")
        }
        let mac = macBattery.trimmingCharacters(in: .whitespacesAndNewlines)
        if !mac.isEmpty { pills.append("Mac battery \(mac)") }
        return pills
    }

    /// Mirror quality label for the stat tile.
    public static func qualityLabel(_ raw: String) -> String {
        switch raw {
        case "low": return "Low"
        case "high": return "High"
        default: return "Medium"
        }
    }

    /// Song and artist from the "Playing Song - Artist" line, for the Now playing card.
    public static func nowParts(_ line: String) -> (title: String, artist: String, playing: Bool) {
        let raw = line.trimmingCharacters(in: .whitespacesAndNewlines)
        var rest = raw
        var playing = false
        if rest.hasPrefix("Playing ") {
            playing = true
            rest = String(rest.dropFirst("Playing ".count))
        } else if rest.hasPrefix("Paused ") {
            rest = String(rest.dropFirst("Paused ".count))
        } else {
            return (raw.isEmpty ? "Nothing is playing" : raw, "", false)
        }
        if let range = rest.range(of: " - ") {
            return (String(rest[..<range.lowerBound]), String(rest[range.upperBound...]), playing)
        }
        return (rest, "", playing)
    }
}
