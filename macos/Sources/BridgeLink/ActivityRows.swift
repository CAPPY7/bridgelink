import BridgeLinkCore
import SwiftUI

/// Delete and Clear for one activity row. The button calls deleteActivity on the raw line.
enum ActivityActions {
    static func remove(line: String, url: URL) -> [String] {
        HistoryFile.delete(line: line, url: url)
    }

    static func clearFile(url: URL) -> [String] {
        HistoryFile.clear(url: url)
    }

    @MainActor
    static func onRow(_ model: LinkModel, line: String) {
        model.deleteActivity(line)
    }

    @MainActor
    static func onClear(_ model: LinkModel) {
        model.clearActivity()
    }
}

struct ActivityLine: View {
    let shown: String
    let delete: () -> Void

    var body: some View {
        let parts = DeskWords.rowParts(shown)
        HStack(alignment: .center, spacing: Theme.s12) {
            FileBadge(kind: DeskWords.fileKind(DeskWords.fileName(parts.title)))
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
            .accessibilityElement(children: .combine)
            ThemeIconButton(symbol: "trash", helpText: "Delete activity", tint: Theme.dangerText, action: delete)
        }
    }
}

struct ActivityClear: View {
    let clear: () -> Void

    var body: some View {
        ThemeButton("Clear", kind: .secondary, height: 30, expands: false, action: clear)
            .accessibilityLabel("Clear activity")
    }
}
