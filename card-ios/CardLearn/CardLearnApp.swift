import SwiftUI
import UserNotifications

@main
struct CardLearnApp: App {
    @StateObject private var appState = AppState()

    var body: some Scene {
        WindowGroup {
            MainTabView()
                .environmentObject(appState)
                .onAppear {
                    appState.checkLoginStatus()
                    initializeNotifications()
                }
                .onReceive(
                    NotificationCenter.default.publisher(for: .init("OpenCardDetail"))
                ) { notification in
                    handleNotificationDeepLink(notification)
                }
        }
    }

    private func initializeNotifications() {
        NotificationService.setupNotificationCategories()
        appState.checkNotificationPermission()
        NotificationPreferences.shared.syncLocalNotification()
    }

    private func handleNotificationDeepLink(_ notification: NotificationCenter.Publisher.Output) {
        guard let cardId = notification.userInfo?["cardId"] as? Int else { return }
        appState.pendingNavigationCardId = cardId
    }
}

// 全局应用状态管理
class AppState: ObservableObject {
    @Published var isLoggedIn: Bool = false
    @Published var userInfo: UserInfo?
    @Published var token: String = ""
    @Published var stats: StudyStats = StudyStats()
    
    // 专业选择持久化
    @Published var selectedMajorId: Int?
    @Published var selectedMajorName: String?

    // 通知相关状态
    @Published var notificationPermissionGranted: Bool = false
    @Published var pendingNavigationCardId: Int? = nil

    /// 当前环境信息（用于显示）
    var environmentName: String {
        EnvConfig.config.environmentName
    }

    /// 当前 baseURL（用于显示）
    var baseURL: String {
        EnvConfig.config.baseURL
    }

    init() {
        checkLoginStatus()
    }

    func checkLoginStatus() {
        if let savedUser = UserDefaults.standard.string(forKey: AppKey.userInfo),
           let savedToken = UserDefaults.standard.string(forKey: AppKey.token),
           !savedToken.isEmpty {
            let decoder = JSONDecoder()
            if let data = savedUser.data(using: .utf8),
               let user = try? decoder.decode(UserInfo.self, from: data) {
                self.isLoggedIn = true
                self.userInfo = user
                self.token = savedToken
                loadStats()
            }
        }
        
        // 恢复专业选择
        if let savedMajorId = UserDefaults.standard.object(forKey: AppKey.selectedMajorId) as? Int {
            self.selectedMajorId = savedMajorId
        }
        if let savedMajorName = UserDefaults.standard.string(forKey: AppKey.selectedMajorName) {
            self.selectedMajorName = savedMajorName
        }
    }

    func login(user: UserInfo, token: String) {
        self.isLoggedIn = true
        self.userInfo = user
        self.token = token

        // 保存到本地
        let encoder = JSONEncoder()
        if let data = try? encoder.encode(user),
           let userString = String(data: data, encoding: .utf8) {
            UserDefaults.standard.set(userString, forKey: AppKey.userInfo)
        }
        UserDefaults.standard.set(token, forKey: AppKey.token)
        // TODO(审计 4.2-可选): token 目前存于 UserDefaults，后续应迁移至 Keychain 封装。
        // 迁移时需同时改造 checkLoginStatus()/logout() 与各服务里的 AppKey.token 读取。
    }

    func logout() {
        self.isLoggedIn = false
        self.userInfo = nil
        self.token = ""
        self.stats = StudyStats()

        UserDefaults.standard.removeObject(forKey: AppKey.userInfo)
        UserDefaults.standard.removeObject(forKey: AppKey.token)
    }
    
    // 保存专业选择
    func saveSelectedMajor(majorId: Int, majorName: String) {
        self.selectedMajorId = majorId
        self.selectedMajorName = majorName
        UserDefaults.standard.set(majorId, forKey: AppKey.selectedMajorId)
        UserDefaults.standard.set(majorName, forKey: AppKey.selectedMajorName)
    }
    
    // 清除专业选择
    func clearSelectedMajor() {
        self.selectedMajorId = nil
        self.selectedMajorName = nil
        UserDefaults.standard.removeObject(forKey: AppKey.selectedMajorId)
        UserDefaults.standard.removeObject(forKey: AppKey.selectedMajorName)
    }

    /// 查询当前通知授权状态
    func checkNotificationPermission() {
        UNUserNotificationCenter.current().getNotificationSettings { settings in
            DispatchQueue.main.async {
                self.notificationPermissionGranted = (settings.authorizationStatus == .authorized)
            }
        }
    }

    func loadStats() {
        if let savedStats = UserDefaults.standard.string(forKey: AppKey.stats),
           let data = savedStats.data(using: .utf8) {
            let decoder = JSONDecoder()
            if let stats = try? decoder.decode(StudyStats.self, from: data) {
                self.stats = stats
            }
        }
    }

    func saveStats() {
        let encoder = JSONEncoder()
        if let data = try? encoder.encode(stats),
           let statsString = String(data: data, encoding: .utf8) {
            UserDefaults.standard.set(statsString, forKey: AppKey.stats)
        }
    }
}

// 用户信息模型
struct UserInfo: Codable {
    let userId: Int
    let nickname: String
    let avatar: String?
    let username: String?
    let email: String?
}

// 学习统计模型
struct StudyStats: Codable {
    var learned: Int = 0
    var mastered: Int = 0
    var review: Int = 0
}