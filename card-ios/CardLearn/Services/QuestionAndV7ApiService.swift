import Foundation

/// v6.8 - v7.4 统一题库、学习闭环、卡片扩展资料与多模型 AI 讨论室 API Service
final class QuestionAndV7ApiService: BaseApiService {
    static let shared = QuestionAndV7ApiService()

    // MARK: - 学习平台配置（v6.8）

    func getLearnPlatformConfig(token: String = "") async throws -> [String: Any] {
        let req = try buildRequest(path: "/learning/platform-config", method: "GET", body: nil, token: token)
        return try await sendJSON(req, error: "获取学习平台配置失败")
    }

    // MARK: - 卡片扩展资料（v7.0）

    func getCardResources(cardId: Int, token: String = "") async throws -> [CardResourceVO] {
        let req = try buildRequest(path: "/learning/cards/\(cardId)/resources", method: "GET", body: nil, token: token)
        return try await sendData(req, error: "获取卡片扩展资料失败")
    }

    // MARK: - 统一题库与双向闭环（v7.2 - v7.4）

    func getStats(token: String) async throws -> QuestionBankStatsVO {
        let req = try buildRequest(path: "/learning/questions/stats", method: "GET", body: nil, token: token)
        return try await sendData(req, error: "获取题库统计失败")
    }

    func getTodaySummary(token: String) async throws -> QuestionTodaySummaryVO {
        let req = try buildRequest(path: "/learning/questions/today-summary", method: "GET", body: nil, token: token)
        return try await sendData(req, error: "获取今日刷题摘要失败")
    }

    func listSources(subjectId: Int? = nil, sourceType: String? = nil, token: String = "") async throws -> [QuestionSourceVO] {
        var items: [URLQueryItem] = []
        if let subjectId = subjectId { items.append(URLQueryItem(name: "subjectId", value: String(subjectId))) }
        if let sourceType = sourceType, !sourceType.isEmpty { items.append(URLQueryItem(name: "sourceType", value: sourceType)) }
        let req = try buildRequest(path: "/learning/questions/sources", queryItems: items, method: "GET", body: nil, token: token)
        return try await sendData(req, error: "获取题源列表失败")
    }

    func drillQuestions(
        subjectId: Int? = nil,
        chapterId: Int? = nil,
        sourceId: Int? = nil,
        sourceType: String? = nil,
        questionType: String? = nil,
        keyword: String? = nil,
        drillFilter: String? = nil,
        pageNum: Int = 1,
        pageSize: Int = 20,
        token: String
    ) async throws -> DeepPageVO<QuestionVO> {
        var items: [URLQueryItem] = [
            URLQueryItem(name: "pageNum", value: String(pageNum)),
            URLQueryItem(name: "pageSize", value: String(pageSize))
        ]
        if let subjectId = subjectId { items.append(URLQueryItem(name: "subjectId", value: String(subjectId))) }
        if let chapterId = chapterId { items.append(URLQueryItem(name: "chapterId", value: String(chapterId))) }
        if let sourceId = sourceId { items.append(URLQueryItem(name: "sourceId", value: String(sourceId))) }
        if let sourceType = sourceType, !sourceType.isEmpty { items.append(URLQueryItem(name: "sourceType", value: sourceType)) }
        if let questionType = questionType, !questionType.isEmpty { items.append(URLQueryItem(name: "questionType", value: questionType)) }
        if let keyword = keyword, !keyword.isEmpty { items.append(URLQueryItem(name: "keyword", value: keyword)) }
        if let drillFilter = drillFilter, !drillFilter.isEmpty { items.append(URLQueryItem(name: "drillFilter", value: drillFilter)) }
        let req = try buildRequest(path: "/learning/questions/drill", queryItems: items, method: "GET", body: nil, token: token)
        return try await sendData(req, error: "获取刷题列表失败")
    }

    func getQuestionsByCard(cardId: Int, token: String) async throws -> CardQuestionSummaryVO {
        let req = try buildRequest(path: "/learning/questions/by-card/\(cardId)", method: "GET", body: nil, token: token)
        return try await sendData(req, error: "获取卡片关联题目失败")
    }

