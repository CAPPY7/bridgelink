import Foundation

/// System reduced motion turns off the toast slide. The shell calls `allows`.
enum MotionGate {
    static func reduced(_ flag: Bool) -> Bool { flag }

    static func allows(_ reducedMotion: Bool) -> Bool { !reduced(reducedMotion) }
}
