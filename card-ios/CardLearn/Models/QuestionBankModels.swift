import Foundation

// MARK: - v6.8 - v7.4 统一题库与双向题卡闭环模型（字段名与后端 VO 逐字一致）

struct QuestionOptionVO: Codable {
    let key: String?
    let text: String?
}

struct QuestionSourceVO: Codable, Identifiable {
    let sourceId: Int
    let sourceType: String?
    let stageCode: String?
    let subjectId: Int?
    let subjectName: String?
    let sourceName: String
    let examYear: Int?
    let organization: String?
    let editionOrRegion: String?
    let authorityLevel: Int?
    let referenceUrl: String?
    let description: String?
    let visibility: String?
    let status: String?
    let questionCount: Int?
    let createTime: String?
    let updateTime: String?

    var id: Int { sourceId }
}

struct QuestionUserStatVO: Codable {
    let attemptCount: Int?
    let correctCount: Int?
    let wrongCount: Int?
    let lastIsCorrect: Int?
    let lastUserAnswer: String?
    let lastMistakeReason: String?
    let favorited: Int?
    let personalNote: String?
    let lastAttemptAt: String?
}

struct QuestionCardLinkVO: Codable, Identifiable {
    let relId: Int?
    let questionId: Int?
    let questionStem: String?
    let cardId: Int?
    let cardFront: String?
    let cardBack: String?
    let cardType: String?
    let subjectId: Int?
    let subjectName: String?
    let cardDifficulty: Int?
    let relationRole: String?
    let optionKey: String?
    let weight: Double?
    let relationNote: String?
    let linkSource: String?
    let auditStatus: String?
    let sortOrder: Int?
    let userMasteryStatus: Int?
    let createTime: String?

    var id: Int { relId ?? (cardId ?? (questionId ?? 0)) }
}

struct QuestionVO: Codable, Identifiable {
    let questionId: Int
    let subjectId: Int?
    let subjectName: String?
    let chapterId: Int?
    let stageCode: String?
    let questionType: String?
    let sourceId: Int?
    let sourceName: String?
    let sourceType: String?
    let sourceYear: Int?
    let sourceDetail: String?
    let originalQuestionNo: String?
    let sourceUrl: String?
    let organization: String?
    let editionOrRegion: String?
    let authorityLevel: Int?
    let materialId: Int?
    let materialTitle: String?
    let materialType: String?
    let materialContent: String?
    let parentQuestionId: Int?
    let variationType: String?
    let stem: String
    let options: [QuestionOptionVO]?
    let optionsJson: String?
    let answer: String?
    let analysis: String?
    let scoringRubricJson: String?
    let difficultyLevel: Int?
    let examFrequency: Int?
    let attemptCount: Int?
    let correctCount: Int?
    let accuracyRate: Double?
    let scope: String?
    let auditStatus: String?
    let status: String?
    let cardLinks: [QuestionCardLinkVO]?
    let userStat: QuestionUserStatVO?
    let createTime: String?
    let updateTime: String?

    var id: Int { questionId }
}

struct QuestionAttemptResultVO: Codable {
    let attemptId: Int?
    let questionId: Int?
    let isCorrect: Int?
    let autoGraded: Bool?
    let userAnswer: String?
    let correctAnswer: String?
    let analysis: String?
    let mistakeReasonTag: String?
    let fakeMasteryWarning: Bool?
    let fakeMasteryCardIds: [Int]?
    let fakeMasteryCardTitles: [String]?
    let linkedCards: [QuestionCardLinkVO]?
    let matchedDistractorCards: [QuestionCardLinkVO]?
    let prerequisiteCards: [QuestionCardLinkVO]?
    let autoDemotedCardIds: [Int]?
    let reinforcedCardTitles: [String]?
    let expAwarded: Int?
    let userStat: QuestionUserStatVO?
}

struct QuestionBankStatsVO: Codable {
    let totalQuestions: Int?
    let totalSources: Int?
    let linkedQuestions: Int?
    let unlinkedQuestions: Int?
    let pendingRelCount: Int?
    let realExamQuestions: Int?
    let userAttemptedCount: Int?
    let userWrongCount: Int?
    let userFavoritedCount: Int?
}

struct QuestionTodaySummaryVO: Codable {
    let todayAttemptCount: Int?
    let todayCorrectCount: Int?
    let totalWrongCount: Int?
    let totalFavoritedCount: Int?
    let totalAttemptedQuestions: Int?
    let todayAccuracyRate: Int?
}

struct CardQuestionSummaryVO: Codable {
    let cardId: Int?
    let totalCount: Int?
    let realExamCount: Int?
    let examYears: [Int]?
    let attemptedCount: Int?
    let wrongCount: Int?
    let questions: [QuestionVO]?
}

struct ChapterQuestionSummaryVO: Codable {
    let chapterId: Int
    let totalCount: Int?
    let realExamCount: Int?
    let attemptedCount: Int?
    let correctCount: Int?
    let wrongCount: Int?
    let accuracyRate: Int?
}

struct CardExamMetaVO: Codable {
    let cardId: Int?
    let totalCount: Int?
    let realExamCount: Int?
    let latestExamYear: Int?
    let examYears: [Int]?
}

struct QuestionMistakeStatsVO: Codable {
    let totalWrong: Int?
    let byReason: [MistakeBucketVO]?
    let bySubject: [MistakeBucketVO]?

    struct MistakeBucketVO: Codable, Identifiable {
        let key: String?
        let label: String?
        let count: Int?

        var id: String { key ?? (label ?? UUID().uuidString) }
    }
}

struct CardQuestionNoteVO: Codable, Identifiable {
    let questionId: Int?
    let stemSummary: String?
    let sourceBadge: String?
    let lastIsCorrect: Int?
    let lastMistakeReason: String?
    let personalNote: String?

    var id: Int { questionId ?? 0 }
}

struct GeneratedCardDraftVO: Codable {
    let cardId: Int?
    let frontContent: String?
    let backContent: String?
    let subjectId: Int?
    let chapterId: Int?
}
