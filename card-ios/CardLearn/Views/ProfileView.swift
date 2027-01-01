import SwiftUI

struct ProfileView: View {
    @EnvironmentObject var appState: AppState
    @State private var showLoginModal: Bool = false
    @State private var sprintConfig: SprintConfig?
    @State private var showFeedback: Bool = false
    @State private var showFeedbackList: Bool = false
    @State private var showAddCard: Bool = false
    @State private var showMyCards: Bool = false
    @State private var showMyNotes: Bool = false
    @State private var showIncentiveCenter: Bool = false
    @State private var showRoadmap: Bool = false
    @State private var showExam: Bool = false
    @State private var showPlaza: Bool = false
    @State private var showWrongBook: Bool = false
    @State private var showFavorites: Bool = false
    @State private var showDecks: Bool = false
    @State private var showFsrsSettings: Bool = false
    @State private var showOfflineBackup: Bool = false
    @State private var showTutor: Bool = false
    @State private var showFocusTimer: Bool = false
    @State private var showQuestionBank: Bool = false
    @State private var showAiDiscussion: Bool = false
    @State private var showDeleteAlert: Bool = false
    @State private var deletePassword: String = ""
    // 注销失败错误提示
    @State private var deleteError: String?

    private let apiService = CardApiService.shared

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: AppSpacing.xl) {
                    // 用户信息卡片
                    UserCard(
                        isLoggedIn: appState.isLoggedIn,
                        userInfo: appState.userInfo
                    ) {
                        if !appState.isLoggedIn {
                            showLoginModal = true
                        }
                    }
                    .padding(.horizontal, AppSpacing.lg)

                    // 学习与成长
                    growthSection
                        .padding(.horizontal, AppSpacing.lg)

                    // v2.7 核心备考
                    VStack(alignment: .leading, spacing: AppSpacing.sm) {
                        AppSectionHeader(title: "核心备考")
                        VStack(spacing: 0) {
                            AppMenuRow(icon: "calendar.badge.clock", title: "备考路线图", subtitle: "今日任务与周里程碑") {
                                if appState.isLoggedIn { showRoadmap = true } else { showLoginModal = true }
                            }
                            Divider().padding(.leading, 58)
                            AppMenuRow(icon: "doc.text.fill", title: "真题模考", subtitle: "限时答题与错题回流") {
                                if appState.isLoggedIn { showExam = true } else { showLoginModal = true }
                            }
                            Divider().padding(.leading, 58)
                            AppMenuRow(icon: "checklist", iconColor: AppColor.primary, title: "统一题库刷题", subtitle: "真题考频 · 假会预警 · 错因归类") {
                                if appState.isLoggedIn { showQuestionBank = true } else { showLoginModal = true }
                            }
                            Divider().padding(.leading, 58)
                            AppMenuRow(icon: "square.stack.3d.up", title: "卡组广场", subtitle: "共享卡组与自习室打卡") {
                                if appState.isLoggedIn { showPlaza = true } else { showLoginModal = true }
                            }
                            Divider().padding(.leading, 58)
                            AppMenuRow(icon: "xmark.circle.fill", iconColor: AppColor.error, title: "错题本", subtitle: "批量移出 · 打包卡组 · 周报") {
                                if appState.isLoggedIn { showWrongBook = true } else { showLoginModal = true }
                            }
                            Divider().padding(.leading, 58)
                            AppMenuRow(icon: "star.fill", iconColor: AppColor.gold, title: "我的收藏", subtitle: "备注管理 · 导出 · 打包") {
                                if appState.isLoggedIn { showFavorites = true } else { showLoginModal = true }
                            }
                            Divider().padding(.leading, 58)
                            AppMenuRow(icon: "rectangle.stack.badge.plus", iconColor: AppColor.info, title: "自定义卡组", subtitle: "创建 · 分享码克隆 · 导出") {
                                if appState.isLoggedIn { showDecks = true } else { showLoginModal = true }
                            }
                            Divider().padding(.leading, 58)
                            AppMenuRow(icon: "bubble.left.and.text.bubble.right.fill", iconColor: AppColor.primary, title: "AI 私教", subtitle: "多轮深度答疑") {
                                if appState.isLoggedIn { showTutor = true } else { showLoginModal = true }
                            }
                            Divider().padding(.leading, 58)
                            AppMenuRow(icon: "person.2.wave.2.fill", iconColor: AppColor.info, title: "AI 圆桌与擂台", subtitle: "多模型圆桌辩论与擂台对比") {
                                if appState.isLoggedIn { showAiDiscussion = true } else { showLoginModal = true }
                            }
                            Divider().padding(.leading, 58)
                            AppMenuRow(icon: "stopwatch.fill", iconColor: AppColor.success, title: "番茄专注", subtitle: "沉浸学习计时") {
                                if appState.isLoggedIn { showFocusTimer = true } else { showLoginModal = true }
                            }
                            Divider().padding(.leading, 58)
                            AppMenuRow(icon: "brain.head.profile", iconColor: AppColor.warning, title: "FSRS 与智能排期", subtitle: "算法设置 · 迁移 · 校准 · 均衡") {
                                if appState.isLoggedIn { showFsrsSettings = true } else { showLoginModal = true }
                            }
                            Divider().padding(.leading, 58)
                            AppMenuRow(icon: "icloud.and.arrow.down", iconColor: AppColor.info, title: "离线同步与备份", subtitle: "增量同步包 · 记忆数据备份恢复") {
                                if appState.isLoggedIn { showOfflineBackup = true } else { showLoginModal = true }
                            }
                        }
                        .appCardStyle(radius: AppRadius.lg, padding: 0)
                    }
                    .padding(.horizontal, AppSpacing.lg)

                    // 偏好设置
                    VStack(alignment: .leading, spacing: AppSpacing.sm) {
                        AppSectionHeader(title: "偏好设置")
                        SettingsSection()
                            .appCardStyle(radius: AppRadius.lg, padding: 0)
                    }

                    // 帮助与反馈
                    VStack(alignment: .leading, spacing: AppSpacing.sm) {
                        AppSectionHeader(title: "帮助与反馈")
                        FeedbackSection(
                            isLoggedIn: appState.isLoggedIn,
                            onFeedbackTap: { showFeedback = true },
                            onFeedbackListTap: { showFeedbackList = true }
                        )
                        .appCardStyle(radius: AppRadius.lg, padding: 0)
                    }
                    .padding(.horizontal, AppSpacing.lg)

                    // 账号管理
                    if appState.isLoggedIn {
                        VStack(alignment: .leading, spacing: AppSpacing.sm) {
                            AppSectionHeader(title: "账号管理")
                            VStack(spacing: 0) {
                                AppMenuRow(
                                    icon: "rectangle.portrait.and.arrow.right",
                                    iconColor: AppColor.textSecondary,
                                    title: "退出登录",
                                    showChevron: false,
                                    action: logout
                                )
                                Divider().padding(.leading, 58)
                                AppMenuRow(
                                    icon: "person.crop.circle.badge.minus",
                                    iconColor: AppColor.error,
                                    title: "注销账号",
                                    titleColor: AppColor.error,
                                    showChevron: false,
                                    action: { showDeleteAlert = true }
                                )
                            }
                            .appCardStyle(radius: AppRadius.lg, padding: 0)
                        }
                        .padding(.horizontal, AppSpacing.lg)
                    }
                }
                .padding(.top, AppSpacing.md)
                .padding(.bottom, AppSpacing.xxl)
            }
            .background(AppColor.pageBackground)
            .navigationTitle("我的")
            .navigationBarTitleDisplayMode(.inline)
            .refreshable {
                await fetchSprintConfig()
            }
            .navigationDestination(isPresented: $showFeedback) {
                FeedbackView(cardId: nil, cardContent: nil)
            }
            .navigationDestination(isPresented: $showFeedbackList) {
                FeedbackListView()
            }
            .navigationDestination(isPresented: $showAddCard) {
                AddCardView()
            }
            .navigationDestination(isPresented: $showMyCards) {
                MyCardsView()
            }
            .navigationDestination(isPresented: $showMyNotes) {
                NoteListView()
            }
            .navigationDestination(isPresented: $showIncentiveCenter) {
                IncentiveCenterView()
            }
            .navigationDestination(isPresented: $showRoadmap) {
                RoadmapView()
            }
            .navigationDestination(isPresented: $showExam) {
                ExamView()
            }
            .navigationDestination(isPresented: $showPlaza) {
                PlazaView()
            }
            .navigationDestination(isPresented: $showWrongBook) {
                WrongBookView()
            }
            .navigationDestination(isPresented: $showFavorites) {
                FavoriteListView()
            }
            .navigationDestination(isPresented: $showDecks) {
                DeckManageView()
            }
            .navigationDestination(isPresented: $showFsrsSettings) {
                SmartReviewAndFsrsView()
            }
            .navigationDestination(isPresented: $showOfflineBackup) {
                OfflineSyncAndBackupView()
            }
            .navigationDestination(isPresented: $showTutor) {
                TutorChatView()
            }
            .navigationDestination(isPresented: $showFocusTimer) {
                FocusTimerView()
            }
            .navigationDestination(isPresented: $showQuestionBank) {
                QuestionBankView()
            }
            .navigationDestination(isPresented: $showAiDiscussion) {
                AiDiscussionView()
            }
            .sheet(isPresented: $showLoginModal) {
                LoginModal(onSuccess: {
                    showLoginModal = false
                })
            }
            .alert("注销账号", isPresented: $showDeleteAlert) {
                SecureField("请输入密码", text: $deletePassword)
                Button("确认注销", role: .destructive) {
                    Task {
                        await performDeleteAccount()
                    }
                }
                Button("取消", role: .cancel) {
                    deletePassword = ""
                }
            } message: {
                Text("请输入密码以确认注销，注销后账号将无法恢复")
            }
            .alert("注销失败", isPresented: Binding(
                get: { deleteError != nil },
                set: { if !$0 { deleteError = nil } }
            )) {
                Button("知道了", role: .cancel) { deleteError = nil }
            } message: {
                Text(deleteError ?? "")
            }
        }
        .task {
            await fetchSprintConfig()
        }
    }

    // MARK: - 学习与成长

    private var growthSection: some View {
        VStack(alignment: .leading, spacing: AppSpacing.sm) {
            AppSectionHeader(title: "学习与成长")
            VStack(spacing: 0) {
                AppMenuRow(
                    icon: "trophy.fill",
                    iconColor: AppColor.gold,
                    title: "激励中心",
                    subtitle: "查看等级、成就与本周目标"
                ) {
                    if appState.isLoggedIn {
                        showIncentiveCenter = true
                    } else {
                        showLoginModal = true
                    }
                }
                Divider().padding(.leading, 58)
                ContributionSection(
                    isLoggedIn: appState.isLoggedIn,
                    onAddCardTap: {
                        if appState.isLoggedIn {
                            showAddCard = true
                        } else {
                            showLoginModal = true
                        }
                    },
                    onMyCardsTap: {
                        if appState.isLoggedIn {
                            showMyCards = true
                        } else {
                            showLoginModal = true
                        }
                    },
                    onMyNotesTap: {
                        if appState.isLoggedIn {
                            showMyNotes = true
                        } else {
                            showLoginModal = true
                        }
                    }
                )
            }
            .appCardStyle(radius: AppRadius.lg, padding: 0)
        }
    }

    private func logout() {
        appState.logout()
    }

    private func fetchSprintConfig() async {
        do {
            sprintConfig = try await apiService.getSprintConfig()
        } catch {
            sprintConfig = nil
        }
    }

    @MainActor
    private func performDeleteAccount() async {
        guard !deletePassword.isEmpty else { return }
        do {
            let response = try await APIService.shared.deleteAccount(password: deletePassword, token: appState.token)
            if response.code == 200 {
                // 注销成功：主线程退出登录
                appState.logout()
            } else {
                // 业务失败（如密码错误）：展示后端返回的错误信息
                deleteError = response.message ?? "注销失败，请稍后重试"
            }
        } catch {
            // 网络/解析失败：展示错误提示，主线程更新 @State
            deleteError = error.localizedDescription
        }
        deletePassword = ""
    }
}