    func getQuestionDetail(questionId: Int, token: String) async throws -> QuestionVO {
        let req = try buildRequest(path: "/learning/questions/\(questionId)", method: "GET", body: nil, token: token)
        return try await sendData(req, error: "获取题目详情失败")
    }

    func getQuestionLinkedCards(questionId: Int, token: String) async throws -> [QuestionCardLinkVO] {
        let req = try buildRequest(path: "/learning/questions/\(questionId)/cards", method: "GET", body: nil, token: token)
        return try await sendData(req, error: "获取关联知识卡片失败")
    }

    func submitAttempt(
        questionId: Int,
        userAnswer: String,
        mistakeReasonTag: String? = nil,
        spentSeconds: Int? = nil,
        token: String
    ) async throws -> QuestionAttemptResultVO {
        var body: [String: Any] = ["userAnswer": userAnswer]
        if let mistakeReasonTag = mistakeReasonTag, !mistakeReasonTag.isEmpty {
            body["mistakeReasonTag"] = mistakeReasonTag
        }
        if let spentSeconds = spentSeconds {
            body["spentSeconds"] = spentSeconds
        }
        let req = try buildRequest(path: "/learning/questions/\(questionId)/attempt", method: "POST", body: body, token: token)
        return try await sendData(req, error: "提交作答失败")
    }

    func updateUserStat(
        questionId: Int,
        favorited: Int? = nil,
        personalNote: String? = nil,
        lastMistakeReason: String? = nil,
        token: String
    ) async throws -> QuestionUserStatVO {
        var body: [String: Any] = [:]
        if let favorited = favorited { body["favorited"] = favorited }
        if let personalNote = personalNote { body["personalNote"] = personalNote }
        if let lastMistakeReason = lastMistakeReason { body["lastMistakeReason"] = lastMistakeReason }
        let req = try buildRequest(path: "/learning/questions/\(questionId)/stat", method: "PUT", body: body, token: token)
        return try await sendData(req, error: "更新题目状态失败")
    }

    func getCardExamMeta(cardIds: [Int], token: String = "") async throws -> [String: CardExamMetaVO] {
        let joined = cardIds.map(String.init).joined(separator: ",")
        let req = try buildRequest(
            path: "/learning/questions/card-exam-meta",
            queryItems: [URLQueryItem(name: "cardIds", value: joined)],
            method: "GET",
            body: nil,
            token: token
        )
        return try await sendData(req, error: "获取真题考频失败")
    }

    func getQuestionCardCounts(cardIds: [Int], token: String = "") async throws -> [String: Int] {
        let joined = cardIds.map(String.init).joined(separator: ",")
        let req = try buildRequest(
            path: "/learning/questions/card-counts",
            queryItems: [URLQueryItem(name: "cardIds", value: joined)],
            method: "GET",
            body: nil,
            token: token
        )
        return try await sendData(req, error: "获取卡片关联题数失败")
    }

    func demoteCardForReview(cardId: Int, token: String) async throws {
        let req = try buildRequest(path: "/learning/questions/cards/\(cardId)/demote", method: "POST", body: nil, token: token)
        let response: APIResponse<EmptyPayload> = try await send(req)
        if response.code != 200 {
            throw APIError.serverError(response.message ?? "降级卡片失败")
        }
    }

    func getRelatedQuestions(questionId: Int, limit: Int = 5, token: String) async throws -> [QuestionVO] {
        let req = try buildRequest(
            path: "/learning/questions/\(questionId)/related",
            queryItems: [URLQueryItem(name: "limit", value: String(limit))],
            method: "GET",
            body: nil,
            token: token
        )
        return try await sendData(req, error: "获取相关题目失败")
    }

    func getMistakeStats(token: String) async throws -> QuestionMistakeStatsVO {
        let req = try buildRequest(path: "/learning/questions/mistake-stats", method: "GET", body: nil, token: token)
        return try await sendData(req, error: "获取错题归因统计失败")
    }

    func getChapterQuestionSummaries(subjectId: Int, token: String) async throws -> [ChapterQuestionSummaryVO] {
        let req = try buildRequest(
            path: "/learning/questions/chapter-summary",
            queryItems: [URLQueryItem(name: "subjectId", value: String(subjectId))],
            method: "GET",
            body: nil,
            token: token
        )
        return try await sendData(req, error: "获取章节题库统计失败")
    }

