import Foundation

/// v2.7 三端齐平 API Service（覆盖 v1.9 - v2.3 契约）
///  inheritance 自 BaseApiService，环境切换沿用 EnvConfig.config（保留 #if DEBUG 逻辑）。
///  身份由后端 SecurityUtils 从 token 解析，客户端仅透传 Bearer token。
///  所有 JSON 字段名与后端 VO/DTO 严格逐字一致。
final class V2ApiService: BaseApiService {
    static let shared = V2ApiService()

    // MARK: - v1.9 FSRS-4.5 记忆算法

    /// GET /learning/fsrs/preview/{cardId}
    func fsrsPreview(cardId: Int, token: String) async throws -> V2FsrsCardPreviewVO {
        let request = try buildRequest(path: "/learning/fsrs/preview/\(cardId)", method: "GET", body: nil, token: token)
        return try await sendData(request, error: "预览 FSRS 间隔失败")
    }

    /// GET /learning/fsrs/retention-forecast?days=&simulateRetention=
    func fsrsForecast(days: Int = 14, simulateRetention: Double? = nil, token: String) async throws -> V2FsrsForecastVO {
        var items = [URLQueryItem(name: "days", value: String(days))]
        if let simulateRetention = simulateRetention {
            items.append(URLQueryItem(name: "simulateRetention", value: String(simulateRetention)))
        }
        let request = try buildRequest(path: "/learning/fsrs/retention-forecast", queryItems: items, method: "GET", body: nil, token: token)
        return try await sendData(request, error: "预测复习负荷失败")
    }

    /// POST /learning/fsrs/migrate
    func fsrsMigrate(schedulerAlgorithm: String? = nil, desiredRetention: Double? = nil, token: String) async throws -> V2FsrsMigrateResultVO {
        var body: [String: Any] = [:]
        if let schedulerAlgorithm = schedulerAlgorithm { body["schedulerAlgorithm"] = schedulerAlgorithm }
        if let desiredRetention = desiredRetention { body["desiredRetention"] = desiredRetention }
        let request = try buildRequest(path: "/learning/fsrs/migrate", method: "POST", body: body.isEmpty ? nil : body, token: token)
        return try await sendData(request, error: "迁移 FSRS 失败")
    }

    /// GET /learning/fsrs/settings
    func fsrsSettings(token: String) async throws -> V2FsrsSettingsVO {
        let request = try buildRequest(path: "/learning/fsrs/settings", method: "GET", body: nil, token: token)
        return try await sendData(request, error: "获取记忆算法设置失败")
    }

    /// PUT /learning/fsrs/settings
    func fsrsUpdateSettings(schedulerAlgorithm: String? = nil, desiredRetention: Double? = nil, token: String) async throws -> V2FsrsSettingsVO {
        var body: [String: Any] = [:]
        if let schedulerAlgorithm = schedulerAlgorithm { body["schedulerAlgorithm"] = schedulerAlgorithm }
        if let desiredRetention = desiredRetention { body["desiredRetention"] = desiredRetention }
        let request = try buildRequest(path: "/learning/fsrs/settings", method: "PUT", body: body, token: token)
        return try await sendData(request, error: "更新记忆算法设置失败")
    }

    /// POST /learning/fsrs/calibrate
    func fsrsCalibrate(token: String) async throws -> V2FsrsCalibrateResultVO {
        let request = try buildRequest(path: "/learning/fsrs/calibrate", method: "POST", body: nil, token: token)
        return try await sendData(request, error: "校准 FSRS 失败")
    }

    // MARK: - v1.9 自适应备考路线图

    /// GET /learning/roadmap/today
    func roadmapToday(token: String) async throws -> V2RoadmapTodayVO {
        let request = try buildRequest(path: "/learning/roadmap/today", method: "GET", body: nil, token: token)
        return try await sendData(request, error: "获取今日备考清单失败")
    }

    /// GET /learning/roadmap/active
    func roadmapActive(token: String) async throws -> V2RoadmapDetailVO {
        let request = try buildRequest(path: "/learning/roadmap/active", method: "GET", body: nil, token: token)
        return try await sendData(request, error: "获取当前路线图失败")
    }

    /// POST /learning/roadmap
    func roadmapCreate(dto: [String: Any], token: String) async throws -> V2RoadmapDetailVO {
        let request = try buildRequest(path: "/learning/roadmap", method: "POST", body: dto, token: token)
        return try await sendData(request, error: "创建路线图失败")
    }

    /// POST /learning/roadmap/replan
    func roadmapReplan(dto: [String: Any]? = nil, token: String) async throws -> V2RoadmapDetailVO {
        let request = try buildRequest(path: "/learning/roadmap/replan", method: "POST", body: dto, token: token)
        return try await sendData(request, error: "重排路线图失败")
    }

    /// DELETE /learning/roadmap/{roadmapId}
    func roadmapDelete(roadmapId: Int, token: String) async throws {
        let request = try buildRequest(path: "/learning/roadmap/\(roadmapId)", method: "DELETE", body: nil, token: token)
        let response: APIResponse<EmptyPayload> = try await send(request)
        if response.code != 200 { throw APIError.serverError(response.message ?? "删除路线图失败") }
    }

    // MARK: - v2.0 真题模考

    /// GET /learning/exam/papers?subjectId=
    func examPapers(subjectId: Int? = nil, token: String) async throws -> [V2ExamPaperVO] {
        var items: [URLQueryItem] = []
        if let subjectId = subjectId { items.append(URLQueryItem(name: "subjectId", value: String(subjectId))) }
        let request = try buildRequest(path: "/learning/exam/papers", queryItems: items, method: "GET", body: nil, token: token)
        return try await sendData(request, error: "获取试卷列表失败")
    }

    /// POST /learning/exam/attempts/start
    func examStart(paperId: Int, token: String) async throws -> V2ExamStartVO {
        let request = try buildRequest(path: "/learning/exam/attempts/start", method: "POST", body: ["paperId": paperId], token: token)
        return try await sendData(request, error: "开始模考失败")
    }

    /// POST /learning/exam/attempts/{attemptId}/save
    func examSaveAnswer(attemptId: Int, questionId: Int, userAnswer: String, spentSeconds: Int? = nil, token: String) async throws {
        var body: [String: Any] = ["questionId": questionId, "userAnswer": userAnswer]
        if let spentSeconds = spentSeconds { body["spentSeconds"] = spentSeconds }
        let request = try buildRequest(path: "/learning/exam/attempts/\(attemptId)/save", method: "POST", body: body, token: token)
        let response: APIResponse<EmptyPayload> = try await send(request)
        if response.code != 200 { throw APIError.serverError(response.message ?? "暂存答案失败") }
    }

    /// POST /learning/exam/attempts/{attemptId}/submit
    func examSubmit(attemptId: Int, token: String) async throws -> V2ExamReportVO {
        let request = try buildRequest(path: "/learning/exam/attempts/\(attemptId)/submit", method: "POST", body: nil, token: token)
        return try await sendData(request, error: "交卷判分失败")
    }

