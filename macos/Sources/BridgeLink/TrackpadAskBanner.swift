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
                HStack(spacing: Theme.s12) {
                    ThemeWell(symbol: "hand.point.up.left")
                    Text(model.trackpadBanner().text)
                        .font(Theme.body)
                        .foregroundStyle(Theme.text)
                        .fixedSize(horizontal: false, vertical: true)
                }
                HStack(spacing: Theme.s12) {
                    ThemeButton(TrackpadAsk.allow, kind: .accent, expands: false) { TrackpadAskBanner.allow(model) }
                        .help("Allow the phone to move the pointer")
                    ThemeButton(TrackpadAsk.notNow, expands: false) { TrackpadAskBanner.notNow(model) }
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

    /// Allow on the banner. The button calls this. It only turns the trackpad on.
    static func allow(_ model: LinkModel) {
        MacTrackpad.allow(model)
    }

    /// Not now on the banner. The button calls this.
    static func notNow(_ model: LinkModel) {
        MacTrackpad.notNow(model)
    }
}