    func getCardQuestionNotesBridge(cardId: Int, token: String) async throws -> [CardQuestionNoteVO] {
        let req = try buildRequest(
            path: "/learning/questions/card-notes-bridge",
            queryItems: [URLQueryItem(name: "cardId", value: String(cardId))],
            method: "GET",
            body: nil,
            token: token
        )
        return try await sendData(req, error: "获取解题心得失败")
    }

    func generateQuestionsFromCard(cardId: Int, count: Int = 2, token: String) async throws -> [[String: Any]] {
        let body: [String: Any] = ["cardId": cardId, "count": count]
        let req = try buildRequest(path: "/learning/questions/ai/generate-from-card", method: "POST", body: body, token: token)
        return try await sendJSONArray(req, error: "AI 生成练习题失败")
    }

    func generateCardFromQuestion(questionId: Int, token: String) async throws -> GeneratedCardDraftVO {
        let body: [String: Any] = ["questionId": questionId]
        let req = try buildRequest(path: "/learning/questions/ai/generate-card-from-question", method: "POST", body: body, token: token)
        return try await sendData(req, error: "AI 提炼知识卡失败")
    }

    // MARK: - 多模型 AI 中心与圆桌讨论室（v6.9）

    func listAvailableAiModels(token: String) async throws -> [[String: Any]] {
        let req = try buildRequest(path: "/ai/models/available", method: "GET", body: nil, token: token)
        return try await sendJSONArray(req, error: "获取可用 AI 模型失败")
    }

    func listDiscussionScripts(token: String) async throws -> [[String: Any]] {
        let req = try buildRequest(path: "/ai/discussion/scripts", method: "GET", body: nil, token: token)
        return try await sendJSONArray(req, error: "获取讨论剧本失败")
    }

    func listDiscussionSessions(token: String) async throws -> [[String: Any]] {
        let req = try buildRequest(path: "/ai/discussion/sessions", method: "GET", body: nil, token: token)
        return try await sendJSONArray(req, error: "获取讨论会话失败")
    }

    func createDiscussionSession(
        topic: String,
        scriptCode: String? = nil,
        sessionType: String = "ROUNDTABLE",
        maxRounds: Int = 4,
        token: String
    ) async throws -> [String: Any] {
        var body: [String: Any] = [
            "sessionType": sessionType,
            "topic": topic,
            "maxRounds": maxRounds
        ]
        if let scriptCode = scriptCode, !scriptCode.isEmpty { body["scriptCode"] = scriptCode }
        let req = try buildRequest(path: "/ai/discussion/sessions", method: "POST", body: body, token: token)
        return try await sendJSON(req, error: "创建讨论室失败")
    }

    func getDiscussionSession(discussionId: Int, token: String) async throws -> [String: Any] {
        let req = try buildRequest(path: "/ai/discussion/sessions/\(discussionId)", method: "GET", body: nil, token: token)
        return try await sendJSON(req, error: "获取讨论会话详情失败")
    }

    func listDiscussionMessages(discussionId: Int, token: String) async throws -> [[String: Any]] {
        let detail = try await getDiscussionSession(discussionId: discussionId, token: token)
        return (detail["messages"] as? [[String: Any]]) ?? []
    }

    func advanceDiscussionTurn(discussionId: Int, token: String) async throws -> [String: Any] {
        let req = try buildRequest(path: "/ai/discussion/sessions/\(discussionId)/next-turn", method: "POST", body: nil, token: token)
        return try await sendJSON(req, error: "推进讨论失败")
    }

    func interjectDiscussion(discussionId: Int, content: String, token: String) async throws -> [String: Any] {
        let req = try buildRequest(path: "/ai/discussion/sessions/\(discussionId)/interject", method: "POST", body: ["content": content], token: token)
        return try await sendJSON(req, error: "插话失败")
    }

    func summarizeDiscussion(discussionId: Int, token: String) async throws -> [String: Any] {
        let req = try buildRequest(path: "/ai/discussion/sessions/\(discussionId)/summarize", method: "POST", body: nil, token: token)
        return try await sendJSON(req, error: "生成共识总结失败")
    }

