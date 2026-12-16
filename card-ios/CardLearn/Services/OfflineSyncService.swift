import Foundation

/// v1.8 iOS 离线增量同步与本地缓存服务
final class OfflineSyncService: BaseApiService {

    static let shared = OfflineSyncService()

    func pullPack(subjectId: Int64? = nil, deckId: Int64? = nil, updatedAfter: String? = nil) async throws -> OfflineSyncPackVO {
        var params: [String] = []
        if let subjectId = subjectId { params.append("subjectId=\(subjectId)") }
        if let deckId = deckId { params.append("deckId=\(deckId)") }
        if let updatedAfter = updatedAfter,
           let encoded = updatedAfter.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) {
            params.append("updatedAfter=\(encoded)")
        }
        let query = params.isEmpty ? "" : "?\(params.joined(separator: "&"))"
        return try await request(endpoint: "/learning/sync/pack\(query)", method: "GET")
    }

    func pushEvents(_ dto: OfflineSyncPushDTO) async throws -> OfflineSyncPushResultVO {
        let body = try JSONEncoder().encode(dto)
        return try await request(endpoint: "/learning/sync/push", method: "POST", body: body)
    }

    func getStatus() async throws -> OfflineSyncStatusVO {
        return try await request(endpoint: "/learning/sync/status", method: "GET")
    }
}
