import Combine
import Foundation

/// Texts live here so a new message does not republish the rest of LinkModel.
public final class InboxBoard: ObservableObject {
    @Published public private(set) var messages: [StageFive.Sms] = []
    public let pace = InboxPace()
    public private(set) var publishes = 0

    public init() {}

    public func snapshot() -> [StageFive.Sms] {
        pace.staged ?? messages
    }

    public func replace(_ items: [StageFive.Sms]) {
        pace.staged = nil
        messages = items
        publishes += 1
    }

    public func clear() {
        replace([])
    }

    /// One incoming text. Returns true only when the UI array was assigned.
    /// The clock includes that assignment, which is what the window actually draws.
    @discardableResult
    public func accept(_ item: StageFive.Sms, nowMs: Int64) -> Bool {
        let started = DispatchTime.now().uptimeNanoseconds
        let next = StageFive.addSms(pace.staged ?? messages, item)
        pace.staged = next
        guard pace.due(nowMs) else {
            pace.note(Int64((DispatchTime.now().uptimeNanoseconds &- started) / 1_000_000))
            return false
        }
        messages = next
        pace.staged = nil
        publishes += 1
        pace.note(Int64((DispatchTime.now().uptimeNanoseconds &- started) / 1_000_000))
        return true
    }
}
