import BridgeLinkCore
import SwiftUI

/// Phone volume: quieter, a slider, louder. The slider sends when you let go.
struct PhoneVolume: View {
    @ObservedObject var media: MediaStore
    let send: (Int) -> Void
    @State private var dragging: Double?

    var body: some View {
        let level = Double(VolumeStep.parse(media.volumeText) ?? 50)
        HStack(spacing: Theme.s8) {
            Image(systemName: "speaker.wave.1").foregroundStyle(Theme.secondary).accessibilityHidden(true)
            AppKitTextButton(title: "−", access: "Phone quieter") { set(VolumeStep.nudge(media.volumeText, by: -VolumeStep.step)) }
                .frame(width: 36, height: 28)
            Slider(
                value: Binding(get: { dragging ?? level }, set: { dragging = $0 }),
                in: 0...100,
                onEditingChanged: { editing in
                    if !editing, let value = dragging {
                        dragging = nil
                        set(Int(value.rounded()))
                    }
                }
            )
            .accessibilityLabel("Phone volume")
            AppKitTextButton(title: "+", access: "Phone louder") { set(VolumeStep.nudge(media.volumeText, by: VolumeStep.step)) }
                .frame(width: 36, height: 28)
            Text("\(Int((dragging ?? level).rounded()))%")
                .font(Theme.caption)
                .foregroundStyle(Theme.secondary)
                .frame(width: 38, alignment: .trailing)
        }
    }

    private func set(_ value: Int) {
        media.volumeText = String(value)
        send(value)
    }
}
