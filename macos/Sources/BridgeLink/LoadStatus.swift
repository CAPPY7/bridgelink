import SwiftUI

/// Loading sentence, or a plain error with Try again. Hidden when the page is idle.
struct LoadStatus: View {
    let sentence: String
    let failed: Bool
    let retry: () -> Void

    var body: some View {
        if !sentence.isEmpty {
            ThemeCard {
                HStack(spacing: Theme.s12) {
                    ThemeWell(symbol: failed ? "exclamationmark.triangle" : "arrow.triangle.2.circlepath")
                    Text(sentence)
                        .font(Theme.body)
                        .foregroundStyle(Theme.text)
                        .fixedSize(horizontal: false, vertical: true)
                        .frame(maxWidth: .infinity, alignment: .leading)
                    if failed {
                        ThemeButton("Try again", symbol: "arrow.clockwise", kind: .accent, expands: false, action: retry)
                    }
                }
            }
        }
    }
}
