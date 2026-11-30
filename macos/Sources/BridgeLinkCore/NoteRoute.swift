import Foundation

/// Home has one box. A single http or https link is sent as a link. Anything else is a note.
public enum NoteRoute {
    public static func sendIsLink(_ text: String) -> Bool {
        let trimmed = text.trimmingCharacters(in: .whitespacesAndNewlines)
        if trimmed.isEmpty { return false }
        if trimmed.contains(where: { $0.isWhitespace }) { return false }
        guard let url = URL(string: trimmed),
              let scheme = url.scheme?.lowercased(),
              scheme == "http" || scheme == "https",
              let host = url.host,
              !host.isEmpty else { return false }
        return true
    }
}
