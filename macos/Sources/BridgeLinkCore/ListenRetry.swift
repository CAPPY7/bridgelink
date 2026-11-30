import Foundation

/// What the listener does after a port error. LinkListen calls this.
/// The port moves only on address-in-use. Every other error still backs off.
public enum ListenRetry {
    public struct Step: Equatable {
        public var portAttempt: Int
        public var failures: Int
        public var delay: Double
        public var lastError: Int32

        public init(portAttempt: Int, failures: Int, delay: Double, lastError: Int32) {
            self.portAttempt = portAttempt
            self.failures = failures
            self.delay = delay
            self.lastError = lastError
        }
    }

    public static func failed(portAttempt: Int, failures: Int, errno: Int32) -> Step {
        var nextPort = portAttempt
        if errno == ListenPlan.addressInUse { nextPort += 1 }
        let nextFail = failures + 1
        return Step(
            portAttempt: nextPort,
            failures: nextFail,
            delay: ListenPlan.retryDelay(attempt: nextFail),
            lastError: errno
        )
    }

    public static func ready() -> Step {
        Step(portAttempt: 0, failures: 0, delay: 0, lastError: 0)
    }
}
