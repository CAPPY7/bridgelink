import SwiftUI

/// The pop-up line at the bottom of the window and the menu-bar panel.
struct ToastView: View {
    @ObservedObject var store: ToastStore
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        Group {
            if !store.text.isEmpty {
                Text(store.text)
                    .font(Theme.button)
                    .foregroundStyle(Theme.window)
                    .padding(.horizontal, Theme.s16)
                    .padding(.vertical, Theme.s10)
                    .background(Capsule().fill(Theme.text))
                    .padding(.bottom, Theme.s16)
                    .transition(.move(edge: .bottom).combined(with: .opacity))
                    .accessibilityAddTraits(.isStaticText)
                    .allowsHitTesting(false)
            }
        }
        .animation(MotionGate.allows(reduceMotion) ? .easeInOut(duration: 0.2) : nil, value: store.text)
    }
}
