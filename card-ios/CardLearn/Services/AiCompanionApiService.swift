import Foundation

/// AI 伴学助教 API（v1.5）：深入讲解、易混对比、费曼自测、历史记录与配额查询
final class AiCompanionApiService: BaseApiService {
    static let shared = AiCompanionApiService()

    // MARK: - 配额

    func getQuota(token: String) async throws -> AiQuotaVO {
        let url = URL(string: config.getApiUrl(path: "/ai/companion/quota"))!
        var request = URLRequest(url: url)
        request.httpMethod = "GET"
        applyAuth(&request, token: token)
        let response: APIResponse<AiQuotaVO> = try await send(request)
        if response.code == 200, let data = response.data {
            return data
        }
        throw APIError.serverError(response.message ?? "获取 AI 配额失败")
    }

    // MARK: - 深入讲解

    func explain(cardId: Int, forceRefresh: Bool = false, token: String) async throws -> AiCompanionVO {
        let url = URL(string: config.getApiUrl(path: "/ai/companion/explain"))!
        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        applyAuth(&request, token: token)
        request.httpBody = try JSONSerialization.data(withJSONObject: [
            "cardId": cardId,
            "forceRefresh": forceRefresh
        ])
        let response: APIResponse<AiCompanionVO> = try await send(request)
        if response.code == 200, let data = response.data {
            return data
        }
        throw APIError.serverError(response.message ?? "AI 讲解生成失败")
    }

    // MARK: - 易混对比

    func compare(cardId: Int, token: String) async throws -> AiCompanionVO {
        let url = URL(string: config.getApiUrl(path: "/ai/companion/compare"))!
        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        applyAuth(&request, token: token)
        request.httpBody = try JSONSerialization.data(withJSONObject: [
            "cardId": cardId
        ])
        let response: APIResponse<AiCompanionVO> = try await send(request)
        if response.code == 200, let data = response.data {
            return data
        }
        throw APIError.serverError(response.message ?? "AI 对比生成失败")
    }

    // MARK: - 费曼自测

    func feynman(cardId: Int, userAnswer: String, token: String) async throws -> FeynmanRecordVO {
        let url = URL(string: config.getApiUrl(path: "/ai/companion/feynman"))!
        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        applyAuth(&request, token: token)
        request.httpBody = try JSONSerialization.data(withJSONObject: [
            "cardId": cardId,
            "userAnswer": userAnswer
        ])
        let response: APIResponse<FeynmanRecordVO> = try await send(request)
        if response.code == 200, let data = response.data {
            return data
        }
        throw APIError.serverError(response.message ?? "AI 批改失败")
    }

    // MARK: - 历史费曼自测记录

    func feynmanHistory(cardId: Int, limit: Int = 10, token: String) async throws -> [FeynmanRecordVO] {
        var urlComponents = URLComponents(string: config.getApiUrl(path: "/ai/companion/feynman/history"))!
        urlComponents.queryItems = [
            URLQueryItem(name: "cardId", value: String(cardId)),
            URLQueryItem(name: "limit", value: String(limit))
        ]
        var request = URLRequest(url: urlComponents.url!)
        request.httpMethod = "GET"
        applyAuth(&request, token: token)
        let response: APIResponse<[FeynmanRecordVO]> = try await send(request)
        if response.code == 200, let data = response.data {
            return data
        }
        throw APIError.serverError(response.message ?? "获取费曼记录失败")
    }

    // MARK: - Private

    private func applyAuth(_ request: inout URLRequest, token: String) {
        request.timeoutInterval = 120
        if !token.isEmpty {
            request.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization")
        }
    }

    private func send<T: Decodable>(_ request: URLRequest) async throws -> T {
        let (data, _) = try await session.data(for: request)
        return try JSONDecoder().decode(T.self, from: data)
    }
}
