import Foundation

/// File send progress. The send loop turns its status line into this.
public struct TransferPace: Equatable {
    public var percent: Int
    public var label: String
    public var failed: Bool
    public var done: Bool

    public init(percent: Int = 0, label: String = "", failed: Bool = false, done: Bool = false) {
        self.percent = percent
        self.label = label
        self.failed = failed
        self.done = done
    }

    public static func from(line: String) -> TransferPace? {
        guard let range = line.range(of: #"(\d{1,3})%"#, options: .regularExpression) else { return nil }
        let digits = line[range].dropLast()
        let percent = min(100, Int(digits) ?? 0)
        let failed = line.localizedCaseInsensitiveContains("fail") || line.localizedCaseInsensitiveContains("could not")
        return TransferPace(percent: percent, label: line, failed: failed, done: percent >= 100 && !failed)
    }
}
