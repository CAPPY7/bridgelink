import Foundation

/// Selection for the Photos grid. The pane calls these. Counts stay in the button title.
public enum PhotoPick {
    public static func toggle(_ selected: Set<String>, _ id: String) -> Set<String> {
        var next = selected
        if next.contains(id) { next.remove(id) } else { next.insert(id) }
        return next
    }

    /// Select all when nothing is selected. Clear when anything is selected.
    public static func selectAll(_ ids: [String], _ selected: Set<String>) -> Set<String> {
        if !selected.isEmpty { return [] }
        return Set(ids)
    }

    public static func saveTitle(_ count: Int) -> String {
        "Save \(max(0, count)) to Downloads"
    }

    public static func selectLabel(_ count: Int) -> String {
        count > 0 ? "Clear selection" : "Select all"
    }
}
