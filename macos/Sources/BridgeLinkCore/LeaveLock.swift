import Foundation

/// A lock request from the phone runs only when leave-lock is already on.
public enum LeaveLock {
    public static func allow(_ leaveLockOn: Bool, _ isLock: Bool) -> Bool {
        leaveLockOn && isLock
    }
}
