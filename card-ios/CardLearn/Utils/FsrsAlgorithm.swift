import Foundation

/// v1.9 FSRS-4.5 核心记忆算法（Swift，与后端 17 维默认权重完全一致）
struct FsrsResult {
    let stability: Double
    let difficulty: Double
    let retrievability: Double
    let intervalDays: Int
    let nextState: String
}

enum FsrsAlgorithm {
    private static let w: [Double] = [
        0.4872, 1.4003, 3.7145, 13.8206,
        5.1618, 1.2298, 0.8975, 0.031,
        1.6474, 0.1367, 1.0461, 2.1072,
        0.0793, 0.3246, 1.587, 0.2272, 2.8755
    ]
    private static let factor = 19.0 / 81.0
    private static let decay = -0.5

    static func clampRetention(_ r: Double) -> Double {
        max(0.80, min(0.95, r))
    }

    static func retrievability(elapsedDays: Double, stability: Double) -> Double {
        pow(1.0 + factor * max(0.0, elapsedDays) / max(0.1, stability), decay)
    }

    static func nextInterval(stability: Double, desiredRetention: Double = 0.90) -> Int {
        let r = clampRetention(desiredRetention)
        let raw = (max(0.1, stability) / factor) * (pow(r, 1.0 / decay) - 1.0)
        return max(1, min(365, Int(raw.rounded())))
    }

    static func review(currentStability: Double?,
                       currentDifficulty: Double?,
                       elapsedDays: Double,
                       grade: Int,
                       desiredRetention: Double = 0.90) -> FsrsResult {
        let g = max(1, min(4, grade))
        let targetR = clampRetention(desiredRetention)
        guard let curS = currentStability, curS > 0, let curD = currentDifficulty, curD > 0 else {
            let initS = max(0.1, w[g - 1])
            let initD = max(1.0, min(10.0, w[4] - Double(g - 3) * w[5]))
            return FsrsResult(stability: initS, difficulty: initD, retrievability: 1.0,
                              intervalDays: g == 1 ? 1 : nextInterval(stability: initS, desiredRetention: targetR),
                              nextState: g == 1 ? "LEARNING" : "REVIEW")
        }
        let s = max(0.1, curS)
        let d = max(1.0, min(10.0, curD))
        let r = retrievability(elapsedDays: elapsedDays, stability: s)
        let nextD = max(1.0, min(10.0, w[7] * w[4] + (1.0 - w[7]) * (d - w[6] * Double(g - 3))))
        if g == 1 {
            let decayed = w[11] * pow(nextD, -w[12]) * (pow(s + 1.0, w[13]) - 1.0) * exp(w[14] * (1.0 - r))
            return FsrsResult(stability: max(0.1, min(s, decayed)), difficulty: nextD, retrievability: r,
                              intervalDays: 1, nextState: "RELEARNING")
        }
        let hardPenalty = (g == 2) ? w[15] : 1.0
        let easyBonus = (g == 4) ? w[16] : 1.0
        let growth = exp(w[8]) * (11.0 - nextD) * pow(s, -w[9]) * (exp(w[10] * (1.0 - r)) - 1.0) * hardPenalty * easyBonus
        let nextS = max(0.1, s * (growth + 1.0))
        return FsrsResult(stability: nextS, difficulty: nextD, retrievability: r,
                          intervalDays: nextInterval(stability: nextS, desiredRetention: targetR),
                          nextState: "REVIEW")
    }
}
