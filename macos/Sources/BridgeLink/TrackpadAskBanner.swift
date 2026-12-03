import AppKit
import BridgeLinkCore
import SwiftUI

struct TrackpadAskBanner: View {
    var model: LinkModel
    @Environment(\.pageStamp) private var pageStamp

    var body: some View {
        let _ = pageStamp
        if TrackpadAsk.shows(model.trackpadAsk) {
            ThemeCard {
                Text(model.trackpadBanner().text)
                    .font(Theme.body)
                    .foregroundStyle(Theme.text)
                HStack(spacing: Theme.s12) {
                    AppKitTextButton(title: TrackpadAsk.allow, access: TrackpadAsk.allow, accent: true) { MacTrackpad.allow(model) }
                        .frame(minWidth: 72, minHeight: 32)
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
