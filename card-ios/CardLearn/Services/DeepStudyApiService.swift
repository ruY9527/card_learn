import Foundation

/// v1.6 深度备考 API：章节树 / 收藏 / 错题本 / 卡组 / 冲刺快测
/// 身份一律由后端 SecurityUtils 从 token 解析，客户端仅透传 token。
final class DeepStudyApiService: BaseApiService {
    static let shared = DeepStudyApiService()

    // MARK: - 章节（Phase 1）

    /// GET /chapter/tree?subjectId=
    func chapterTree(subjectId: Int, token: String? = nil) async throws -> [ChapterTreeVO] {
        let url = URL(string: config.getApiUrl(path: "/chapter/tree"))!
        var components = URLComponents(url: url, resolvingAgainstBaseURL: false)!
        components.queryItems = [URLQueryItem(name: "subjectId", value: String(subjectId))]
        var request = URLRequest(url: components.url!)
        request.httpMethod = "GET"
        applyAuth(&request, token: token)
        let response: APIResponse<[ChapterTreeVO]> = try await send(request)
        if response.code == 200, let data = response.data { return data }
        throw APIError.serverError(response.message ?? "获取章节树失败")
    }

    // MARK: - 收藏（Phase 3）

    /// POST /learning/favorite/toggle {cardId, remark?}
    func favoriteToggle(cardId: Int, remark: String? = nil, token: String) async throws -> FavoriteToggleVO {
        var body: [String: Any] = ["cardId": cardId]
        if let remark = remark { body["remark"] = remark }
        let request = try buildRequest(path: "/learning/favorite/toggle", method: "POST", body: body, token: token)
        let response: APIResponse<FavoriteToggleVO> = try await send(request)
        if response.code == 200, let data = response.data { return data }
        throw APIError.serverError(response.message ?? "收藏操作失败")
    }

    /// GET /learning/favorite/check?cardIds=1,2,3
    func favoriteCheck(cardIds: [Int], token: String) async throws -> [FavoriteCheckVO] {
        let joined = cardIds.map(String.init).joined(separator: ",")
        var components = URLComponents(string: config.getApiUrl(path: "/learning/favorite/check"))!
        components.queryItems = [URLQueryItem(name: "cardIds", value: joined)]
        var request = URLRequest(url: components.url!)
        request.httpMethod = "GET"
        applyAuth(&request, token: token)
        let response: APIResponse<[FavoriteCheckVO]> = try await send(request)
        if response.code == 200, let data = response.data { return data }
        throw APIError.serverError(response.message ?? "检查收藏失败")
    }

    /// GET /learning/favorite/list?pageNum=&pageSize=
    func favoriteList(pageNum: Int = 1, pageSize: Int = 20, token: String) async throws -> DeepPageVO<FavoriteCardVO> {
        var components = URLComponents(string: config.getApiUrl(path: "/learning/favorite/list"))!
        components.queryItems = [
            URLQueryItem(name: "pageNum", value: String(pageNum)),
            URLQueryItem(name: "pageSize", value: String(pageSize))
        ]
        var request = URLRequest(url: components.url!)
        request.httpMethod = "GET"
        applyAuth(&request, token: token)
        let response: APIResponse<DeepPageVO<FavoriteCardVO>> = try await send(request)
        if response.code == 200, let data = response.data { return data }
        throw APIError.serverError(response.message ?? "获取收藏列表失败")
    }

    // MARK: - 错题本（Phase 3）

    /// GET /learning/wrong-book/summary
    func wrongBookSummary(token: String) async throws -> WrongBookSummaryVO {
        let request = try buildRequest(path: "/learning/wrong-book/summary", method: "GET", body: nil, token: token)
        let response: APIResponse<WrongBookSummaryVO> = try await send(request)
        if response.code == 200, let data = response.data { return data }
        throw APIError.serverError(response.message ?? "获取错题概览失败")
    }

    /// GET /learning/wrong-book/list?subjectId=&sortBy=&pageNum=&pageSize=
    func wrongBookList(subjectId: Int? = nil, sortBy: String? = nil,
                       pageNum: Int = 1, pageSize: Int = 20, token: String) async throws -> DeepPageVO<WrongCardVO> {
        var items = [
            URLQueryItem(name: "pageNum", value: String(pageNum)),
            URLQueryItem(name: "pageSize", value: String(pageSize))
        ]
        if let subjectId = subjectId { items.append(URLQueryItem(name: "subjectId", value: String(subjectId))) }
        if let sortBy = sortBy { items.append(URLQueryItem(name: "sortBy", value: sortBy)) }
        var components = URLComponents(string: config.getApiUrl(path: "/learning/wrong-book/list"))!
        components.queryItems = items
        var request = URLRequest(url: components.url!)
        request.httpMethod = "GET"
        applyAuth(&request, token: token)
        let response: APIResponse<DeepPageVO<WrongCardVO>> = try await send(request)
        if response.code == 200, let data = response.data { return data }
        throw APIError.serverError(response.message ?? "获取错题列表失败")
    }