    /// POST /learning/exam/attempts/{attemptId}/to-cards
    func examConvertWrongToCards(attemptId: Int, questionIds: [Int]? = nil, syncToScheduler: Bool = true, token: String) async throws -> [String: Any] {
        var body: [String: Any] = ["syncToScheduler": syncToScheduler]
        if let questionIds = questionIds { body["questionIds"] = questionIds }
        let request = try buildRequest(path: "/learning/exam/attempts/\(attemptId)/to-cards", method: "POST", body: body, token: token)
        return try await sendJSON(request, error: "错题转卡失败")
    }

    /// POST /learning/exam/attempts/{attemptId}/grade-essay
    func examGradeEssays(attemptId: Int, token: String) async throws -> [String: Any] {
        let request = try buildRequest(path: "/learning/exam/attempts/\(attemptId)/grade-essay", method: "POST", body: nil, token: token)
        return try await sendJSON(request, error: "简答批改失败")
    }

    /// GET /learning/exam/history
    func examHistory(token: String) async throws -> [V2ExamAttemptSummaryVO] {
        let request = try buildRequest(path: "/learning/exam/history", method: "GET", body: nil, token: token)
        return try await sendData(request, error: "获取模考历史失败")
    }

    // MARK: - v3.6 + v3.7 模考断点续考与放弃

    /// GET /learning/exam/attempts/in-progress
    func listInProgressAttempts(token: String) async throws -> [V2ExamAttemptSummaryVO] {
        let request = try buildRequest(path: "/learning/exam/attempts/in-progress", method: "GET", body: nil, token: token)
        return try await sendArray(request, error: "获取未完成模考失败")
    }

    /// GET /learning/exam/attempts/{attemptId}
    func resumeExamAttempt(attemptId: Int, token: String) async throws -> V2ExamStartVO {
        let request = try buildRequest(path: "/learning/exam/attempts/\(attemptId)", method: "GET", body: nil, token: token)
        return try await sendData(request, error: "恢复模考失败")
    }

    /// DELETE /learning/exam/attempts/{attemptId}
    func discardExamAttempt(attemptId: Int, token: String) async throws {
        let request = try buildRequest(path: "/learning/exam/attempts/\(attemptId)", method: "DELETE", body: nil, token: token)
        let response: APIResponse<EmptyPayload> = try await send(request)
        if response.code != 200 { throw APIError.serverError(response.message ?? "放弃模考失败") }
    }

    // MARK: - v3.8 + v3.9 错题本批量操作、导出、收藏备注与错题打包卡组

    /// POST /learning/wrong-book/batch-dismiss
    func batchDismissWrongCards(cardIds: [Int], token: String) async throws -> Int {
        let request = try buildRequest(path: "/learning/wrong-book/batch-dismiss", method: "POST", body: ["cardIds": cardIds], token: token)
        return try await sendData(request, error: "批量移出错题失败")
    }

    /// GET /learning/wrong-book/export
    func exportWrongBook(subjectId: Int? = nil, token: String) async throws -> [String: Any] {
        var items: [URLQueryItem]? = nil
        if let subjectId = subjectId { items = [URLQueryItem(name: "subjectId", value: String(subjectId))] }
        let request = try buildRequest(path: "/learning/wrong-book/export", queryItems: items, method: "GET", body: nil, token: token)
        return try await sendJSON(request, error: "导出错题本失败")
    }

    /// PUT /learning/favorite/{cardId}/remark
    func updateFavoriteRemark(cardId: Int, remark: String, token: String) async throws {
        let request = try buildRequest(path: "/learning/favorite/\(cardId)/remark", method: "PUT", body: ["remark": remark], token: token)
        let response: APIResponse<EmptyPayload> = try await send(request)
        if response.code != 200 { throw APIError.serverError(response.message ?? "更新收藏备注失败") }
    }

    /// POST /learning/deck/from-wrong-book
    func createDeckFromWrongBook(subjectId: Int? = nil, deckName: String? = nil, limit: Int? = nil, token: String) async throws -> [String: Any] {
        var body: [String: Any] = [:]
        if let subjectId = subjectId { body["subjectId"] = subjectId }
        if let deckName = deckName { body["deckName"] = deckName }
        if let limit = limit { body["limit"] = limit }
        let request = try buildRequest(path: "/learning/deck/from-wrong-book", method: "POST", body: body, token: token)
        return try await sendJSON(request, error: "错题打包卡组失败")
    }

    /// POST /learning/deck/from-favorites (v4.0)
    func createDeckFromFavorites(subjectId: Int? = nil, deckName: String? = nil, limit: Int? = nil, token: String) async throws -> [String: Any] {
        var body: [String: Any] = [:]
        if let subjectId = subjectId { body["subjectId"] = subjectId }
        if let deckName = deckName { body["deckName"] = deckName }
        if let limit = limit { body["limit"] = limit }
        let request = try buildRequest(path: "/learning/deck/from-favorites", method: "POST", body: body, token: token)
        return try await sendJSON(request, error: "收藏打包卡组失败")
    }

    /// GET /learning/favorite/export (v4.1)
    func exportFavorites(subjectId: Int? = nil, token: String) async throws -> [String: Any] {
        var items: [URLQueryItem]? = nil
        if let subjectId = subjectId { items = [URLQueryItem(name: "subjectId", value: String(subjectId))] }
        let request = try buildRequest(path: "/learning/favorite/export", queryItems: items, method: "GET", body: nil, token: token)
        return try await sendJSON(request, error: "导出收藏夹失败")
    }

    /// POST /learning/deck/{targetDeckId}/merge-from/{sourceDeckId} (v4.5)
    func mergeDecks(targetDeckId: Int, sourceDeckId: Int, token: String) async throws -> [String: Any] {
        let request = try buildRequest(path: "/learning/deck/\(targetDeckId)/merge-from/\(sourceDeckId)", method: "POST", body: nil, token: token)
        return try await sendJSON(request, error: "合并卡组失败")
    }

    /// POST /learning/deck/{deckId}/prune-mastered (v4.6)
    func pruneMasteredFromDeck(deckId: Int, token: String) async throws -> [String: Any] {
        let request = try buildRequest(path: "/learning/deck/\(deckId)/prune-mastered", method: "POST", body: nil, token: token)
        return try await sendJSON(request, error: "移出已掌握卡片失败")
    }

    /// POST /learning/deck/from-exam/{attemptId} (v4.7)
    func createDeckFromExamAttempt(attemptId: Int, token: String) async throws -> [String: Any] {
        let request = try buildRequest(path: "/learning/deck/from-exam/\(attemptId)", method: "POST", body: nil, token: token)
        return try await sendJSON(request, error: "模考错题打包卡组失败")
    }

    /// POST /learning/deck/parse-preview (v5.0)
    func previewDeckImport(content: String, format: String = "AUTO", token: String) async throws -> [String: Any] {
        let request = try buildRequest(path: "/learning/deck/parse-preview", method: "POST", body: ["content": content, "format": format], token: token)
        return try await sendJSON(request, error: "卡组文本导入预演失败")
    }

    /// POST /learning/deck/{deckId}/import-text (v5.1)
    func importDeckText(deckId: Int64, content: String, format: String = "AUTO", skipDuplicates: Bool = true, token: String) async throws -> [String: Any] {
        let body: [String: Any] = ["content": content, "format": format, "skipDuplicates": skipDuplicates]
        let request = try buildRequest(path: "/learning/deck/\(deckId)/import-text", method: "POST", body: body, token: token)
        return try await sendJSON(request, error: "卡组文本一键入库失败")
    }

