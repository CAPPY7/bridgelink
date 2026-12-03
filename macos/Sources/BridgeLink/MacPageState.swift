import BridgeLinkCore

/// Empty sentence for a page that loads data. Photos calls this.
enum MacPageState {
    static func empty(_ page: String) -> String {
        EmptyCopy.line(page, empty: true, failedPage: false)
    }
}
