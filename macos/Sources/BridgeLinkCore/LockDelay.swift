import Foundation

/// Leave-lock wait is one of 15, 30, or 60 seconds. A tie snaps toward the lower value.
public enum LockDelay {
    public static func snap(_ seconds: Int) -> Int {
        let choices = [15, 30, 60]
        var best = 15
        var bestDist = Int.max
        for choice in choices {
            let dist = abs(seconds - choice)
            if dist < bestDist || (dist == bestDist && choice < best) {
                best = choice
                bestDist = dist
            }
        }
        return best
    }
}
