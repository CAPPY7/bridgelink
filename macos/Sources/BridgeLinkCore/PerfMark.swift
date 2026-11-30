import Foundation
import os

/// Intervals for Instruments. Names are static so they cannot contain secrets.
public enum PerfMark {
    private static let log = OSLog(subsystem: "app.bridgelink", category: "perf")

    public static func begin(_ name: StaticString) -> OSSignpostID {
        let id = OSSignpostID(log: log)
        os_signpost(.begin, log: log, name: name, signpostID: id)
        return id
    }

    public static func end(_ name: StaticString, _ id: OSSignpostID) {
        os_signpost(.end, log: log, name: name, signpostID: id)
    }
}
