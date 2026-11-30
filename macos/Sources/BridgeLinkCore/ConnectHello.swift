import Foundation

/// The Mac sends this after it accepts a phone hello. The phone clears "asleep" on it.
public enum ConnectHello {
    public static let ok = "hello_ok"
}
