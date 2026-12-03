import AppKit
import BridgeLinkCore
import CoreImage
import Darwin
import Foundation
import Network
import Security
import ServiceManagement
import SwiftUI
import UniformTypeIdentifiers
import UserNotifications

@main
struct BridgeLinkApp: App {
    @NSApplicationDelegateAdaptor(AppDelegate.self) var delegate

    var body: some Scene {
        Settings {
            Text("Use the menu-bar icon. Drop a file on it, or press Command-Shift-D.")
                .padding()
                .frame(width: 320)
        }
        .commands {
            CommandGroup(replacing: .appSettings) {
                Button("Settings") {
                    NotificationCenter.default.post(name: .bridgePage, object: ShortcutMap.command(","))
                }
                .keyboardShortcut(KeyEquivalent(","), modifiers: .command)
            }
            CommandMenu("Pages") {
                pageButton("1")
                pageButton("2")
                pageButton("3")
                pageButton("4")
                pageButton("5")
                pageButton("6")
                pageButton("7")
                pageButton("8")
                pageButton("9")
                Button("Search") {
                    NotificationCenter.default.post(name: .bridgeFind, object: nil)
                }
                .keyboardShortcut("f", modifiers: .command)
                Button("Send note") {
                    NotificationCenter.default.post(name: .bridgeSend, object: nil)
                }
                .keyboardShortcut(.return, modifiers: .command)
                Button("Close") {
                    NotificationCenter.default.post(name: .bridgeClose, object: ShortcutMap.command("w"))
                }
                .keyboardShortcut("w", modifiers: .command)
            }
        }
    }

    private func pageButton(_ key: String) -> some View {
        let name = ShortcutMap.page(key) ?? key
        return Button(name) {
            NotificationCenter.default.post(name: .bridgePage, object: name)
        }
        .keyboardShortcut(KeyEquivalent(Character(key)), modifiers: .command)
    }
}