    // MARK: - v5.3 全端契约对齐

    /// GET /learning/deck/{deckId}/export (v5.3)
    func exportDeck(deckId: Int64, format: String = "MARKDOWN", token: String) async throws -> [String: Any] {
        let items = [URLQueryItem(name: "format", value: format)]
        let request = try buildRequest(path: "/learning/deck/\(deckId)/export", queryItems: items, method: "GET", body: nil, token: token)
        return try await sendJSON(request, error: "导出卡组失败")
    }

    /// GET /learning/backup/export (v5.3)
    func exportMemoryBackup(token: String) async throws -> [String: Any] {
        let request = try buildRequest(path: "/learning/backup/export", method: "GET", body: nil, token: token)
        return try await sendJSON(request, error: "导出学习备份失败")
    }

    /// POST /learning/backup/restore (v5.3)
    func restoreMemoryBackup(payload: [String: Any], token: String) async throws -> [String: Any] {
        let request = try buildRequest(path: "/learning/backup/restore", method: "POST", body: payload, token: token)
        return try await sendJSON(request, error: "恢复学习备份失败")
    }

    /// GET /learning/smart-review/queue (v5.3)
    func smartReviewQueue(token: String) async throws -> [String: Any] {
        let request = try buildRequest(path: "/learning/smart-review/queue", method: "GET", body: nil, token: token)
        return try await sendJSON(request, error: "获取智能复习队列失败")
    }

    /// GET /learning/smart-review/profile (v5.3)
    func smartReviewProfile(token: String) async throws -> [String: Any] {
        let request = try buildRequest(path: "/learning/smart-review/profile", method: "GET", body: nil, token: token)
        return try await sendJSON(request, error: "获取学习画像失败")
    }

    /// POST /learning/smart-review/rebalance (v5.3)
    func smartReviewRebalance(spreadDays: Int = 5, token: String) async throws -> [String: Any] {
        let request = try buildRequest(path: "/learning/smart-review/rebalance", method: "POST", body: ["spreadDays": spreadDays], token: token)
        return try await sendJSON(request, error: "复习负荷重排失败")
    }

    /// GET /learning/sync/pack (v5.3)
    func pullOfflineSyncPack(subjectId: Int? = nil, deckId: Int? = nil, updatedAfter: String? = nil, token: String) async throws -> [String: Any] {
        var items: [URLQueryItem] = []
        if let subjectId = subjectId { items.append(URLQueryItem(name: "subjectId", value: String(subjectId))) }
        if let deckId = deckId { items.append(URLQueryItem(name: "deckId", value: String(deckId))) }
        if let updatedAfter = updatedAfter { items.append(URLQueryItem(name: "updatedAfter", value: updatedAfter)) }
        let request = try buildRequest(path: "/learning/sync/pack", queryItems: items, method: "GET", body: nil, token: token)
        return try await sendJSON(request, error: "拉取离线卡片包失败")
    }

    // MARK: - v2.0 知识图谱与语义检索

    /// GET /content/graph/card/{cardId}
    func graphCard(cardId: Int, depth: Int = 2, maxNodes: Int = 30, token: String) async throws -> V2KnowledgeGraphVO {
        let items = [URLQueryItem(name: "depth", value: String(depth)), URLQueryItem(name: "maxNodes", value: String(maxNodes))]
        let request = try buildRequest(path: "/content/graph/card/\(cardId)", queryItems: items, method: "GET", body: nil, token: token)
        return try await sendData(request, error: "获取卡片知识图谱失败")
    }

    /// GET /content/graph/subject/{subjectId}
    func graphSubject(subjectId: Int, chapterId: Int? = nil, edgeType: String? = nil, maxNodes: Int = 50, token: String) async throws -> V2KnowledgeGraphVO {
        var items = [URLQueryItem(name: "maxNodes", value: String(maxNodes))]
        if let chapterId = chapterId { items.append(URLQueryItem(name: "chapterId", value: String(chapterId))) }
        if let edgeType = edgeType { items.append(URLQueryItem(name: "edgeType", value: edgeType)) }
        let request = try buildRequest(path: "/content/graph/subject/\(subjectId)", queryItems: items, method: "GET", body: nil, token: token)
        return try await sendData(request, error: "获取科目知识图谱失败")
    }

    /// GET /content/graph/similar/{cardId}
    func graphSimilar(cardId: Int, topK: Int = 5, token: String) async throws -> [V2SimilarCardVO] {
        let request = try buildRequest(path: "/content/graph/similar/\(cardId)", queryItems: [URLQueryItem(name: "topK", value: String(topK))], method: "GET", body: nil, token: token)
        return try await sendData(request, error: "获取相似卡片失败")
    }

    /// GET /content/graph/suggest-edges/{subjectId}
    func graphSuggestEdges(subjectId: Int, minSimilarity: Double = 0.35, limit: Int = 20, token: String) async throws -> [[String: Any]] {
        let items = [URLQueryItem(name: "minSimilarity", value: String(minSimilarity)), URLQueryItem(name: "limit", value: String(limit))]
        let request = try buildRequest(path: "/content/graph/suggest-edges/\(subjectId)", queryItems: items, method: "GET", body: nil, token: token)
        return try await sendJSONArray(request, error: "推荐知识边失败")
    }

    /// POST /content/graph/edges
    func graphAddEdge(dto: [String: Any], token: String) async throws -> V2GraphEdgeVO {
        let request = try buildRequest(path: "/content/graph/edges", method: "POST", body: dto, token: token)
        return try await sendData(request, error: "新增知识边失败")
    }

    /// DELETE /content/graph/edges/{edgeId}
    func graphDeleteEdge(edgeId: Int, token: String) async throws {
        let request = try buildRequest(path: "/content/graph/edges/\(edgeId)", method: "DELETE", body: nil, token: token)
        let response: APIResponse<EmptyPayload> = try await send(request)
        if response.code != 200 { throw APIError.serverError(response.message ?? "删除知识边失败") }
    }

    /// POST /content/graph/embeddings/rebuild?subjectId=
    func graphRebuildEmbeddings(subjectId: Int? = nil, token: String) async throws -> [String: Any] {
        var items: [URLQueryItem] = []
        if let subjectId = subjectId { items.append(URLQueryItem(name: "subjectId", value: String(subjectId))) }
        let request = try buildRequest(path: "/content/graph/embeddings/rebuild", queryItems: items, method: "POST", body: nil, token: token)
        return try await sendJSON(request, error: "重建语义向量失败")
    }

    // MARK: - v2.1 卡组广场与研友自习室

    /// GET /learning/plaza/decks
    func plazaDecks(subjectId: Int? = nil, keyword: String? = nil, sortBy: String = "hot", token: String) async throws -> [V2PlazaDeckVO] {
        var items = [URLQueryItem(name: "sortBy", value: sortBy)]
        if let subjectId = subjectId { items.append(URLQueryItem(name: "subjectId", value: String(subjectId))) }
        if let keyword = keyword { items.append(URLQueryItem(name: "keyword", value: keyword)) }
        let request = try buildRequest(path: "/learning/plaza/decks", queryItems: items, method: "GET", body: nil, token: token)
        return try await sendData(request, error: "获取卡组广场失败")
    }