// 冲刺卡片（兼容符号保留，当前页面不再展示；使用统一卡片容器）
struct SprintCard: View {
    let config: SprintConfig

    var body: some View {
        VStack(spacing: 12) {
            HStack {
                Text(config.examName ?? "")
                    .font(.system(size: 18, weight: .bold))
                    .foregroundColor(.white)
                Spacer()
                Text("考试日期：\(config.examDate ?? "")")
                    .font(.system(size: 12))
                    .foregroundColor(.white.opacity(0.7))
            }
            HStack(spacing: 8) {
                Text("\(config.daysRemaining ?? 0)")
                    .font(.system(size: 48, weight: .bold))
                    .foregroundColor(.white)
                Text("天")
                    .font(.system(size: 14))
                    .foregroundColor(.white.opacity(0.8))
            }
            Text("坚持复习，冲刺成功！")
                .font(.system(size: 14))
                .foregroundColor(.white.opacity(0.9))
        }
        .padding(AppSpacing.xl)
        .frame(maxWidth: .infinity)
        .background(
            LinearGradient(
                colors: [AppColor.primary, AppColor.primaryGradientEnd],
                startPoint: .topLeading,
                endPoint: .bottomTrailing
            )
        )
        .clipShape(RoundedRectangle(cornerRadius: AppRadius.lg, style: .continuous))
        .padding(.horizontal, AppSpacing.lg)
    }
}

