import Foundation

// MARK: - v1.6 深度备考契约
// 字段名与后端 VO/DTO 严格逐字一致（章节树 / 挖空卡 / 收藏 / 错题本 / 卡组 / 快测）

// ---------- 通用分页 ----------
struct DeepPageVO<T: Codable>: Codable {
    let records: [T]
    let total: Int
    let size: Int?
    let current: Int?
    let pages: Int?
}

// ---------- Phase 1 章节目录树 ----------
struct ChapterTreeVO: Codable {
    let chapterId: Int
    let subjectId: Int
    let parentId: Int
    let chapterName: String
    let orderNum: Int?
    let description: String?
    let totalCards: Int
    let masteredCards: Int
    let dueCards: Int
    let masteryRate: Double
    let children: [ChapterTreeVO]
}

// ---------- Phase 2 挖空卡（cardType / clozeCount 已并入 CardVO，此处定义轻量摘要） ----------
struct ClozeCardVO: Codable {
    let cardId: Int
    let cardType: String
    let clozeCount: Int?
    let frontContent: String
    let backContent: String?
}

// ---------- Phase 3 收藏夹 ----------
struct FavoriteToggleDTO: Codable {
    let cardId: Int
    let remark: String?
}

struct FavoriteToggleVO: Codable {
    let favorited: Bool
    let totalCount: Int
}

struct FavoriteCheckVO: Codable {
    let cardId: Int
    let favorited: Bool
}

struct FavoriteCardVO: Codable {
    let cardId: Int
    let subjectId: Int?
    let subjectName: String?
    let chapterId: Int?
    let cardType: String?
    let clozeCount: Int?
    let frontContent: String
    let backContent: String?
    let status: Int?
    let remark: String?
    let favoriteTime: String?
}

// ---------- Phase 3 错题本 ----------
struct SubjectWrongCountVO: Codable {
    let subjectId: Int
    let subjectName: String?
    let count: Int
}

struct WrongBookSummaryVO: Codable {
    let totalCount: Int
    let todayDismissed: Int
    let subjectCounts: [SubjectWrongCountVO]
}

struct WrongCardVO: Codable {
    let cardId: Int
    let subjectId: Int?
    let subjectName: String?
    let chapterId: Int?
    let frontContent: String
    let backContent: String?
    let cardType: String?
    let clozeCount: Int?
    let status: Int?
    let failStreak: Int?
    let lastQuality: Int?
    let lastStudyTime: String?
}

// ---------- Phase 3 自定义卡组 ----------
struct UserDeckDTO: Codable {
    let deckId: Int?
    let deckName: String
    let description: String?
    let coverTheme: String?
    let isPublic: Int?
}

struct UserDeckVO: Codable {
    let deckId: Int
    let userId: Int
    let deckName: String
    let description: String?
    let coverTheme: String?
    let isPublic: Int?
    let shareCode: String?
    let cloneCount: Int?
    let cardCount: Int?
    let masteredCount: Int?
    let createTime: String?
}

struct DeckCardVO: Codable {
    let cardId: Int
    let subjectId: Int?
    let subjectName: String?
    let frontContent: String
    let backContent: String?
    let cardType: String?
    let clozeCount: Int?
    let sortOrder: Int?
    let status: Int?
}

struct DeckShareVO: Codable {
    let deckId: Int
    let deckName: String
    let description: String?
    let coverTheme: String?
    let cloneCount: Int?
    let cardCount: Int
    let sampleCards: [DeckCardVO]
}

// ---------- Phase 4 冲刺快测 ----------
struct QuizStartDTO: Codable {
    let mode: String          // WEAK_FIRST / CHAPTER / DECK / RANDOM
    let subjectId: Int?
    let chapterId: Int?
    let deckId: Int?
    let count: Int
    let timeLimitSec: Int?
}

struct QuizAnswerDTO: Codable {
    let seqNo: Int
    let resultStatus: Int     // 0 不会 / 1 模糊 / 2 掌握
    let timeSpentSec: Int
}

struct QuizItemVO: Codable {
    let seqNo: Int
    let cardId: Int
    let subjectId: Int?
    let chapterId: Int?
    let cardType: String?
    let frontContent: String
    let backContent: String?
}

struct QuizStartVO: Codable {
    let sessionId: Int
    let mode: String
    let totalCount: Int
    let timeLimitSec: Int?
    let items: [QuizItemVO]
}

struct ChapterAccuracyVO: Codable {
    let chapterId: Int?
    let chapterName: String?
    let total: Int
    let correct: Int
    let accuracy: Double
}

struct SubjectAccuracyVO: Codable {
    let subjectId: Int?
    let subjectName: String?
    let total: Int
    let correct: Int
    let accuracy: Double
}

struct QuizSlowCardVO: Codable {
    let cardId: Int
    let frontContent: String
    let timeSpentSec: Int
    let resultStatus: Int?
}

struct QuizReportVO: Codable {
    let sessionId: Int
    let mode: String
    let totalCount: Int
    let answeredCount: Int
    let correctCount: Int
    let fuzzyCount: Int
    let wrongCount: Int
    let score: Int
    let timeLimitSec: Int?
    let timeSpentSec: Int
    let startTime: String?
    let finishTime: String?
    let chapterAccuracy: [ChapterAccuracyVO]
    let subjectAccuracy: [SubjectAccuracyVO]
    let slowestCards: [QuizSlowCardVO]
    let wrongCardIds: [Int]
}

struct QuizHistoryVO: Codable {
    let sessionId: Int
    let mode: String
    let subjectId: Int?
    let chapterId: Int?
    let deckId: Int?
    let totalCount: Int?
    let answeredCount: Int?
    let correctCount: Int?
    let score: Int?
    let status: String?
    let startTime: String?
    let finishTime: String?
}


// MARK: - v6.7 卡片扩展资料（文章/视频外链）
struct CardResourceVO: Codable, Identifiable {
    let resourceId: Int
    let cardId: Int
    let resourceType: String
    let title: String
    let url: String
    let jumpUrl: String?
    let embedUrl: String?
    let platform: String?
    let startSeconds: Int?
    let extractedSummary: String?
    let scope: String?
    let linkStatus: String?
    let editable: Bool?

    var id: Int { resourceId }
}
