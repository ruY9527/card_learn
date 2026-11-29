import Foundation

/// 环境类型（重命名以避免与 SwiftUI.Environment 冲突）
enum AppEnvironment {
    case development
    case production
}

/// 环境配置
struct EnvConfig {
    /// 当前环境：Debug 构建自动使用开发环境，Release 构建自动使用生产环境
    /// 也可通过 UserDefaults 手动覆盖（用于测试）
    static var current: AppEnvironment {
        get {
            // 优先检查手动覆盖
            let raw = UserDefaults.standard.string(forKey: AppKey.environment) ?? ""
            if raw == "production" {
                return .production
            }
            if raw == "development" {
                return .development
            }
            // 未手动设置时，根据编译配置自动选择
            #if DEBUG
            return .development
            #else
            return .production
            #endif
        }
        set {
            UserDefaults.standard.set(
                newValue == .production ? "production" : "development",
                forKey: AppKey.environment
            )
        }
    }

    /// 获取当前环境的配置
    static var config: Config {
        switch current {
        case .development:
            return developmentConfig
        case .production:
            return productionConfig
        }
    }

    /// 开发环境配置
    private static let developmentConfig = Config(
        baseURL: "http://localhost:8080",
        environmentName: "开发环境"
    )

    /// 生产环境配置
    private static let productionConfig = Config(
        baseURL: "http://learn.thisforyou.cn:180/api",
        environmentName: "生产环境"
    )

    /// 配置项结构
    struct Config {
        let baseURL: String
        let environmentName: String

        /// 获取完整的 API URL
        func getApiUrl(path: String) -> String {
            return baseURL + path
        }
    }
}