    /// POST /learning/plaza/decks/{deckId}/subscribe
    func plazaToggleSubscribe(deckId: Int, token: String) async throws -> [String: Any] {
        let request = try buildRequest(path: "/learning/plaza/decks/\(deckId)/subscribe", method: "POST", body: nil, token: token)
        return try await sendJSON(request, error: "订阅卡组失败")
    }

    /// POST /learning/plaza/decks/{deckId}/rate
    func plazaRateDeck(deckId: Int, rating: Int, token: String) async throws -> V2PlazaDeckVO {
        let request = try buildRequest(path: "/learning/plaza/decks/\(deckId)/rate", method: "POST", body: ["rating": rating], token: token)
        return try await sendData(request, error: "卡组评分失败")
    }

    /// POST /learning/plaza/decks/{deckId}/sync
    func plazaSyncDeck(deckId: Int, token: String) async throws -> [String: Any] {
        let request = try buildRequest(path: "/learning/plaza/decks/\(deckId)/sync", method: "POST", body: nil, token: token)
        return try await sendJSON(request, error: "同步卡组失败")
    }

    /// GET /learning/plaza/subscriptions
    func plazaSubscriptions(token: String) async throws -> [V2PlazaDeckVO] {
        let request = try buildRequest(path: "/learning/plaza/subscriptions", method: "GET", body: nil, token: token)
        return try await sendData(request, error: "获取订阅列表失败")
    }

    /// GET /community/groups
    func groupList(subjectId: Int? = nil, mineOnly: Bool = false, token: String) async throws -> [V2StudyGroupVO] {
        var items = [URLQueryItem(name: "mineOnly", value: mineOnly ? "true" : "false")]
        if let subjectId = subjectId { items.append(URLQueryItem(name: "subjectId", value: String(subjectId))) }
        let request = try buildRequest(path: "/community/groups", queryItems: items, method: "GET", body: nil, token: token)
        return try await sendData(request, error: "获取自习室列表失败")
    }

    /// POST /community/groups
    func groupCreate(dto: [String: Any], token: String) async throws -> V2StudyGroupVO {
        let request = try buildRequest(path: "/community/groups", method: "POST", body: dto, token: token)
        return try await sendData(request, error: "创建自习室失败")
    }

    /// POST /community/groups/join
    func groupJoin(groupId: Int? = nil, inviteCode: String? = nil, token: String) async throws -> V2StudyGroupVO {
        var body: [String: Any] = [:]
        if let groupId = groupId { body["groupId"] = groupId }
        if let inviteCode = inviteCode { body["inviteCode"] = inviteCode }
        let request = try buildRequest(path: "/community/groups/join", method: "POST", body: body, token: token)
        return try await sendData(request, error: "加入自习室失败")
    }

    /// POST /community/groups/{groupId}/leave
    func groupLeave(groupId: Int, token: String) async throws {
        let request = try buildRequest(path: "/community/groups/\(groupId)/leave", method: "POST", body: nil, token: token)
        let response: APIResponse<EmptyPayload> = try await send(request)
        if response.code != 200 { throw APIError.serverError(response.message ?? "退出自习室失败") }
    }

    /// POST /community/groups/{groupId}/checkin
    func groupCheckin(groupId: Int, studiedCards: Int? = nil, note: String? = nil, token: String) async throws -> [String: Any] {
        var body: [String: Any] = [:]
        if let studiedCards = studiedCards { body["studiedCards"] = studiedCards }
        if let note = note { body["note"] = note }
        let request = try buildRequest(path: "/community/groups/\(groupId)/checkin", method: "POST", body: body.isEmpty ? nil : body, token: token)
        return try await sendJSON(request, error: "自习室打卡失败")
    }

    /// GET /community/groups/{groupId}/ranking
    func groupRanking(groupId: Int, token: String) async throws -> V2GroupRankingVO {
        let request = try buildRequest(path: "/community/groups/\(groupId)/ranking", method: "GET", body: nil, token: token)
        return try await sendData(request, error: "获取自习室排行失败")
    }

    // MARK: - v2.2 语音听背

    /// GET /learning/audio-playlist
    func audioPlaylist(subjectId: Int? = nil, chapterId: Int? = nil, limit: Int = 20, token: String) async throws -> [V2AudioPlaylistItemVO] {
        var items = [URLQueryItem(name: "limit", value: String(limit))]
        if let subjectId = subjectId { items.append(URLQueryItem(name: "subjectId", value: String(subjectId))) }
        if let chapterId = chapterId { items.append(URLQueryItem(name: "chapterId", value: String(chapterId))) }
        let request = try buildRequest(path: "/learning/audio-playlist", queryItems: items, method: "GET", body: nil, token: token)
        return try await sendData(request, error: "获取听背播放队列失败")
    }

    // MARK: - v2.3 考前高危预测

    /// GET /learning/sprint/risk-report
    func sprintRiskReport(subjectId: Int? = nil, topK: Int = 20, token: String) async throws -> V2SprintRiskReportVO {
        var items = [URLQueryItem(name: "topK", value: String(topK))]
        if let subjectId = subjectId { items.append(URLQueryItem(name: "subjectId", value: String(subjectId))) }
        let request = try buildRequest(path: "/learning/sprint/risk-report", queryItems: items, method: "GET", body: nil, token: token)
        return try await sendData(request, error: "获取考前风险报告失败")
    }

    /// GET /learning/sprint/cheat-sheet
    func sprintCheatSheet(subjectId: Int? = nil, topK: Int = 30, token: String) async throws -> String {
        var items = [URLQueryItem(name: "topK", value: String(topK))]
        if let subjectId = subjectId { items.append(URLQueryItem(name: "subjectId", value: String(subjectId))) }
        let request = try buildRequest(path: "/learning/sprint/cheat-sheet", queryItems: items, method: "GET", body: nil, token: token)
        return try await sendData(request, error: "导出速查讲义失败")
    }

    // MARK: - Private helpers

    private struct EmptyPayload: Codable {}

    private func buildRequest(path: String, queryItems: [URLQueryItem] = [], method: String, body: Any?, token: String) throws -> URLRequest {
        let url = URL(string: config.getApiUrl(path: path))!
        var finalURL = url
        if !queryItems.isEmpty {
            var components = URLComponents(url: url, resolvingAgainstBaseURL: false)!
            components.queryItems = queryItems
            finalURL = components.url!
        }
        var request = URLRequest(url: finalURL)
        request.httpMethod = method
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        request.timeoutInterval = 60
        if !token.isEmpty {
            request.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization")
        }
        if let body = body {
            request.httpBody = try JSONSerialization.data(withJSONObject: body)
        }
        return request
    }

    private func send<T: Decodable>(_ request: URLRequest) async throws -> APIResponse<T> {
        let (data, _) = try await session.data(for: request)
        return try JSONDecoder().decode(APIResponse<T>.self, from: data)
    }

    private func sendData<T: Decodable>(_ request: URLRequest, error message: String) async throws -> T {
        let response: APIResponse<T> = try await send(request)
        if response.code == 200, let data = response.data { return data }
        throw APIError.serverError(response.message ?? message)
    }

