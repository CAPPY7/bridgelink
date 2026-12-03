import AppKit
import BridgeLinkCore
import SwiftUI

@MainActor
final class SixHold: ObservableObject {
    @Published var mirror: NSImage?
    @Published var camera: NSImage?
    @Published var mirrorOn = false
    @Published var camOn = false
    @Published var controlOn = false
    @Published var quality = "medium"
    @Published var facing = "back"
    @Published var zoom = 1
    @Published var flash = false
    @Published var mic = false
    @Published var mirrorStatus = "Waiting for the phone to allow the screen."
    @Published var camStatus = "The phone camera shows here. Share this window in a call if you need it there."
    @Published var picW = 1280
    @Published var picH = 720
    @Published var typeText = ""
    let video = H264Decoder()
    let pump: PicturePump
    var onDecoded: (() -> Void)?

    init() {
        pump = PicturePump(video: video)
        video.onImage = { [weak self] image in
            let picture = NSImage(cgImage: image, size: NSSize(width: image.width, height: image.height))
            Task { @MainActor in
                self?.mirror = picture
                self?.onDecoded?()
            }
        }
        pump.onCamera = { [weak self] image in
            let picture = NSImage(cgImage: image, size: NSSize(width: image.width, height: image.height))
            Task { @MainActor in self?.camera = picture }
        }
    }
}

struct MirrorPane: View {
    var model: LinkModel

    var body: some View {
        MirrorBody(model: model, six: model.six, live: model.mirrorLive)
    }
}

private struct MirrorBody: View {
    var model: LinkModel
    @ObservedObject var six: SixHold
    @ObservedObject var live: MirrorLive

    var body: some View {
        ThemePage {
            ThemeTitle(text: "Mirror") { EmptyView() }
            Text(StageSix.mirrorSteps)
                .font(Theme.listen)
                .foregroundStyle(Theme.secondary)
                .fixedSize(horizontal: false, vertical: true)
            HStack(spacing: Theme.s12) {
                Text("Quality").font(Theme.caption).foregroundStyle(Theme.secondary)
                ThemeChoices(
                    options: [("Low", "low"), ("Medium", "medium"), ("High", "high")],
                    value: $six.quality,
                    access: "Quality"
                )
                .frame(maxWidth: 320)
                Spacer(minLength: Theme.s8)
                ThemeButton("Stop") { model.stopMirror() }
                ThemeButton("Start mirror", kind: .accent) { model.startMirror() }
            }
            picture
            Text(live.line)
                .font(Theme.body)
                .foregroundStyle(Theme.secondary)
                .frame(maxWidth: .infinity, alignment: .leading)
            HStack(spacing: Theme.s8) {
                ThemeButton("Back", height: 32) { model.sendControl("back", 0, 0, 0, 0, "") }
                ThemeButton("Home", height: 32) { model.sendControl("home", 0, 0, 0, 0, "") }
                ThemeButton("Recents", height: 32) { model.sendControl("recents", 0, 0, 0, 0, "") }
                ThemeButton("Scroll", height: 32) { model.sendControl("scroll", 5000, 7000, 5000, 3000, "") }
                ThemeField(placeholder: "Type on the phone", text: $six.typeText)
                ThemeButton("Type", height: 32) { model.sendControl("text", 0, 0, 0, 0, six.typeText) }
            }
            ThemeCard {
                Text(StageSix.controlSteps)
                    .font(Theme.listen)
                    .foregroundStyle(Theme.secondary)
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
        .onDisappear { model.stopMirror() }
    }

    private var picture: some View {
        MirrorPicture(image: six.mirror, line: live.line, picW: six.picW, picH: six.picH) { kind, a, b, c, d in
            model.sendControl(kind, a, b, c, d, "")
        }
    }
}

struct WebcamPane: View {
    var model: LinkModel

    var body: some View {
        WebcamBody(model: model, six: model.six)
    }
}

private struct WebcamBody: View {
    var model: LinkModel
    @ObservedObject var six: SixHold

    var body: some View {
        ThemePage {
            ThemeTitle(text: "Webcam") { EmptyView() }
            Text(six.camStatus).font(Theme.body).foregroundStyle(Theme.secondary)
            Text(StageSix.camNote).font(Theme.caption).foregroundStyle(Theme.secondary)
            HStack(spacing: Theme.s8) {
                ThemeButton(six.facing == "front" ? "Front camera" : "Back camera", height: 32) {
                    six.facing = six.facing == "front" ? "back" : "front"
                    if six.camOn { model.updateCamera() }
                }
                ThemeButton("Zoom −", height: 32) {
                    six.zoom = max(1, six.zoom - 1)
                    if six.camOn { model.updateCamera() }
                }
                Text(String(six.zoom)).font(Theme.body).foregroundStyle(Theme.text)
                ThemeButton("Zoom +", height: 32) {
                    six.zoom = min(8, six.zoom + 1)
                    if six.camOn { model.updateCamera() }
                }
                ThemeButton(six.flash ? "Flash on" : "Flash off", height: 32) {
                    six.flash.toggle()
                    if six.camOn { model.updateCamera() }
                }
                ThemeButton(six.mic ? "Mic on" : "Mic off", height: 32) {
                    six.mic.toggle()
                    if six.camOn { model.updateCamera() }
                }
            }
            HStack(spacing: Theme.s8) {
                ThemeButton("Start camera", kind: .accent) { model.startCamera() }
                ThemeButton("Stop") { model.stopCamera() }
            }
            ZStack {
                Theme.mirrorBlack
                if let image = six.camera {
                    Image(nsImage: image).resizable().scaledToFit()
                } else {
                    Text("Camera").foregroundStyle(Theme.secondary)
                }
            }
            .frame(height: 360)
            .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 14, style: .continuous).stroke(Theme.cardBorder, lineWidth: 1))
            .accessibilityLabel(six.camStatus)
        }
        .onDisappear { model.stopCamera() }
    }
}
