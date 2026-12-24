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
    /// Title of the last "look at your phone" banner. Tests read it, because tests post no banner.
    var lastNote = ""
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
            ThemeTitle(text: "Mirror") {
                HStack(spacing: Theme.s8) {
                    ThemeButton("Stop", symbol: "stop.fill") { model.stopMirror() }
                    ThemeButton("Start mirror", symbol: "play.fill", kind: .accent) { model.startMirror() }
                }
            }
            Text(StageSix.mirrorSteps)
                .font(Theme.listen)
                .foregroundStyle(Theme.secondary)
                .fixedSize(horizontal: false, vertical: true)
            SplitColumns {
                VStack(alignment: .leading, spacing: Theme.s12) {
                    picture
                    HStack(spacing: Theme.s8) {
                        Circle()
                            .fill(six.mirror == nil ? Theme.faint : Theme.connected)
                            .frame(width: 8, height: 8)
                            .accessibilityHidden(true)
                        Text(live.line)
                            .font(Theme.body)
                            .foregroundStyle(Theme.secondary)
                            .frame(maxWidth: .infinity, alignment: .leading)
                    }
                }
                VStack(alignment: .leading, spacing: Theme.s16) {
                    ThemeCard {
                        ThemeCardHeader(title: "Stream") { EmptyView() }
                        VStack(alignment: .leading, spacing: Theme.s6) {
                            HStack {
                                Text("Size").font(Theme.caption).foregroundStyle(Theme.secondary)
                                Spacer(minLength: Theme.s8)
                                Text("\(six.picW)×\(six.picH)").font(Theme.rowTitle).foregroundStyle(Theme.text)
                            }
                            ThemeDivider()
                            HStack {
                                Text("Quality").font(Theme.caption).foregroundStyle(Theme.secondary)
                                Spacer(minLength: Theme.s8)
                                Text(DeskWords.qualityLabel(six.quality)).font(Theme.rowTitle).foregroundStyle(Theme.text)
                            }
                        }
                        Text("Quality").font(Theme.caption).foregroundStyle(Theme.secondary)
                        ThemeChoices(
                            options: [("Low", "low"), ("Medium", "medium"), ("High", "high")],
                            value: $six.quality,
                            access: "Quality"
                        )
                    }
                    ThemeCard {
                        ThemeCardHeader(title: "Controls") { EmptyView() }
                        HStack(spacing: Theme.s8) {
                            ThemeButton("Back", symbol: "chevron.left", height: 32, expands: true) { model.sendControl("back", 0, 0, 0, 0, "") }
                            ThemeButton("Home", symbol: "circle", height: 32, expands: true) { model.sendControl("home", 0, 0, 0, 0, "") }
                        }
                        HStack(spacing: Theme.s8) {
                            ThemeButton("Recents", symbol: "square.on.square", height: 32, expands: true) { model.sendControl("recents", 0, 0, 0, 0, "") }
                            ThemeButton("Scroll", symbol: "arrow.up.and.down", height: 32, expands: true) { model.sendControl("scroll", 5000, 7000, 5000, 3000, "") }
                        }
                        HStack(spacing: Theme.s8) {
                            ThemeField(placeholder: "Type on the phone", text: $six.typeText, symbol: "keyboard")
                            ThemeButton("Type", height: 40) { model.sendControl("text", 0, 0, 0, 0, six.typeText) }
                        }
                        Text(StageSix.controlSteps)
                            .font(Theme.caption)
                            .foregroundStyle(Theme.secondary)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                }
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
            ThemeTitle(text: "Webcam") {
                HStack(spacing: Theme.s8) {
                    ThemeButton("Stop", symbol: "stop.fill") { model.stopCamera() }
                    ThemeButton("Start camera", symbol: "video", kind: .accent) { model.startCamera() }
                }
            }
            Text(six.camStatus).font(Theme.listen).foregroundStyle(Theme.secondary)
                .fixedSize(horizontal: false, vertical: true)
            SplitColumns {
                ZStack {
                    Theme.mirrorBlack
                    if let image = six.camera {
                        Image(nsImage: image).resizable().scaledToFit()
                    } else {
                        VStack(spacing: Theme.s8) {
                            Image(systemName: "web.camera").font(Theme.pin).foregroundStyle(Theme.faint)
                            Text("Camera").font(Theme.body).foregroundStyle(Theme.secondary)
                        }
                    }
                }
                .frame(height: 360)
                .clipShape(RoundedRectangle(cornerRadius: Theme.radiusCard, style: .continuous))
                .overlay(RoundedRectangle(cornerRadius: Theme.radiusCard, style: .continuous).stroke(Theme.cardBorder, lineWidth: 1))
                .accessibilityLabel(six.camStatus)
                VStack(alignment: .leading, spacing: Theme.s16) {
                    ThemeCard {
                        ThemeCardHeader(title: "Camera") { EmptyView() }
                        ThemeChoices(
                            options: [("Front", "front"), ("Back", "back")],
                            value: Binding(
                                get: { six.facing },
                                set: {
                                    six.facing = $0
                                    if six.camOn { model.updateCamera() }
                                }
                            ),
                            access: six.facing == "front" ? "Front camera" : "Back camera"
                        )
                        HStack(spacing: Theme.s8) {
                            Text("Zoom").font(Theme.rowTitle).foregroundStyle(Theme.text)
                            Spacer(minLength: Theme.s8)
                            ThemeButton("Zoom −", height: 32) {
                                six.zoom = max(1, six.zoom - 1)
                                if six.camOn { model.updateCamera() }
                            }
                            Text("\(six.zoom)×").font(Theme.rowTitle).foregroundStyle(Theme.text)
                                .frame(minWidth: 28)
                            ThemeButton("Zoom +", height: 32) {
                                six.zoom = min(8, six.zoom + 1)
                                if six.camOn { model.updateCamera() }
                            }
                        }
                        ThemeDivider()
                        FlagToggle(
                            symbol: "bolt",
                            title: "Flash",
                            isOn: Binding(
                                get: { six.flash },
                                set: {
                                    six.flash = $0
                                    model.toast.show($0 ? "Flash is on" : "Flash is off")
                                    if six.camOn { model.updateCamera() }
                                }
                            )
                        )
                        FlagToggle(
                            symbol: "mic",
                            title: "Mic",
                            isOn: Binding(
                                get: { six.mic },
                                set: {
                                    six.mic = $0
                                    model.toast.show($0 ? "Camera sound is on" : "Camera sound is off")
                                    if six.camOn { model.updateCamera() }
                                }
                            )
                        )
                    }
                    ThemeCard {
                        Text(StageSix.camNote)
                            .font(Theme.caption)
                            .foregroundStyle(Theme.secondary)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                }
            }
        }
        .onDisappear { model.stopCamera() }
    }
}
