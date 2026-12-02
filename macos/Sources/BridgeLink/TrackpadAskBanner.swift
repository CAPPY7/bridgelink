import AppKit
import BridgeLinkCore
import SwiftUI

struct TrackpadAskBanner: View {
    @EnvironmentObject private var model: LinkModel
    @Environment(\.pageStamp) private var pageStamp

    var body: some View {
        let _ = pageStamp
        if TrackpadAsk.shows(model.trackpadAsk) {
            ThemeCard {
                Text(model.trackpadBanner().text)
                    .font(Theme.body)
                    .foregroundStyle(Theme.text)
                HStack(spacing: 12) {
                    ThemeButton(TrackpadAsk.allow, kind: .accent, expands: false) { MacTrackpad.allow(model) }
                        .help("Allow the phone to move the pointer")
                    ThemeButton(TrackpadAsk.notNow, expands: false) { MacTrackpad.notNow(model) }
                        .help("Leave the trackpad off")
                    if !model.accessTrusted {
                        ThemeButton(TrackpadAsk.accessibility, expands: false) { model.explainPointer() }
                            .help("Open Accessibility settings")
                    }
                }
            }
            .onAppear { model.accessTrusted = MacInput.trusted() }
            .onReceive(NotificationCenter.default.publisher(for: NSApplication.didBecomeActiveNotification)) { _ in
                model.accessTrusted = MacInput.trusted()
            }
        }
    }
}
