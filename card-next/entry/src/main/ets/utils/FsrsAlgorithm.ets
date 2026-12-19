/**
 * v1.9 FSRS-4.5 核心记忆算法（ArkTS，与后端 17 维默认权重完全一致）
 */
export interface FsrsResult {
  stability: number
  difficulty: number
  retrievability: number
  intervalDays: number
  nextState: string
}

export class FsrsAlgorithm {
  private static readonly W: number[] = [
    0.4872, 1.4003, 3.7145, 13.8206,
    5.1618, 1.2298, 0.8975, 0.031,
    1.6474, 0.1367, 1.0461, 2.1072,
    0.0793, 0.3246, 1.587, 0.2272, 2.8755
  ]
  private static readonly FACTOR: number = 19.0 / 81.0
  private static readonly DECAY: number = -0.5

  static clampRetention(r: number): number {
    return Math.max(0.80, Math.min(0.95, r))
  }

  static retrievability(elapsedDays: number, stability: number): number {
    return Math.pow(1.0 + FsrsAlgorithm.FACTOR * Math.max(0.0, elapsedDays) / Math.max(0.1, stability), FsrsAlgorithm.DECAY)
  }

  static nextInterval(stability: number, desiredRetention: number = 0.90): number {
    const r = FsrsAlgorithm.clampRetention(desiredRetention)
    const raw = (Math.max(0.1, stability) / FsrsAlgorithm.FACTOR) * (Math.pow(r, 1.0 / FsrsAlgorithm.DECAY) - 1.0)
    return Math.max(1, Math.min(365, Math.round(raw)))
  }

  static review(currentStability: number | null, currentDifficulty: number | null,
                elapsedDays: number, grade: number, desiredRetention: number = 0.90): FsrsResult {
    const g = Math.max(1, Math.min(4, grade))
    const targetR = FsrsAlgorithm.clampRetention(desiredRetention)
    const W = FsrsAlgorithm.W
    if (currentStability === null || currentStability <= 0 || currentDifficulty === null || currentDifficulty <= 0) {
      const initS = Math.max(0.1, W[g - 1])
      const initD = Math.max(1.0, Math.min(10.0, W[4] - (g - 3) * W[5]))
      return {
        stability: initS,
        difficulty: initD,
        retrievability: 1.0,
        intervalDays: g === 1 ? 1 : FsrsAlgorithm.nextInterval(initS, targetR),
        nextState: g === 1 ? 'LEARNING' : 'REVIEW'
      }
    }
    const s = Math.max(0.1, currentStability)
    const d = Math.max(1.0, Math.min(10.0, currentDifficulty))
    const r = FsrsAlgorithm.retrievability(elapsedDays, s)
    const nextD = Math.max(1.0, Math.min(10.0, W[7] * W[4] + (1.0 - W[7]) * (d - W[6] * (g - 3))))
    if (g === 1) {
      const decayed = W[11] * Math.pow(nextD, -W[12]) * (Math.pow(s + 1.0, W[13]) - 1.0) * Math.exp(W[14] * (1.0 - r))
      return { stability: Math.max(0.1, Math.min(s, decayed)), difficulty: nextD, retrievability: r, intervalDays: 1, nextState: 'RELEARNING' }
    }
    const hardPenalty = g === 2 ? W[15] : 1.0
    const easyBonus = g === 4 ? W[16] : 1.0
    const growth = Math.exp(W[8]) * (11.0 - nextD) * Math.pow(s, -W[9]) * (Math.exp(W[10] * (1.0 - r)) - 1.0) * hardPenalty * easyBonus
    const nextS = Math.max(0.1, s * (growth + 1.0))
    return {
      stability: nextS,
      difficulty: nextD,
      retrievability: r,
      intervalDays: FsrsAlgorithm.nextInterval(nextS, targetR),
      nextState: 'REVIEW'
    }
  }
}
