import Foundation

/// Long file names keep the start and the end. The row does not wrap the name into the layout.
enum FileNameFit {
    static func middle(_ name: String, max: Int) -> String {
        let clean = name.trimmingCharacters(in: .whitespacesAndNewlines)
        if max < 5 || clean.count <= max { return clean }
        let keep = max - 1
        let head = keep / 2
        let tail = keep - head
        let start = clean.index(clean.startIndex, offsetBy: head)
        let end = clean.index(clean.endIndex, offsetBy: -tail)
        return String(clean[..<start]) + "…" + String(clean[end...])
    }

    static func symbol(_ name: String) -> String {
        let lower = name.lowercased()
        if lower.hasSuffix(".png") || lower.hasSuffix(".jpg") || lower.hasSuffix(".jpeg") || lower.hasSuffix(".heic") {
            return "photo"
        }
        if lower.hasSuffix(".zip") { return "doc.zipper" }
        if lower.contains("fail") { return "xmark.circle" }
        return "doc"
    }
}