    /// POST /learning/wrong-book/dismiss/{cardId}
    func wrongBookDismiss(cardId: Int, token: String) async throws {
        let request = try buildRequest(path: "/learning/wrong-book/dismiss/\(cardId)", method: "POST", body: nil, token: token)
        let response: APIResponse<EmptyPayload> = try await send(request)
        if response.code != 200 { throw APIError.serverError(response.message ?? "移出错题失败") }
    }

    // MARK: - 卡组（Phase 3）

    /// GET /learning/deck/list
    func deckList(token: String) async throws -> [UserDeckVO] {
        let request = try buildRequest(path: "/learning/deck/list", method: "GET", body: nil, token: token)
        let response: APIResponse<[UserDeckVO]> = try await send(request)
        if response.code == 200, let data = response.data { return data }
        throw APIError.serverError(response.message ?? "获取卡组列表失败")
    }

    /// POST /learning/deck
    func deckCreate(dto: UserDeckDTO, token: String) async throws -> UserDeckVO {
        let request = try buildRequest(path: "/learning/deck", method: "POST", body: dto.toDict(), token: token)
        let response: APIResponse<UserDeckVO> = try await send(request)
        if response.code == 200, let data = response.data { return data }
        throw APIError.serverError(response.message ?? "创建卡组失败")
    }

    /// PUT /learning/deck/{deckId}
    func deckUpdate(deckId: Int, dto: UserDeckDTO, token: String) async throws {
        let request = try buildRequest(path: "/learning/deck/\(deckId)", method: "PUT", body: dto.toDict(), token: token)
        let response: APIResponse<EmptyPayload> = try await send(request)
        if response.code != 200 { throw APIError.serverError(response.message ?? "更新卡组失败") }
    }

    /// DELETE /learning/deck/{deckId}
    func deckDelete(deckId: Int, token: String) async throws {
        let request = try buildRequest(path: "/learning/deck/\(deckId)", method: "DELETE", body: nil, token: token)
        let response: APIResponse<EmptyPayload> = try await send(request)
        if response.code != 200 { throw APIError.serverError(response.message ?? "删除卡组失败") }
    }

    /// GET /learning/deck/{deckId}/cards
    func deckCards(deckId: Int, token: String) async throws -> [DeckCardVO] {
        let request = try buildRequest(path: "/learning/deck/\(deckId)/cards", method: "GET", body: nil, token: token)
        let response: APIResponse<[DeckCardVO]> = try await send(request)
        if response.code == 200, let data = response.data { return data }
        throw APIError.serverError(response.message ?? "获取卡组卡片失败")
    }

    /// POST /learning/deck/{deckId}/cards  body: [cardId]
    func deckAddCards(deckId: Int, cardIds: [Int], token: String) async throws -> Int {
        let request = try buildRequest(path: "/learning/deck/\(deckId)/cards", method: "POST", body: cardIds, token: token)
        let response: APIResponse<Int> = try await send(request)
        if response.code == 200, let data = response.data { return data }
        throw APIError.serverError(response.message ?? "加入卡组失败")
    }

    /// DELETE /learning/deck/{deckId}/cards  body: [cardId]
    func deckRemoveCards(deckId: Int, cardIds: [Int], token: String) async throws -> Int {
        let request = try buildRequest(path: "/learning/deck/\(deckId)/cards", method: "DELETE", body: cardIds, token: token)
        let response: APIResponse<Int> = try await send(request)
        if response.code == 200, let data = response.data { return data }
        throw APIError.serverError(response.message ?? "移出卡组失败")
    }

    /// GET /learning/deck/share/{shareCode}
    func deckSharePreview(shareCode: String, token: String) async throws -> DeckShareVO {
        let request = try buildRequest(path: "/learning/deck/share/\(shareCode)", method: "GET", body: nil, token: token)
        let response: APIResponse<DeckShareVO> = try await send(request)
        if response.code == 200, let data = response.data { return data }
        throw APIError.serverError(response.message ?? "预览分享卡组失败")
    }

    /// POST /learning/deck/clone/{shareCode}
    func deckClone(shareCode: String, token: String) async throws -> UserDeckVO {
        let request = try buildRequest(path: "/learning/deck/clone/\(shareCode)", method: "POST", body: nil, token: token)
        let response: APIResponse<UserDeckVO> = try await send(request)
        if response.code == 200, let data = response.data { return data }
        throw APIError.serverError(response.message ?? "克隆卡组失败")
    }

    // MARK: - 快测（Phase 4）

