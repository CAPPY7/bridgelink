import SwiftUI

/// The pop-up line at the bottom of the window and the menu-bar panel.
struct ToastView: View {
    @ObservedObject var store: ToastStore

    var body: some View {
        Group {
            if !store.text.isEmpty {
                Text(store.text)
                    .font(Theme.body)
                    .foregroundStyle(Theme.text)
                    .padding(.horizontal, 16)
                    .padding(.vertical, 10)
                    .background(Capsule().fill(Theme.selected))
                    .overlay(Capsule().stroke(Theme.sidebarDivider, lineWidth: 1))
                    .padding(.bottom, 18)
                    .transition(.move(edge: .bottom).combined(with: .opacity))
                    .accessibilityAddTraits(.isStaticText)
                    .allowsHitTesting(false)
            }
        }
        .animation(.easeInOut(duration: 0.2), value: store.text)
    }
}
