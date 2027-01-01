import Foundation

/// v1.8 iOS 离线增量同步与本地缓存服务
final class OfflineSyncService: BaseApiService {

    static let shared = OfflineSyncService()

    func pullPack(subjectId: Int64? = nil, deckId: Int64? = nil, updatedAfter: String? = nil, token: String = "") async throws -> OfflineSyncPackVO {
        var items: [URLQueryItem] = []
        if let subjectId = subjectId { items.append(URLQueryItem(name: "subjectId", value: String(subjectId))) }
        if let deckId = deckId { items.append(URLQueryItem(name: "deckId", value: String(deckId))) }
        if let updatedAfter = updatedAfter, !updatedAfter.isEmpty {
            items.append(URLQueryItem(name: "updatedAfter", value: updatedAfter))
        }
        let req = try buildRequest(path: "/learning/sync/pack", queryItems: items, method: "GET", body: nil, token: token)
        return try await sendData(req, error: "拉取离线同步包失败")
    }

    func pushEvents(_ dto: OfflineSyncPushDTO, token: String = "") async throws -> OfflineSyncPushResultVO {
        let body = try JSONEncoder().encode(dto)
        let req = try buildRequest(path: "/learning/sync/push", queryItems: [], method: "POST", body: body, token: token)
        return try await sendData(req, error: "推送离线事件失败")
    }

    func getStatus(token: String = "") async throws -> OfflineSyncStatusVO {
        let req = try buildRequest(path: "/learning/sync/status", queryItems: [], method: "GET", body: nil, token: token)
        return try await sendData(req, error: "获取同步状态失败")
    }

    // MARK: - Private helpers

    private func buildRequest(path: String, queryItems: [URLQueryItem], method: String, body: Data?, token: String) throws -> URLRequest {
        let baseURL = URL(string: config.getApiUrl(path: path))!
        var finalURL = baseURL
        if !queryItems.isEmpty {
            var components = URLComponents(url: baseURL, resolvingAgainstBaseURL: false)!
            components.queryItems = queryItems
            finalURL = components.url ?? baseURL
        }
        var request = URLRequest(url: finalURL)
        request.httpMethod = method
        request.timeoutInterval = 60
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        if !token.isEmpty {
            request.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization")
        }
        request.httpBody = body
        return request
    }

    private func sendData<T: Decodable>(_ request: URLRequest, error message: String) async throws -> T {
        let (data, _) = try await session.data(for: request)
        let response = try JSONDecoder().decode(APIResponse<T>.self, from: data)
        if response.code == 200, let payload = response.data {
            return payload
        }
        throw APIError.serverError(response.message ?? message)
    }
}
