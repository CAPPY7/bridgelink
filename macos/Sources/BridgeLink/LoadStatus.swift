import SwiftUI

/// Loading sentence, or a plain error with Try again. Hidden when the page is idle.
struct LoadStatus: View {
    let sentence: String
    let failed: Bool
    let retry: () -> Void

    var body: some View {
        if !sentence.isEmpty {
            ThemeCard {
                Text(sentence)
                    .font(Theme.body)
                    .foregroundStyle(Theme.text)
                    .fixedSize(horizontal: false, vertical: true)
                if failed {
                    ThemeButton("Try again", kind: .accent, expands: false, action: retry)
                }
            }
        }
    }
}
