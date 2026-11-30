import Foundation

/// Plain-text labels for the Devices page. Built as a String so SwiftUI never formats the port as "8,787".
public enum DeviceLabels {
    public static func thisMac(host: String, port: UInt16) -> String {
        "This Mac: \(host) · port \(String(port))"
    }
}
