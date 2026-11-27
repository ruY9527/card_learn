// SM-2 间隔重复算法实现
// 基于 SuperMemo 2 算法，用于计算卡片复习间隔

// 复习质量评分
export enum ReviewQuality {
  BLACKOUT = 0,     // 完全不记得
  INCORRECT = 1,    // 不正确，但看到答案后记起
  HARD = 2,         // 正确，但很困难
  GOOD = 3,         // 正确，有些犹豫
  EASY = 4,         // 正确，轻松
  PERFECT = 5       // 完美，非常轻松
}

// 简化评分（用户界面用）
export enum SimplifiedQuality {
  UNFAMILIAR = 1,   // 不熟
  VAGUE = 3,        // 模糊
  MASTERED = 5      // 掌握
}

// SM-2 算法结果
export class SM2Result {
  repetitions: number = 0
  easeFactor: number = 2.5
  interval: number = 0
  nextReviewDate: string = ''

  constructor(repetitions: number, easeFactor: number, interval: number, nextReviewDate: string) {
    this.repetitions = repetitions
    this.easeFactor = easeFactor
    this.interval = interval
    this.nextReviewDate = nextReviewDate
  }
}

export class SM2Algorithm {
  // 最小简易度因子
  private static readonly MIN_EASE_FACTOR: number = 1.3

  // 默认简易度因子
  private static readonly DEFAULT_EASE_FACTOR: number = 2.5

  /**
   * 计算下次复习时间
   * @param quality 复习质量评分 (0-5)
   * @param repetitions 当前连续正确次数
   * @param easeFactor 当前简易度因子
   * @param interval 当前间隔天数
   * @returns SM2Result 包含新的重复参数和下次复习日期
   */
  static calculateNextReview(
    quality: number,
    repetitions: number,
    easeFactor: number,
    interval: number
  ): SM2Result {
    let newRepetitions: number
    let newInterval: number

    // 先更新简易度因子，后续计算间隔时使用更新后的值
    let newEaseFactor: number = easeFactor + (0.1 - (5 - quality) * (0.08 + (5 - quality) * 0.02))
    if (newEaseFactor < SM2Algorithm.MIN_EASE_FACTOR) {
      newEaseFactor = SM2Algorithm.MIN_EASE_FACTOR
    }

    if (quality >= 3) {
      // 正确回答
      if (repetitions === 0) {
        newInterval = 1
      } else if (repetitions === 1) {
        newInterval = 6
      } else {
        // 使用更新后的 newEaseFactor 计算间隔
        newInterval = Math.round(interval * newEaseFactor)
      }
      newRepetitions = repetitions + 1
    } else {
      // 错误回答，重置
      newRepetitions = 0
      newInterval = 1
    }

    // 计算下次复习日期
    const now = new Date()
    now.setDate(now.getDate() + newInterval)
    const year = now.getFullYear()
    const month = String(now.getMonth() + 1).padStart(2, '0')
    const day = String(now.getDate()).padStart(2, '0')
    const nextReviewDate = `${year}-${month}-${day}`

    return new SM2Result(newRepetitions, newEaseFactor, newInterval, nextReviewDate)
  }

  /**
   * 使用简化评分计算（不熟/模糊/掌握）
   */
  static calculateWithSimplifiedQuality(
    quality: SimplifiedQuality,
    repetitions: number,
    easeFactor: number,
    interval: number
  ): SM2Result {
    return SM2Algorithm.calculateNextReview(quality, repetitions, easeFactor, interval)
  }

  /**
   * 获取默认的简易度因子
   */
  static getDefaultEaseFactor(): number {
    return SM2Algorithm.DEFAULT_EASE_FACTOR
  }

  /**
   * 计算记忆保持率
   * @param daysSinceLastReview 距上次复习的天数
   * @param stability 记忆稳定性
   * @returns 保持率 (0-1)
   */
  static calculateRetention(daysSinceLastReview: number, stability: number): number {
    if (stability <= 0) {
      return 0
    }
    return Math.exp(-daysSinceLastReview / stability)
  }

  /**
   * 根据难度等级获取建议的复习间隔
   */
  static getSuggestedInterval(difficulty: number): number {
    switch (difficulty) {
      case 1: return 1   // 简单 - 1天
      case 2: return 3   // 中等 - 3天
      case 3: return 7   // 困难 - 7天
      case 4: return 14  // 很难 - 14天
      case 5: return 30  // 极难 - 30天
      default: return 1
    }
  }
}
