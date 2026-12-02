import Foundation

/// Phone volume numbers for the Mac controls. Always 0 to 100.
public enum VolumeStep {
    public static let step = 10

    public static func parse(_ raw: String) -> Int? {
        guard let number = Int(raw.trimmingCharacters(in: .whitespaces)) else { return nil }
        return StageFour.clampVolume(number)
    }

    public static func nudge(_ current: String, by delta: Int) -> Int {
        StageFour.clampVolume((parse(current) ?? 50) + delta)
    }
}