    /// 后端返回 Map<String, Object> 动态对象时使用 JSONSerialization 解析
    private func sendJSON(_ request: URLRequest, error message: String) async throws -> [String: Any] {
        let (data, _) = try await session.data(for: request)
        guard let obj = try JSONSerialization.jsonObject(with: data) as? [String: Any],
              let code = obj["code"] as? Int else {
            throw APIError.decodingError
        }
        if code == 200, let payload = obj["data"] as? [String: Any] { return payload }
        throw APIError.serverError(obj["message"] as? String ?? message)
    }

    /// 后端返回 List<VO> 强类型数组时使用
    private func sendArray<T: Decodable>(_ request: URLRequest, error message: String) async throws -> [T] {
        let response: APIResponse<[T]> = try await send(request)
        if response.code == 200, let data = response.data { return data }
        throw APIError.serverError(response.message ?? message)
    }

    /// 后端返回 List<Map<String, Object>> 动态数组时使用
    private func sendJSONArray(_ request: URLRequest, error message: String) async throws -> [[String: Any]] {
        let (data, _) = try await session.data(for: request)
        guard let obj = try JSONSerialization.jsonObject(with: data) as? [String: Any],
              let code = obj["code"] as? Int else {
            throw APIError.decodingError
        }
        if code == 200, let payload = obj["data"] as? [[String: Any]] { return payload }
        throw APIError.serverError(obj["message"] as? String ?? message)
    }

    // MARK: - v2.9 专注番茄钟、备考就绪度与阶段战报

    /// POST /learning/focus/start
    func focusStart(subjectId: Int? = nil, chapterId: Int? = nil, groupId: Int? = nil,
                    mode: String? = nil, plannedMinutes: Int? = nil,
                    token: String) async throws -> V2FocusSessionVO {
        var body: [String: Any] = [:]
        if let subjectId = subjectId { body["subjectId"] = subjectId }
        if let chapterId = chapterId { body["chapterId"] = chapterId }
        if let groupId = groupId { body["groupId"] = groupId }
        if let mode = mode { body["mode"] = mode }
        if let plannedMinutes = plannedMinutes { body["plannedMinutes"] = plannedMinutes }
        let request = try buildRequest(path: "/learning/focus/start", method: "POST", body: body.isEmpty ? nil : body, token: token)
        return try await sendData(request, error: "开始专注失败")
    }

    /// POST /learning/focus/{sessionId}/finish
    func focusFinish(sessionId: Int, actualMinutes: Int, completedCards: Int? = nil,
                     aborted: Bool? = nil, token: String) async throws -> V2FocusFinishResultVO {
        var body: [String: Any] = ["actualMinutes": actualMinutes]
        if let completedCards = completedCards { body["completedCards"] = completedCards }
        if let aborted = aborted { body["aborted"] = aborted }
        let request = try buildRequest(path: "/learning/focus/\(sessionId)/finish", method: "POST", body: body, token: token)
        return try await sendData(request, error: "结算专注失败")
    }

    /// GET /learning/focus/summary
    func focusSummary(token: String) async throws -> V2FocusSummaryVO {
        let request = try buildRequest(path: "/learning/focus/summary", method: "GET", body: nil, token: token)
        return try await sendData(request, error: "获取专注统计失败")
    }

    /// GET /learning/readiness
    func readiness(token: String) async throws -> V2ReadinessResultVO {
        let request = try buildRequest(path: "/learning/readiness", method: "GET", body: nil, token: token)
        return try await sendData(request, error: "获取备考就绪度失败")
    }

    /// GET /learning/report/milestone-card?range=
    func milestoneCard(range: String = "30d", token: String) async throws -> V2MilestoneCardVO {
        let items = [URLQueryItem(name: "range", value: range)]
        let request = try buildRequest(path: "/learning/report/milestone-card", queryItems: items, method: "GET", body: nil, token: token)
        return try await sendData(request, error: "获取阶段战报失败")
    }

    // MARK: - v3.0 多轮 AI 私教与实时自习室伴学

    /// GET /ai/tutor/sessions
    func tutorSessions(token: String) async throws -> [V3TutorSessionVO] {
        let request = try buildRequest(path: "/ai/tutor/sessions", method: "GET", body: nil, token: token)
        return try await sendArray(request, error: "获取私教会话失败")
    }

    /// POST /ai/tutor/sessions
    func tutorCreateSession(cardId: Int? = nil, subjectId: Int? = nil, title: String? = nil,
                            mode: String? = nil, token: String) async throws -> V3TutorSessionVO {
        var body: [String: Any] = [:]
        if let cardId = cardId { body["cardId"] = cardId }
        if let subjectId = subjectId { body["subjectId"] = subjectId }
        if let title = title { body["title"] = title }
        if let mode = mode { body["mode"] = mode }
        let request = try buildRequest(path: "/ai/tutor/sessions", method: "POST", body: body.isEmpty ? nil : body, token: token)
        return try await sendData(request, error: "创建私教会话失败")
    }

    /// GET /ai/tutor/sessions/{sessionId}/messages
    func tutorMessages(sessionId: Int, token: String) async throws -> [V3TutorMessageVO] {
        let request = try buildRequest(path: "/ai/tutor/sessions/\(sessionId)/messages", method: "GET", body: nil, token: token)
        return try await sendArray(request, error: "获取私教消息失败")
    }

    /// POST /ai/tutor/sessions/{sessionId}/messages
    func tutorSendMessage(sessionId: Int, content: String, token: String) async throws -> V3TutorReplyVO {
        let body: [String: Any] = ["content": content]
        let request = try buildRequest(path: "/ai/tutor/sessions/\(sessionId)/messages", method: "POST", body: body, token: token)
        return try await sendData(request, error: "发送追问失败")
    }

    /// DELETE /ai/tutor/sessions/{sessionId}
    func tutorDeleteSession(sessionId: Int, token: String) async throws {
        let request = try buildRequest(path: "/ai/tutor/sessions/\(sessionId)", method: "DELETE", body: nil, token: token)
        let response: APIResponse<EmptyPayload> = try await send(request)
        if response.code != 200 { throw APIError.serverError(response.message ?? "删除私教会话失败") }
    }

    /// POST /ai/tutor/sessions/{sessionId}/summarize
    func tutorSummarizeSession(sessionId: Int, token: String) async throws -> [String: Any] {
        let request = try buildRequest(path: "/ai/tutor/sessions/\(sessionId)/summarize", method: "POST", body: nil, token: token)
        return try await sendJSON(request, error: "生成私教对话总结失败")
    }

    /// DELETE /ai/tutor/sessions/{sessionId}/summary
    func tutorClearSummary(sessionId: Int, token: String) async throws {
        let request = try buildRequest(path: "/ai/tutor/sessions/\(sessionId)/summary", method: "DELETE", body: nil, token: token)
        let response: APIResponse<EmptyPayload> = try await send(request)
        if response.code != 200 { throw APIError.serverError(response.message ?? "清空对话总结失败") }
    }

