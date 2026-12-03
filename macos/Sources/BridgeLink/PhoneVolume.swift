import BridgeLinkCore
import SwiftUI

/// The one volume path. Home, Settings, and the menu panel all build `PhoneVolume(model:)`.
/// The + and − buttons call `actions.louder()` and `actions.quieter()` from `make`.
@MainActor
struct PhoneVolumeActions {
    let quieter: () -> Void
    let louder: () -> Void
    let setLevel: (Int) -> Void

    static func make(_ model: LinkModel) -> PhoneVolumeActions {
        PhoneVolumeActions(
            quieter: { apply(model, VolumeStep.nudge(model.media.volumeText, by: -VolumeStep.step)) },
            louder: { apply(model, VolumeStep.nudge(model.media.volumeText, by: VolumeStep.step)) },
            setLevel: { apply(model, $0) }
        )
    }

    private static func apply(_ model: LinkModel, _ value: Int) {
        let level = min(100, max(0, value))
        model.media.volumeText = String(level)
        model.sendMedia("volume:\(level)")
    }
}

/// Phone volume: quieter, a slider, louder. The slider sends when you let go.
struct PhoneVolume: View {
    /// Counts builds. A page test fails if this stays put after the page is laid out.
    static var built = 0

    @ObservedObject var media: MediaStore
    let actions: PhoneVolumeActions
    @State private var dragging: Double?

    init(model: LinkModel) {
        Self.built += 1
        media = model.media
        actions = PhoneVolumeActions.make(model)
    }

    var body: some View {
        let level = Double(VolumeStep.parse(media.volumeText) ?? 50)
        HStack(spacing: Theme.s8) {
            Image(systemName: "speaker.wave.1").foregroundStyle(Theme.secondary).accessibilityHidden(true)
            ThemeButton("−", height: 28, access: "Phone quieter") { actions.quieter() }
            Slider(
                value: Binding(get: { dragging ?? level }, set: { dragging = $0 }),
                in: 0...100,
                onEditingChanged: { editing in
                    if !editing, let value = dragging {
                        dragging = nil
                        actions.setLevel(Int(value.rounded()))
                    }
                }
            )
            .accessibilityLabel("Phone volume")
            ThemeButton("+", height: 28, access: "Phone louder") { actions.louder() }
            Text("\(Int((dragging ?? level).rounded()))%")
                .font(Theme.caption)
                .foregroundStyle(Theme.secondary)
                .frame(width: 38, alignment: .trailing)
        }
    }
}