    func convertDiscussionToCards(discussionId: Int, token: String) async throws -> [String: Any] {
        let req = try buildRequest(path: "/ai/discussion/sessions/\(discussionId)/to-cards", method: "POST", body: nil, token: token)
        return try await sendJSON(req, error: "讨论转卡片失败")
    }

    func deleteDiscussionSession(discussionId: Int, token: String) async throws {
        let req = try buildRequest(path: "/ai/discussion/sessions/\(discussionId)", method: "DELETE", body: nil, token: token)
        let response: APIResponse<EmptyPayload> = try await send(req)
        if response.code != 200 {
            throw APIError.serverError(response.message ?? "删除讨论会话失败")
        }
    }

    func compareArenaModels(prompt: String, modelKeys: [String], token: String) async throws -> [String: Any] {
        let body: [String: Any] = ["prompt": prompt, "modelKeys": modelKeys]
        let req = try buildRequest(path: "/ai/discussion/arena", method: "POST", body: body, token: token)
        return try await sendJSON(req, error: "多模型擂台对比失败")
    }

    // MARK: - 补齐学习端遗漏接口（AI优化/贡献/历史/楼中楼/复习）

    func optimizeCardWithAi(frontContent: String, backContent: String, token: String) async throws -> [String: Any] {
        let body: [String: Any] = ["frontContent": frontContent, "backContent": backContent]
        let req = try buildRequest(path: "/ai/optimize-card", method: "POST", body: body, token: token)
        return try await sendJSON(req, error: "AI 优化卡片失败")
    }

    func listMyContributions(token: String) async throws -> [[String: Any]] {
        let req = try buildRequest(path: "/community/contributions/my", method: "GET", body: nil, token: token)
        return try await sendJSONArray(req, error: "获取我的贡献失败")
    }

    func getStudyHistoryCards(pageNum: Int = 1, pageSize: Int = 20, token: String) async throws -> [String: Any] {
        let items = [
            URLQueryItem(name: "pageNum", value: String(pageNum)),
            URLQueryItem(name: "pageSize", value: String(pageSize))
        ]
        let req = try buildRequest(path: "/miniprogram/study-history/cards", queryItems: items, method: "GET", body: nil, token: token)
        return try await sendJSON(req, error: "获取学习历史失败")
    }

    func getLegacyReviewList(token: String = "") async throws -> [[String: Any]] {
        let req = try buildRequest(path: "/miniprogram/review", method: "GET", body: nil, token: token)
        return try await sendJSONArray(req, error: "获取复习列表失败")
    }

    func getReplyChildren(replyId: Int, token: String = "") async throws -> [[String: Any]] {
        let req = try buildRequest(path: "/miniprogram/reply/children/\(replyId)", method: "GET", body: nil, token: token)
        return try await sendJSONArray(req, error: "获取子回复失败")
    }

    // MARK: - Private helpers

    private struct EmptyPayload: Codable {}

    private func buildRequest(path: String, queryItems: [URLQueryItem] = [], method: String, body: Any?, token: String) throws -> URLRequest {
        let url = URL(string: config.getApiUrl(path: path))!
        var finalURL = url
        if !queryItems.isEmpty {
            var components = URLComponents(url: url, resolvingAgainstBaseURL: false)!
            components.queryItems = queryItems
            finalURL = components.url ?? url
        }
        var request = URLRequest(url: finalURL)
        request.httpMethod = method
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        request.timeoutInterval = 90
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

    private func sendJSON(_ request: URLRequest, error message: String) async throws -> [String: Any] {
        let (data, _) = try await session.data(for: request)
        guard let obj = try JSONSerialization.jsonObject(with: data) as? [String: Any],
              let code = obj["code"] as? Int else {
            throw APIError.decodingError
        }
        if code == 200, let payload = obj["data"] as? [String: Any] { return payload }
        throw APIError.serverError(obj["message"] as? String ?? message)
    }

    private func sendJSONArray(_ request: URLRequest, error message: String) async throws -> [[String: Any]] {
        let (data, _) = try await session.data(for: request)
        guard let obj = try JSONSerialization.jsonObject(with: data) as? [String: Any],
              let code = obj["code"] as? Int else {
            throw APIError.decodingError
        }
        if code == 200, let payload = obj["data"] as? [[String: Any]] { return payload }
        throw APIError.serverError(obj["message"] as? String ?? message)
    }
}