    /// PUT /ai/tutor/sessions/{sessionId}/settings
    func tutorUpdateSettings(sessionId: Int, mode: String? = nil, style: String? = nil, token: String) async throws -> [String: Any] {
        var body: [String: Any] = [:]
        if let mode = mode, !mode.isEmpty { body["mode"] = mode }
        if let style = style, !style.isEmpty { body["style"] = style }
        let request = try buildRequest(path: "/ai/tutor/sessions/\(sessionId)/settings", method: "PUT", body: body, token: token)
        return try await sendJSON(request, error: "更新私教设置失败")
    }

    /// GET /community/groups/{groupId}/presence
    func groupPresence(groupId: Int, token: String) async throws -> V3GroupPresenceVO {
        let request = try buildRequest(path: "/community/groups/\(groupId)/presence", method: "GET", body: nil, token: token)
        return try await sendData(request, error: "获取实时专注成员失败")
    }

    /// POST /community/groups/{groupId}/cheer
    func groupCheer(groupId: Int, targetUserId: Int, token: String) async throws -> V3GroupCheerVO {
        let body: [String: Any] = ["targetUserId": targetUserId]
        let request = try buildRequest(path: "/community/groups/\(groupId)/cheer", method: "POST", body: body, token: token)
        return try await sendData(request, error: "送出加油失败")
    }

    // MARK: - v3.2 + v3.3 多考期路线图、错题周报、晨报与多维筛卡

    /// GET /learning/roadmap/list
    func roadmapList(token: String) async throws -> [V3RoadmapListItemVO] {
        let request = try buildRequest(path: "/learning/roadmap/list", method: "GET", body: nil, token: token)
        return try await sendArray(request, error: "获取路线图列表失败")
    }

    /// POST /learning/roadmap/{roadmapId}/activate
    func roadmapActivate(roadmapId: Int, token: String) async throws -> V3RoadmapDetailVO {
        let request = try buildRequest(path: "/learning/roadmap/\(roadmapId)/activate", method: "POST", body: nil, token: token)
        return try await sendData(request, error: "切换活跃路线图失败")
    }

    /// GET /learning/roadmap/export-ics
    func roadmapExportIcs(token: String) async throws -> [String: Any] {
        let request = try buildRequest(path: "/learning/roadmap/export-ics", method: "GET", body: nil, token: token)
        return try await sendJSON(request, error: "导出学习日历失败")
    }

    /// GET /learning/wrong-book/weekly-digest
    func wrongWeeklyDigest(token: String) async throws -> [String: Any] {
        let request = try buildRequest(path: "/learning/wrong-book/weekly-digest", method: "GET", body: nil, token: token)
        return try await sendJSON(request, error: "获取错题周报失败")
    }

    /// GET /learning/briefing/today
    func todayBriefing(token: String) async throws -> V3DailyBriefingVO {
        let request = try buildRequest(path: "/learning/briefing/today", method: "GET", body: nil, token: token)
        return try await sendData(request, error: "获取今日备考晨报失败")
    }

    /// GET /learning/cards/smart-filter
    func smartFilterCards(subjectId: Int? = nil, chapterId: Int? = nil, minDifficulty: Int? = nil,
                          cardType: String? = nil, statusFilter: String? = nil, limit: Int? = nil,
                          token: String) async throws -> [V3SmartFilterCardVO] {
        var items = [URLQueryItem]()
        if let subjectId = subjectId { items.append(URLQueryItem(name: "subjectId", value: String(subjectId))) }
        if let chapterId = chapterId { items.append(URLQueryItem(name: "chapterId", value: String(chapterId))) }
        if let minDifficulty = minDifficulty { items.append(URLQueryItem(name: "minDifficulty", value: String(minDifficulty))) }
        if let cardType = cardType { items.append(URLQueryItem(name: "cardType", value: cardType)) }
        if let statusFilter = statusFilter { items.append(URLQueryItem(name: "statusFilter", value: statusFilter)) }
        if let limit = limit { items.append(URLQueryItem(name: "limit", value: String(limit))) }
        let request = try buildRequest(path: "/learning/cards/smart-filter", queryItems: items, method: "GET", body: nil, token: token)
        return try await sendArray(request, error: "多维筛卡失败")
    }

    // MARK: - v3.4 + v3.5 薄弱标签诊断与全局统一搜索

    /// GET /learning/stats/weak-tags
    func weakTags(subjectId: Int? = nil, limit: Int? = nil, token: String) async throws -> [V3WeakTagVO] {
        var items = [URLQueryItem]()
        if let subjectId = subjectId { items.append(URLQueryItem(name: "subjectId", value: String(subjectId))) }
        if let limit = limit { items.append(URLQueryItem(name: "limit", value: String(limit))) }
        let request = try buildRequest(path: "/learning/stats/weak-tags", queryItems: items, method: "GET", body: nil, token: token)
        return try await sendArray(request, error: "获取薄弱标签榜失败")
    }

    /// GET /learning/search
    func unifiedSearch(q: String, subjectId: Int? = nil, limit: Int? = nil, token: String) async throws -> V3UnifiedSearchVO {
        var items = [URLQueryItem]()
        items.append(URLQueryItem(name: "q", value: q))
        if let subjectId = subjectId { items.append(URLQueryItem(name: "subjectId", value: String(subjectId))) }
        if let limit = limit { items.append(URLQueryItem(name: "limit", value: String(limit))) }
        let request = try buildRequest(path: "/learning/search", queryItems: items, method: "GET", body: nil, token: token)
        return try await sendData(request, error: "全局搜索失败")
    }

    // MARK: - v6.1 全学段目录接口（向后兼容）

    /// GET /miniprogram/stages
    func learningStages() async throws -> [[String: Any]] {
        let request = try buildRequest(path: "/miniprogram/stages", method: "GET", body: nil, token: "")
        let obj = try await sendJSON(request, error: "获取学段列表失败")
        return (obj["data"] as? [[String: Any]]) ?? []
    }

    /// GET /miniprogram/majors?stageCode=...
    func majorsByStage(stageCode: String? = nil) async throws -> [[String: Any]] {
        var items: [URLQueryItem]? = nil
        if let code = stageCode, !code.isEmpty {
            items = [URLQueryItem(name: "stageCode", value: code)]
        }
        let request = try buildRequest(path: "/miniprogram/majors", queryItems: items, method: "GET", body: nil, token: "")
        let obj = try await sendJSON(request, error: "获取学习方向失败")
        return (obj["data"] as? [[String: Any]]) ?? []
    }
}

// MARK: - v1.9 - v2.3 VO 契约（字段名逐字对齐后端）

struct V2FsrsCardPreviewVO: Codable {
    let cardId: Int
    let schedulerAlgorithm: String?
    let desiredRetention: Double?
    let currentRetrievabilityPercent: Double?
    let currentStability: Double?
    let currentDifficulty: Double?
    let currentState: String?
    let options: [V2GradeOption]

    struct V2GradeOption: Codable {
        let grade: Int
        let label: String?
        let intervalDays: Int
        let nextStability: Double?
        let nextDifficulty: Double?
    }
}

struct V2FsrsForecastVO: Codable {
    let forecastDays: Int?
    let simulatedRetention: Double?
    let totalTrackedCards: Int?
    let avgDailyDue: Double?
    let dailyItems: [V2DailyForecastItem]

    struct V2DailyForecastItem: Codable {
        let date: String
        let estimatedDueCount: Int
        let expectedAvgRetentionPercent: Double?
    }
}