// 用户卡片
struct UserCard: View {
    let isLoggedIn: Bool
    let userInfo: UserInfo?
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: AppSpacing.lg) {
                ZStack {
                    Circle()
                        .fill(isLoggedIn
                              ? LinearGradient(colors: [AppColor.primary, AppColor.primaryGradientEnd],
                                               startPoint: .topLeading, endPoint: .bottomTrailing)
                              : LinearGradient(colors: [AppColor.divider, AppColor.divider],
                                               startPoint: .topLeading, endPoint: .bottomTrailing))
                        .frame(width: 60, height: 60)

                    if isLoggedIn {
                        Text(String(userInfo?.nickname.prefix(1) ?? "U"))
                            .font(.system(size: 20, weight: .bold))
                            .foregroundColor(.white)
                    } else {
                        Image(systemName: "person.fill")
                            .font(.system(size: 24))
                            .foregroundColor(.white)
                    }
                }

                VStack(alignment: .leading, spacing: 4) {
                    Text(isLoggedIn ? (userInfo?.nickname ?? "") : "游客模式")
                        .font(.system(size: 18, weight: .bold))
                        .foregroundColor(AppColor.textPrimary)
                    Text(isLoggedIn ? "已登录" : "点击登录保存学习进度")
                        .font(.system(size: 12))
                        .foregroundColor(AppColor.textSecondary)
                }

                Spacer()

                if !isLoggedIn {
                    Image(systemName: "chevron.right")
                        .font(.system(size: 14, weight: .semibold))
                        .foregroundColor(AppColor.disabledText)
                }
            }
            .appCardStyle(radius: AppRadius.lg, padding: AppSpacing.lg)
        }
        .buttonStyle(.plain)
    }
}

