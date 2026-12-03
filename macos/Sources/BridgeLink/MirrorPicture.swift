import AppKit
import BridgeLinkCore
import SwiftUI

/// The mirror stage. Geometry lives here, not in a scrolling row in SixPages.
struct MirrorPicture: View {
    let image: NSImage?
    let line: String
    let picW: Int
    let picH: Int
    let onPoint: (String, Int, Int, Int, Int) -> Void

    var body: some View {
        let height = max(400, StageSix.paneHeight(picW, picH, 711))
        return GeometryReader { geo in
            ZStack {
                Theme.mirrorBlack
                if let image {
                    Image(nsImage: image).resizable().scaledToFit()
                }
                if image == nil {
                    Text(line)
                        .font(Theme.body)
                        .foregroundStyle(Theme.secondary)
                        .multilineTextAlignment(.center)
                        .padding(Theme.s24)
                }
            }
            .clipShape(RoundedRectangle(cornerRadius: Theme.radiusL, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: Theme.radiusL, style: .continuous).stroke(Theme.cardBorder, lineWidth: 1))
            .gesture(DragGesture(minimumDistance: 0).onEnded { value in
                let viewW = Int(geo.size.width)
                let viewH = Int(geo.size.height)
                guard let start = StageSix.picturePoint(
                    viewW: viewW, viewH: viewH, picW: picW, picH: picH,
                    px: Int(value.startLocation.x), py: Int(value.startLocation.y)
                ), let end = StageSix.picturePoint(
                    viewW: viewW, viewH: viewH, picW: picW, picH: picH,
                    px: Int(value.location.x), py: Int(value.location.y)
                ) else { return }
                let moved = abs(start.0 - end.0) + abs(start.1 - end.1) > 80
                onPoint(moved ? "drag" : "tap", start.0, start.1, end.0, end.1)
            })
            .accessibilityElement(children: .combine)
            .accessibilityLabel(line)
        }
        .frame(height: CGFloat(height))
    }
}
