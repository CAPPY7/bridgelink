import Foundation

public struct AutoFeature: Equatable {
    public var name: String
    public var running: Bool
    public var startedMs: Int64
    public var lastUsedMs: Int64

    public init(name: String, running: Bool, startedMs: Int64, lastUsedMs: Int64) {
        self.name = name
        self.running = running
        self.startedMs = startedMs
        self.lastUsedMs = lastUsedMs
    }
}

/// The 30 second timer calls tick. Tests call tick with a fake clock.
public final class AutoScheduler {
    public var idleMin: Int
    public var mirror: AutoFeature
    public var camera: AutoFeature
    public var control: AutoFeature
    public var trackpad: AutoFeature
    public private(set) var stopped: [String] = []
    public private(set) var banner = ""

    public init(idleMin: Int = 10) {
        self.idleMin = idleMin
        mirror = AutoFeature(name: "Mirror", running: false, startedMs: 0, lastUsedMs: 0)
        camera = AutoFeature(name: "Camera", running: false, startedMs: 0, lastUsedMs: 0)
        control = AutoFeature(name: "Phone control", running: false, startedMs: 0, lastUsedMs: 0)
        trackpad = AutoFeature(name: "Trackpad", running: false, startedMs: 0, lastUsedMs: 0)
    }

    public func tick(nowMs: Int64) {
        stopped = []
        banner = ""
        for feature in [mirror, camera, control, trackpad] where feature.running {
            let decision = AutoStop.decide(
                nowMs: nowMs,
                startedMs: feature.startedMs,
                lastUsedMs: feature.lastUsedMs,
                idleMin: idleMin,
                maxMin: 0
            )
            if decision == .stopIdle || decision == .stopMax {
                stopped.append(feature.name)
                markStopped(feature.name)
            } else if decision == .warn {
                banner = "\(feature.name) stops in 1 minute"
            }
        }
    }

    public func keepOn(_ name: String, nowMs: Int64) {
        banner = ""
        touch(name, nowMs: nowMs)
    }

    public func noteUse(_ name: String, nowMs: Int64) {
        touch(name, nowMs: nowMs)
    }

    public func clearStop(_ name: String) {
        stopped.removeAll { $0 == name }
    }

    private func markStopped(_ name: String) {
        switch name {
        case "Mirror": mirror.running = false
        case "Camera": camera.running = false
        case "Phone control": control.running = false
        case "Trackpad": trackpad.running = false
        default: break
        }
    }

    private func touch(_ name: String, nowMs: Int64) {
        switch name {
        case "Mirror": mirror.lastUsedMs = nowMs
        case "Camera": camera.lastUsedMs = nowMs
        case "Phone control": control.lastUsedMs = nowMs
        case "Trackpad": trackpad.lastUsedMs = nowMs
        default: break
        }
    }
}
