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
        HStack(alignment: .center, spacing: Theme.s8) {
            Text(shown)
                .font(Theme.body)
                .foregroundStyle(Theme.text)
                .lineLimit(3)
                .frame(maxWidth: .infinity, alignment: .leading)
            ThemeButton("Delete", kind: .danger, expands: false, action: delete)
                .accessibilityLabel("Delete activity")
        }
    }
}

struct ActivityClear: View {
    let clear: () -> Void

    var body: some View {
        ThemeButton("Clear", kind: .secondary, expands: false, action: clear)
            .accessibilityLabel("Clear activity")
    }
}
