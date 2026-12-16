import AppKit
import BridgeLinkCore
import Foundation

extension LinkModel {
    func clockMs() -> Int64 {
        Int64(Date().timeIntervalSince1970 * 1000)
    }

    func pauseTrackpad() {
        let next = WakeTrack(savedOn: trackpadOn, live: !trackpadPaused).paused()
        trackpadPaused = !next.live
        guard trackpadOn else { return }
        send(type: "input", payload: ["on": "0"], on: live)
    }

    func resumeTrackpad() {
        let next = WakeTrack(savedOn: trackpadOn, live: false).resumed()
        trackpadPaused = !next.live
        if next.live { MacTrackpad.sendState(self) }
    }

    func tellAwake() {
        guard case .paired = phase else { return }
        send(type: "mac_awake", payload: [:], on: live)
    }

    func deviceLine(_ phone: PairedDevice) -> String {
        var paired = false
        if case .paired = phase { paired = true }
        return DeviceLine.status(
            phasePaired: paired,
            liveId: liveDeviceId,
            deviceId: phone.id,
            lastSeenMs: phone.lastSeen,
            nowMs: clockMs()
        )
    }

    func trackpadBanner() -> TrackpadBanner {
        TrackpadBanner(ask: trackpadAsk, saved: trackpadOn)
    }

    func togglePhoto(_ id: String) {
        photoGrid.toggle(id)
        photoPicked = photoGrid.selected
    }

    func selectPhotos(_ ids: [String]) {
        photoGrid.selectOrClear(ids)
        photoPicked = photoGrid.selected
    }

    func applySearch(nowMs: Int64) -> Bool {
        let ok = Debounce.ready(lastMs: lastSearchMs, nowMs: nowMs)
        if ok { lastSearchMs = nowMs }
        return ok
    }

    func noteMirrorUse() {
        auto.noteUse("Mirror", nowMs: clockMs())
    }

    func armAutoClock() {
        if autoClock != nil { return }
        let clock = DispatchSource.makeTimerSource(queue: queue)
        clock.schedule(deadline: .now() + 30, repeating: 30)
        clock.setEventHandler { [weak self] in
            Task { @MainActor in self?.runAutoStop(nowMs: self?.clockMs() ?? 0) }
        }
        autoClock = clock
        clock.resume()
    }

    func runAutoStop(nowMs: Int64) {
        let minutes = Int(autoChoice) ?? 10
        auto.idleMin = minutes
        auto.mirror.running = six.mirrorOn
        if six.mirrorOn && auto.mirror.startedMs == 0 { auto.mirror.startedMs = nowMs }
        auto.camera.running = six.camOn
        if six.camOn && auto.camera.startedMs == 0 { auto.camera.startedMs = nowMs }
        auto.control.running = six.controlOn
        if six.controlOn && auto.control.startedMs == 0 { auto.control.startedMs = nowMs }
        if !six.controlOn { auto.control.startedMs = 0 }
        auto.trackpad.running = trackpadOn && !trackpadPaused
        if auto.trackpad.running && auto.trackpad.startedMs == 0 { auto.trackpad.startedMs = nowMs }
        auto.tick(nowMs: nowMs)
        if auto.stopped.contains("Mirror") {
            stopMirror()
            auto.mirror.startedMs = 0
        }
        if auto.stopped.contains("Camera") {
            stopCamera()
            auto.camera.startedMs = 0
        }
        if auto.stopped.contains("Phone control") {
            six.controlOn = false
            send(type: "control_stop", payload: [:], on: live)
            auto.control.startedMs = 0
        }
        if auto.stopped.contains("Trackpad") {
            pauseTrackpad()
            auto.trackpad.startedMs = 0
        }
        autoBanner = auto.banner
    }

    func keepAutoOn() {
        let now = clockMs()
        for name in ["Mirror", "Camera", "Phone control", "Trackpad"] {
            auto.keepOn(name, nowMs: now)
        }
        autoBanner = ""
        toast.show("Keeping Mirror, Camera, phone control and trackpad on")
    }

    func armMirrorWatch() {
        if mirrorClock != nil { return }
        let clock = DispatchSource.makeTimerSource(queue: queue)
        clock.schedule(deadline: .now() + 1, repeating: 1)
        clock.setEventHandler { [weak self] in
            Task { @MainActor in self?.tickMirror() }
        }
        mirrorClock = clock
        clock.resume()
    }

    /// The 1-second mirror check stops with the mirror, so it does not tick forever.
    func stopMirrorClock() {
        mirrorClock?.cancel()
        mirrorClock = nil
    }

    func tickMirror() {
        guard six.mirrorOn else { return }
        let now = clockMs()
        mirrorLive.tick(nowMs: now)
        six.mirrorStatus = mirrorLive.line
        if mirrorLive.askKey {
            send(type: "mirror_key", payload: [:], on: live)
        }
    }

    func setAutoChoice(_ value: String) {
        autoChoice = value
        UserDefaults.standard.set(value, forKey: "autoStopMin")
        auto.idleMin = Int(value) ?? 10
    }
}