struct V2FsrsSettingsVO: Codable {
    let schedulerAlgorithm: String?
    let desiredRetention: Double?
    let migratedCardCount: Int?
    let totalProgressCount: Int?
}

struct V2FsrsMigrateResultVO: Codable {
    let migratedCount: Int?
    let schedulerAlgorithm: String?
    let desiredRetention: Double?
}

struct V2FsrsCalibrateResultVO: Codable {
    let calibrated: Bool
    let sampleCount: Int?
    let minRequiredSamples: Int?
    let observedRetentionPercent: Double?
    let baselineLoss: Double?
    let calibratedLoss: Double?
    let stabilityScaleFactor: Double?
    let calibratedAt: String?
    let message: String?
}

struct V2RoadmapTodayVO: Codable {
    let hasActiveRoadmap: Bool?
    let roadmapId: Int?
    let roadmapTitle: String?
    let daysToExam: Int?
    let currentWeekIndex: Int?
    let dailyNewTarget: Int?
    let todayDueReviewCount: Int?
    let paceStatus: String?
    let newCards: [V2TodayNewCardItem]

    struct V2TodayNewCardItem: Codable {
        let cardId: Int
        let subjectId: Int?
        let subjectName: String?
        let chapterId: Int?
        let chapterName: String?
        let frontContent: String?
        let cardType: String?
    }
}

struct V2RoadmapDetailVO: Codable {
    let roadmapId: Int?
    let title: String?
    let targetExamDate: String?
    let daysToExam: Int?
    let subjectIds: [Int]?
    let dailyNewCards: Int?
    let dailyMinutes: Int?
    let sprintReserveDays: Int?
    let totalTargetCards: Int?
    let totalCompletedCards: Int?
    let completionRatePercent: Double?
    let overloaded: Bool?
    let suggestedDailyNewCards: Int?
    let paceStatus: String?
    let behindCards: Int?
    let status: String?
    let lastReplannedAt: String?
    let milestones: [V2MilestoneVO]

    struct V2MilestoneVO: Codable {
        let milestoneId: Int?
        let weekIndex: Int?
        let startDate: String?
        let endDate: String?
        let subjectId: Int?
        let subjectName: String?
        let chapterId: Int?
        let chapterName: String?
        let targetCards: Int?
        let completedCards: Int?
        let status: String?
    }
}

struct V2ExamPaperVO: Codable {
    let paperId: Int
    let subjectId: Int?
    let title: String
    let examYear: Int?
    let paperType: String?
    let durationMinutes: Int?
    let totalScore: Double?
    let questionCount: Int?
    let status: String?
    let createTime: String?
    let attemptCount: Int?
    let bestScore: Double?
}

struct V2ExamQuestionVO: Codable {
    let questionId: Int
    let paperId: Int?
    let subjectId: Int?
    let chapterId: Int?
    let relatedCardId: Int?
    let questionNo: Int?
    let questionType: String?
    let stem: String?
    let optionsJson: String?
    let score: Double?
    let difficultyLevel: Int?
    let userAnswer: String?
    let answer: String?
    let analysis: String?
    let isCorrect: Int?
    let scoreAwarded: Double?
    let convertedCardId: Int?
}

struct V2ExamStartVO: Codable {
    let attemptId: Int
    let paperId: Int?
    let title: String?
    let durationMinutes: Int?
    let totalScore: Double?
    let startedAt: String?
    let remainingSeconds: Int?
    let questions: [V2ExamQuestionVO]
}

struct V2ExamReportVO: Codable {
    let attemptId: Int
    let paperId: Int?
    let title: String?
    let obtainedScore: Double?
    let totalScore: Double?
    let correctCount: Int?
    let wrongCount: Int?
    let pendingEssayCount: Int?
    let spentSeconds: Int?
    let submittedAt: String?
    let typeAccuracies: [V2TypeAccuracyItem]
    let subjectAccuracies: [V2SubjectAccuracyItem]
    let questions: [V2ExamQuestionVO]

    struct V2TypeAccuracyItem: Codable {
        let questionType: String?
        let total: Int?
        let correct: Int?
        let accuracyPercent: Double?
    }

    struct V2SubjectAccuracyItem: Codable {
        let subjectId: Int?
        let total: Int?
        let correct: Int?
        let accuracyPercent: Double?
    }
}

struct V2ExamAttemptSummaryVO: Codable {
    let attemptId: Int
    let paperId: Int?
    let paperTitle: String?
    let status: String?
    let obtainedScore: Double?
    let totalScore: Double?
    let correctCount: Int?
    let wrongCount: Int?
    let spentSeconds: Int?
    let startedAt: String?
    let submittedAt: String?
}

struct V2KnowledgeGraphVO: Codable {
    let centerCardId: Int?
    let subjectId: Int?
    let nodes: [V2GraphNodeVO]
    let edges: [V2GraphEdgeVO]

    struct V2GraphNodeVO: Codable {
        let cardId: Int?
        let subjectId: Int?
        let chapterId: Int?
        let title: String?
        let difficultyLevel: Int?
        let masteryStatus: Int?
        let depth: Int?
    }
}

struct V2GraphEdgeVO: Codable {
    let edgeId: Int?
    let sourceCardId: Int?
    let targetCardId: Int?
    let edgeType: String?
    let weight: Double?
    let reason: String?
    let sourceType: String?
}

struct V2SimilarCardVO: Codable {
    let cardId: Int
    let subjectId: Int?
    let chapterId: Int?
    let frontContent: String?
    let similarity: Double?
    let source: String?
}

struct V2PlazaDeckVO: Codable {
    let deckId: Int
    let ownerId: Int?
    let subjectId: Int?
    let deckName: String?
    let description: String?
    let coverTheme: String?
    let shareCode: String?
    let cloneCount: Int?
    let subscriberCount: Int?
    let ratingAvg: Double?
    let ratingCount: Int?
    let contentVersion: Int?
    let hotScore: Double?
    let subscribed: Bool?
    let syncedVersion: Int?
    let myRating: Int?
    let hasUpdate: Bool?
    let updateTime: String?
}

struct V2StudyGroupVO: Codable {
    let groupId: Int
    let groupName: String?
    let description: String?
    let subjectId: Int?
    let inviteCode: String?
    let ownerId: Int?
    let maxMembers: Int?
    let memberCount: Int?
    let dailyTargetCards: Int?
    let isPublic: Int?
    let joined: Bool?
    let createTime: String?
}

struct V2GroupRankingVO: Codable {
    let groupId: Int?
    let totalMembers: Int?
    let todayCheckinCount: Int?
    let todayCheckinRatePercent: Double?
    let rankings: [V2RankItem]

    struct V2RankItem: Codable {
        let rank: Int?
        let userId: Int?
        let checkinDays: Int?
        let totalCards: Int?
        let checkedInToday: Bool?
    }
}

struct V2AudioPlaylistItemVO: Codable {
    let cardId: Int
    let subjectId: Int?
    let chapterId: Int?
    let frontSpeech: String?
    let backSpeech: String?
    let pauseSeconds: Int?
}

struct V2SprintRiskReportVO: Codable {
    let totalReturned: Int?
    let highRiskCount: Int?
    let mediumRiskCount: Int?
    let items: [V2RiskCardItem]