// 统计网格（兼容符号保留）
struct StatsGrid: View {
    let learned: Int
    let mastered: Int
    let review: Int
    let onTap: (String) -> Void

    var body: some View {
        HStack(spacing: AppSpacing.md) {
            StatItem(value: learned, label: "已学习", color: AppColor.info, onTap: { onTap("learned") })
            StatItem(value: mastered, label: "已掌握", color: AppColor.success, onTap: { onTap("mastered") })
            StatItem(value: review, label: "待复习", color: AppColor.warning, onTap: { onTap("review") })
        }
    }
}

struct StatItem: View {
    let value: Int
    let label: String
    let color: Color
    let onTap: () -> Void

    var body: some View {
        Button(action: onTap) {
            VStack(spacing: 6) {
                Text("\(value)")
                    .font(.system(size: 22, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundColor(color)
                Text(label)
                    .font(.system(size: 12))
                    .foregroundColor(AppColor.textSecondary)
            }
            .frame(maxWidth: .infinity)
            .appCardStyle(radius: AppRadius.md, padding: 12)
        }
        .buttonStyle(.plain)
    }
}

// 设置区域
struct SettingsSection: View {
    @EnvironmentObject var appState: AppState
    @State private var notificationEnabled: Bool = NotificationPreferences.shared.reminderEnabled
    @State private var soundEnabled: Bool = UserDefaults.standard.bool(forKey: AppKey.sound)
    #if DEBUG
    @State private var selectedEnv: String = EnvConfig.current == .production ? "production" : "development"
    #endif

    var body: some View {
        VStack(spacing: 0) {
            AppMenuRow(
                icon: "bell.badge",
                iconColor: AppColor.primary,
                title: "学习提醒",
                trailing: AnyView(
                    Toggle("", isOn: Binding(
                        get: { notificationEnabled },
                        set: { _ in
                            notificationEnabled.toggle()
                            let prefs = NotificationPreferences.shared
                            prefs.reminderEnabled = notificationEnabled
                            prefs.syncLocalNotification()

                            if notificationEnabled {
                                Task {
                                    let granted = await NotificationService.shared.requestAuthorization()
                                    await MainActor.run {
                                        appState.notificationPermissionGranted = granted
                                        if !granted {
                                            notificationEnabled = false
                                            prefs.reminderEnabled = false
                                            prefs.syncLocalNotification()
                                        }
                                    }
                                }
                            }
                        }
                    ))
                    .labelsHidden()
                    .tint(AppColor.primary)
                ),
                showChevron: false,
                action: {}
            )
            Divider().padding(.leading, 58)

            AppMenuRow(
                icon: "speaker.wave.2.fill",
                iconColor: AppColor.warning,
                title: "音效",
                trailing: AnyView(
                    Toggle("", isOn: Binding(
                        get: { soundEnabled },
                        set: { _ in
                            soundEnabled.toggle()
                            UserDefaults.standard.set(soundEnabled, forKey: AppKey.sound)
                        }
                    ))
                    .labelsHidden()
                    .tint(AppColor.primary)
                ),
                showChevron: false,
                action: {}
            )

#if DEBUG
            Divider().padding(.leading, 58)
            AppMenuRow(
                icon: "gearshape.2",
                iconColor: AppColor.textSecondary,
                title: "环境切换",
                trailing: AnyView(
                    Picker("", selection: Binding(
                        get: { selectedEnv },
                        set: { newValue in
                            selectedEnv = newValue
                            EnvConfig.current = newValue == "production" ? .production : .development
                        }
                    )) {
                        Text("开发").tag("development")
                        Text("生产").tag("production")
                    }
                    .pickerStyle(.segmented)
                    .frame(width: 120)
                ),
                showChevron: false,
                action: {}
            )
#endif

            Divider().padding(.leading, 58)
            AppMenuRow(
                icon: "trash",
                iconColor: AppColor.textSecondary,
                title: "清除缓存",
                subtitle: "0 KB",
                showChevron: false,
                action: {}
            )
        }
    }
}

struct SettingItem: View {
    let label: String
    let isOn: Bool
    let onChange: () -> Void

    var body: some View {
        HStack {
            Text(label)
                .font(.system(size: 14))
                .foregroundColor(AppColor.textPrimary)
            Spacer()
            Toggle("", isOn: Binding(get: { isOn }, set: { _ in onChange() }))
                .labelsHidden()
                .tint(AppColor.primary)
        }
        .appCardStyle(radius: AppRadius.md, padding: 12)
    }
}

// 知识贡献区域
struct ContributionSection: View {
    let isLoggedIn: Bool
    let onAddCardTap: () -> Void
    let onMyCardsTap: () -> Void
    let onMyNotesTap: () -> Void

    var body: some View {
        Group {
            AppMenuRow(
                icon: "square.and.pencil",
                iconColor: AppColor.success,
                title: "添加卡片",
                subtitle: "贡献知识"
            ) {
                onAddCardTap()
            }
            if isLoggedIn {
                Divider().padding(.leading, 58)
                AppMenuRow(
                    icon: "rectangular.stack.fill",
                    iconColor: AppColor.primary,
                    title: "我的卡片",
                    action: onMyCardsTap
                )
                Divider().padding(.leading, 58)
                AppMenuRow(
                    icon: "note.text",
                    iconColor: AppColor.info,
                    title: "我的笔记",
                    action: onMyNotesTap
                )
            }
        }
    }
}

// 反馈区域
struct FeedbackSection: View {
    let isLoggedIn: Bool
    let onFeedbackTap: () -> Void
    let onFeedbackListTap: () -> Void

    var body: some View {
        Group {
            AppMenuRow(
                icon: "envelope.open.fill",
                iconColor: AppColor.primary,
                title: "提交反馈",
                action: onFeedbackTap
            )
            if isLoggedIn {
                Divider().padding(.leading, 58)
                AppMenuRow(
                    icon: "text.badge.checkmark",
                    iconColor: AppColor.success,
                    title: "我的反馈记录",
                    action: onFeedbackListTap
                )
            }
        }
    }
}
