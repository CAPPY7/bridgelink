import SwiftUI

/// The pop-up line at the bottom of the window and the menu-bar panel.
struct ToastView: View {
    @ObservedObject var store: ToastStore
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        Group {
            if !store.text.isEmpty {
                Text(store.text)
                    .font(Theme.body)
                    .foregroundStyle(Theme.text)
                    .padding(.horizontal, Theme.s16)
                    .padding(.vertical, Theme.s8)
                    .background(Capsule().fill(Theme.selected))
                    .overlay(Capsule().stroke(Theme.sidebarDivider, lineWidth: 1))
                    .padding(.bottom, Theme.s16)
                    .transition(.move(edge: .bottom).combined(with: .opacity))
                    .accessibilityAddTraits(.isStaticText)
                    .allowsHitTesting(false)
            }
        }
        .animation(MotionGate.allows(reduceMotion) ? .easeInOut(duration: 0.2) : nil, value: store.text)
    }
}