    struct V2RiskCardItem: Codable {
        let cardId: Int
        let subjectId: Int?
        let frontContent: String?
        let backContent: String?
        let riskScore: Int?
        let riskLevel: String?
        let retrievabilityPercent: Double?
        let failStreak: Int?
    }
}

// MARK: - v2.9 专注番茄钟 / 就绪度 / 战报 VO（字段名逐字对齐后端）

struct V2FocusSessionVO: Codable {
    let sessionId: Int?
    let userId: Int?
    let subjectId: Int?
    let chapterId: Int?
    let groupId: Int?
    let mode: String?
    let plannedMinutes: Int?
    let actualMinutes: Int?
    let completedCards: Int?
    let status: String?
    let startedAt: String?
    let finishedAt: String?
}

struct V2FocusFinishResultVO: Codable {
    let sessionId: Int?
    let status: String?
    let actualMinutes: Int?
    let completedCards: Int?
    let expAwarded: Int?
    let todayAwardedCount: Int?
}

struct V2FocusSummaryVO: Codable {
    let totalSessions: Int?
    let completedSessions: Int?
    let totalMinutes: Int?
    let todayMinutes: Int?
    let todayAwardedCount: Int?
    let awardedExpToday: Int?
    let dailyAwardLimit: Int?
    let avgMinutes: Double?
}

struct V2ReadinessResultVO: Codable {
    let totalScore: Int?
    let fsrsScore: Double?
    let roadmapScore: Double?
    let examScore: Double?
    let focusScore: Double?
    let level: String?
    let priorityDimension: String?
    let prioritySuggestion: String?
    let suggestions: [String]?
}

struct V2MilestoneCardVO: Codable {
    let range: String?
    let studyDays: Int?
    let maxStreak: Int?
    let masteredCount: Int?
    let totalFocusHours: Double?
    let peakHour: String?
    let subjectTitle: String?
    let beatPercentile: Int?
    let generatedAt: String?
}

// MARK: - v3.0 多轮 AI 私教 / 实时自习室 VO（字段名逐字对齐后端）

struct V3TutorSessionVO: Codable {
    let sessionId: Int?
    let cardId: Int?
    let subjectId: Int?
    let title: String?
    let mode: String?
    let messageCount: Int?
    let lastActiveAt: String?
    let createTime: String?
}

struct V3RagSourceVO: Codable {
    let cardId: Int?
    let frontTitle: String?
    let relationType: String?
}

struct V3TutorMessageVO: Codable {
    let messageId: Int?
    let sessionId: Int?
    let role: String?
    let content: String?
    let ragSources: [V3RagSourceVO]?
    let modelName: String?
    let tokenUsed: Int?
    let createTime: String?
}

struct V3TutorReplyVO: Codable {
    let sessionId: Int?
    let userMessage: V3TutorMessageVO?
    let assistantMessage: V3TutorMessageVO?
    let degraded: Bool?
    let degradeReason: String?
    let remainingToday: Int?
    let messageCount: Int?
}

struct V3GroupPresenceVO: Codable {
    let groupId: Int?
    let focusingCount: Int?
    let members: [V3FocusMemberVO]?

    struct V3FocusMemberVO: Codable {
        let userId: Int?
        let nickname: String?
        let avatar: String?
        let subjectId: Int?
        let status: String?
        let remainingMinutes: Int?
        let plannedMinutes: Int?
        let cheerCount: Int?
    }
}

struct V3GroupCheerVO: Codable {
    let groupId: Int?
    let targetUserId: Int?
    let counted: Bool?
    let cheerCount: Int?
    let message: String?
}

// MARK: - v3.2 + v3.3 路线图 / 晨报 / 多维筛卡 VO（字段名逐字对齐后端）

struct V3RoadmapListItemVO: Codable {
    let roadmapId: Int?
    let title: String?
    let targetExamDate: String?
    let daysToExam: Int?
    let status: String?
    let dailyNewCards: Int?
    let sprintReserveDays: Int?
    let totalTargetCards: Int?
    let totalCompletedCards: Int?
    let completionRatePercent: Double?
    let createTime: String?
}

struct V3RoadmapMilestoneVO: Codable {
    let milestoneId: Int?
    let weekIndex: Int?
    let startDate: String?
    let endDate: String?
    let subjectId: Int?
    let subjectName: String?
    let chapterId: Int?
    let chapterName: String?
    let targetCards: Int?
    let completedCards: Int?
    let status: String?
}

struct V3RoadmapDetailVO: Codable {
    let roadmapId: Int?
    let title: String?
    let targetExamDate: String?
    let daysToExam: Int?
    let subjectIds: [Int]?
    let dailyNewCards: Int?
    let dailyMinutes: Int?
    let sprintReserveDays: Int?
    let totalTargetCards: Int?
    let totalCompletedCards: Int?
    let completionRatePercent: Double?
    let overloaded: Bool?
    let suggestedDailyNewCards: Int?
    let paceStatus: String?
    let behindCards: Int?
    let status: String?
    let lastReplannedAt: String?
    let milestones: [V3RoadmapMilestoneVO]?
}

struct V3DailyBriefingVO: Codable {
    let date: String?
    let hasActiveRoadmap: Bool?
    let roadmapTitle: String?
    let daysToExam: Int?
    let todayDueReviewCount: Int?
    let todayNewCardCount: Int?
    let recentWrongCount: Int?
    let currentStreak: Int?
    let advice: String?
    let highRiskCards: [V3BriefingHighRiskCardVO]?

    struct V3BriefingHighRiskCardVO: Codable {
        let cardId: Int?
        let subjectId: Int?
        let frontContent: String?
        let riskScore: Int?
        let riskLevel: String?
        let failStreak: Int?
    }
}

struct V3SmartFilterCardVO: Codable {
    let cardId: Int?
    let subjectId: Int?
    let chapterId: Int?
    let cardType: String?
    let frontContent: String?
    let backContent: String?
    let difficultyLevel: Int?
    let status: Int?
    let failStreak: Int?
    let clozeCount: Int?
}

// MARK: - v3.4 + v3.5 薄弱标签 / 全局统一搜索 VO（字段名逐字对齐后端）

struct V3WeakTagVO: Codable {
    let tagId: Int?
    let tagName: String?
    let subjectId: Int?
    let totalCards: Int?
    let learnedCards: Int?
    let masteredCards: Int?
    let weakCards: Int?
    let masteryRatePercent: Double?
    let avgRetrievabilityPercent: Double?
}

struct V3UnifiedSearchVO: Codable {
    let keyword: String?
    let cards: [V3SearchCardHitVO]?
    let chapters: [V3SearchChapterHitVO]?
    let questions: [V3SearchQuestionHitVO]?
}

struct V3SearchCardHitVO: Codable {
    let cardId: Int?
    let subjectId: Int?
    let chapterId: Int?
    let cardType: String?
    let frontContent: String?
}

struct V3SearchChapterHitVO: Codable {
    let chapterId: Int?
    let subjectId: Int?
    let chapterName: String?
    let description: String?
}

struct V3SearchQuestionHitVO: Codable {
    let questionId: Int?
    let paperId: Int?
    let paperTitle: String?
    let subjectId: Int?
    let questionType: String?
    let stem: String?
}
