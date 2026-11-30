import Combine
import Foundation

/// Photos page selection. PhotosPane reads this and calls PhotoPick through it.
public final class PhotoGridModel: ObservableObject {
    @Published public private(set) var selected: Set<String> = []
    @Published public private(set) var shown: Int = 30
    public let pageSize = 30

    public init() {}

    public func toggle(_ id: String) {
        selected = PhotoPick.toggle(selected, id)
    }

    public func selectOrClear(_ ids: [String]) {
        selected = PhotoPick.selectAll(ids, selected)
    }

    public func saveTitle() -> String {
        PhotoPick.saveTitle(selected.count)
    }

    public func selectLabel() -> String {
        PhotoPick.selectLabel(selected.count)
    }

    public func visibleCount(_ total: Int) -> Int {
        min(max(0, total), shown)
    }

    public func loadMore(total: Int) {
        shown = min(max(0, total), shown + pageSize)
    }

    public func canLoadMore(_ total: Int) -> Bool {
        shown < total
    }
}