    /// POST /learning/quiz/start
    func quizStart(dto: QuizStartDTO, token: String) async throws -> QuizStartVO {
        var body: [String: Any] = ["mode": dto.mode, "count": dto.count]
        if let subjectId = dto.subjectId { body["subjectId"] = subjectId }
        if let chapterId = dto.chapterId { body["chapterId"] = chapterId }
        if let deckId = dto.deckId { body["deckId"] = deckId }
        if let timeLimitSec = dto.timeLimitSec { body["timeLimitSec"] = timeLimitSec }
        let request = try buildRequest(path: "/learning/quiz/start", method: "POST", body: body, token: token)
        let response: APIResponse<QuizStartVO> = try await send(request)
        if response.code == 200, let data = response.data { return data }
        throw APIError.serverError(response.message ?? "开考失败")
    }

    /// POST /learning/quiz/{sessionId}/answer
    func quizAnswer(sessionId: Int, dto: QuizAnswerDTO, token: String) async throws {
        let body: [String: Any] = [
            "seqNo": dto.seqNo,
            "resultStatus": dto.resultStatus,
            "timeSpentSec": dto.timeSpentSec
        ]
        let request = try buildRequest(path: "/learning/quiz/\(sessionId)/answer", method: "POST", body: body, token: token)
        let response: APIResponse<EmptyPayload> = try await send(request)
        if response.code != 200 { throw APIError.serverError(response.message ?? "提交作答失败") }
    }

    /// POST /learning/quiz/{sessionId}/finish?syncToSm2=
    func quizFinish(sessionId: Int, syncToSm2: Bool = false, token: String) async throws -> QuizReportVO {
        let url = URL(string: config.getApiUrl(path: "/learning/quiz/\(sessionId)/finish"))!
        var components = URLComponents(url: url, resolvingAgainstBaseURL: false)!
        components.queryItems = [URLQueryItem(name: "syncToSm2", value: syncToSm2 ? "true" : "false")]
        let request = try buildRequest(url: components.url!, method: "POST", body: nil, token: token)
        let response: APIResponse<QuizReportVO> = try await send(request)
        if response.code == 200, let data = response.data { return data }
        throw APIError.serverError(response.message ?? "交卷失败")
    }

    /// GET /learning/quiz/history?pageNum=&pageSize=
    func quizHistory(pageNum: Int = 1, pageSize: Int = 20, token: String) async throws -> DeepPageVO<QuizHistoryVO> {
        var components = URLComponents(string: config.getApiUrl(path: "/learning/quiz/history"))!
        components.queryItems = [
            URLQueryItem(name: "pageNum", value: String(pageNum)),
            URLQueryItem(name: "pageSize", value: String(pageSize))
        ]
        var request = URLRequest(url: components.url!)
        request.httpMethod = "GET"
        applyAuth(&request, token: token)
        let response: APIResponse<DeepPageVO<QuizHistoryVO>> = try await send(request)
        if response.code == 200, let data = response.data { return data }
        throw APIError.serverError(response.message ?? "获取快测历史失败")
    }

    /// GET /learning/quiz/{sessionId}/report
    func quizReport(sessionId: Int, token: String) async throws -> QuizReportVO {
        let request = try buildRequest(path: "/learning/quiz/\(sessionId)/report", method: "GET", body: nil, token: token)
        let response: APIResponse<QuizReportVO> = try await send(request)
        if response.code == 200, let data = response.data { return data }
        throw APIError.serverError(response.message ?? "获取诊断报告失败")
    }

    // MARK: - Private helpers

    private struct EmptyPayload: Codable {}

    private func buildRequest(path: String, method: String, body: Any?, token: String) throws -> URLRequest {
        return try buildRequest(url: URL(string: config.getApiUrl(path: path))!, method: method, body: body, token: token)
    }

    private func buildRequest(url: URL, method: String, body: Any?, token: String) throws -> URLRequest {
        var request = URLRequest(url: url)
        request.httpMethod = method
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        applyAuth(&request, token: token)
        if let body = body {
            request.httpBody = try JSONSerialization.data(withJSONObject: body)
        }
        return request
    }

    private func applyAuth(_ request: inout URLRequest, token: String) {
        request.timeoutInterval = 60
        if !token.isEmpty {
            request.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization")
        }
    }

    private func send<T: Decodable>(_ request: URLRequest) async throws -> T {
        let (data, _) = try await session.data(for: request)
        return try JSONDecoder().decode(T.self, from: data)
    }
}

// MARK: - UserDeckDTO 字典化（保证 JSON 字段名与后端 DTO 一致）
extension UserDeckDTO {
    func toDict() -> [String: Any] {
        var dict: [String: Any] = ["deckName": deckName]
        if let description = description { dict["description"] = description }
        if let coverTheme = coverTheme { dict["coverTheme"] = coverTheme }
        if let isPublic = isPublic { dict["isPublic"] = isPublic }
        if let deckId = deckId { dict["deckId"] = deckId }
        return dict
    }
}
