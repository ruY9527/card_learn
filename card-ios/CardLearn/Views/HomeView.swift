import SwiftUI

struct HomeView: View {
    @EnvironmentObject var appState: AppState
    @State private var majorList: [Major] = []
    @State private var subjectList: [Subject] = []
    @State private var recommendCards: [Card] = []
    @State private var sprintConfig: SprintConfig?
    @State private var countdownDays: Int = 0
    @State private var countdownText: String = ""
    @State private var isLoading: Bool = false
    @State private var isLoadingSubjects: Bool = false
    @State private var initialized: Bool = false // 是否已初始化

    @State private var showStudy: Bool = false
    @State private var selectedSubject: Subject?
    @State private var showCardDetail: Bool = false
    @State private var selectedCard: Card?
    @State private var showRoadmap: Bool = false
    @State private var showExam: Bool = false
    @State private var showPlaza: Bool = false
    @State private var showWrongBook: Bool = false
    @State private var showFavorites: Bool = false
    @State private var showDecks: Bool = false
    @State private var showChapters: Bool = false
    @State private var showQuiz: Bool = false
    @State private var showTutor: Bool = false
    @State private var showSprintRisk: Bool = false
    @State private var showFocusTimer: Bool = false
    @State private var showSearch: Bool = false
    @State private var showBriefing: Bool = false
    @State private var showGraph: Bool = false
    @State private var showAudio: Bool = false
    @State private var showQuestionBank: Bool = false
    @State private var showAiDiscussion: Bool = false

    private let apiService = CardApiService.shared

    private var selectedMajorName: String {
        if let selected = majorList.first(where: { $0.majorId == appState.selectedMajorId }) {
            return selected.majorName
        }
        return majorList.first?.majorName ?? "请选择专业"
    }

    private var columns: [GridItem] {
        [GridItem(.flexible(), spacing: 12), GridItem(.flexible(), spacing: 12)]
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: AppSpacing.lg) {
                    // Hero 考研倒计时
                    if countdownDays > 0 || (sprintConfig?.enabled ?? false) {
                        CountdownBar(
                            days: countdownDays,
                            text: countdownText,
                            examName: sprintConfig?.examName ?? "距离考研还有"
                        )
                    }

                    // 我的科目 + 专业切换胶囊
                    VStack(alignment: .leading, spacing: AppSpacing.md) {
                        HStack {
                            Text("我的科目")
                                .font(.system(size: 18, weight: .bold))
                                .foregroundColor(AppColor.textPrimary)

                            Spacer()

                            Menu {
                                ForEach(majorList) { major in
                                    Button(action: {
                                        selectMajor(major)
                                    }) {
                                        HStack {
                                            Text(major.majorName)
                                            if appState.selectedMajorId == major.majorId {
                                                Image(systemName: "checkmark")
                                            }
                                        }
                                    }
                                }
                            } label: {
                                HStack(spacing: 5) {
                                    Image(systemName: "graduationcap.fill")
                                    Text(selectedMajorName)
                                        .lineLimit(1)
                                    Image(systemName: "chevron.up.chevron.down")
                                }
                                .font(.system(size: 13, weight: .medium))
                                .foregroundColor(AppColor.primary)
                                .padding(.horizontal, 12)
                                .padding(.vertical, 7)
                                .background(AppColor.primarySoft)
                                .clipShape(Capsule())
                            }
                        }

                        // 科目网格
                        if appState.selectedMajorId != nil {
                            if isLoadingSubjects {
                                HStack {
                                    Spacer()
                                    ProgressView("加载科目中...")
                                        .font(.system(size: 14))
                                        .foregroundColor(AppColor.textSecondary)
                                    Spacer()
                                }
                                .padding(.vertical, 32)
                            } else if subjectList.isEmpty {
                                AppEmptyStateView(
                                    icon: "book.closed.stack",
                                    title: "该专业暂无科目数据",
                                    subtitle: "切换专业或下拉刷新试试"
                                )
                            } else {
                                LazyVGrid(columns: columns, spacing: 12) {
                                    ForEach(subjectList) { subject in
                                        Button {
                                            selectedSubject = subject
                                            showStudy = true
                                        } label: {
                                            SubjectItem(subject: subject)
                                        }
                                        .buttonStyle(.plain)
                                    }
                                }
                            }
                        }
                    }
                    .padding(.horizontal, AppSpacing.lg)

                    // v2.7+ 备考工具入口（全端对齐）
                    VStack(alignment: .leading, spacing: AppSpacing.sm) {
                        AppSectionHeader(title: "备考工具", subtitle: "路线 · 刷题 · 错题 · 广场")
                        VStack(spacing: 0) {
                            AppMenuRow(icon: "sun.max.fill", iconColor: AppColor.warning, title: "今日晨报与诊断", subtitle: "备考就绪度 · 阶段战报 · 智能筛卡") {
                                showBriefing = true
                            }
                            Divider().padding(.leading, 58)
                            AppMenuRow(icon: "calendar.badge.clock", title: "备考路线图", subtitle: "今日任务与周里程碑") {
                                showRoadmap = true
                            }
                            Divider().padding(.leading, 58)
                            AppMenuRow(icon: "list.bullet.indent", iconColor: AppColor.info, title: "章节学习", subtitle: "按章掌握度与章节快测") {
                                showChapters = true
                            }
                            Divider().padding(.leading, 58)
                            AppMenuRow(icon: "timer", iconColor: AppColor.success, title: "冲刺快测", subtitle: "薄弱优先 · 章节专项 · 诊断报告") {
                                showQuiz = true
                            }
                            Divider().padding(.leading, 58)
                            AppMenuRow(icon: "checklist", iconColor: AppColor.primary, title: "统一题库刷题", subtitle: "历年真题 · 假会预警 · 双向溯源") {
                                showQuestionBank = true
                            }
                            Divider().padding(.leading, 58)
                            AppMenuRow(icon: "doc.text.fill", title: "真题模考", subtitle: "限时答题 · 断点续考 · 错题回流") {
                                showExam = true
                            }
                            Divider().padding(.leading, 58)
                            AppMenuRow(icon: "xmark.circle.fill", iconColor: AppColor.error, title: "错题本", subtitle: "连错排序 · 批量移出 · 周报导出") {
                                showWrongBook = true
                            }
                            Divider().padding(.leading, 58)
                            AppMenuRow(icon: "star.fill", iconColor: AppColor.gold, title: "我的收藏", subtitle: "重点备注 · 打包专项卡组") {
                                showFavorites = true
                            }
                            Divider().padding(.leading, 58)
                            AppMenuRow(icon: "rectangle.stack.badge.plus", iconColor: AppColor.primary, title: "自定义卡组", subtitle: "创建管理 · 分享码克隆 · 导入导出") {
                                showDecks = true
                            }
                            Divider().padding(.leading, 58)
                            AppMenuRow(icon: "square.stack.3d.up", title: "卡组广场", subtitle: "共享卡组与研友自习室") {
                                showPlaza = true
                            }
                        }
                        .appCardStyle(radius: AppRadius.lg, padding: 0)
                    }
                    .padding(.horizontal, AppSpacing.lg)

                    // AI 与效率进阶工具
                    VStack(alignment: .leading, spacing: AppSpacing.sm) {
                        AppSectionHeader(title: "AI 与效率工具", subtitle: "私教 · 冲刺 · 图谱 · 听背")
                        VStack(spacing: 0) {
                            AppMenuRow(icon: "bubble.left.and.text.bubble.right.fill", iconColor: AppColor.primary, title: "AI 私教", subtitle: "多轮追问与知识引用解答") {
                                showTutor = true
                            }
                            Divider().padding(.leading, 58)
                            AppMenuRow(icon: "person.2.wave.2.fill", iconColor: AppColor.info, title: "AI 圆桌与擂台", subtitle: "多模型辩论 · 共识总结 · 并排对比") {
                                showAiDiscussion = true
                            }
                            Divider().padding(.leading, 58)
                            AppMenuRow(icon: "flame.fill", iconColor: AppColor.error, title: "考前冲刺", subtitle: "高危遗忘预测与速查讲义") {
                                showSprintRisk = true
                            }
                            Divider().padding(.leading, 58)
                            AppMenuRow(icon: "stopwatch.fill", iconColor: AppColor.success, title: "番茄专注", subtitle: "沉浸计时与专注经验奖励") {
                                showFocusTimer = true
                            }
                            Divider().padding(.leading, 58)
                            AppMenuRow(icon: "headphones", iconColor: AppColor.info, title: "语音听背", subtitle: "待复习卡片随身朗读") {
                                showAudio = true
                            }
                            Divider().padding(.leading, 58)
                            AppMenuRow(icon: "point.3.connected.trianglepath.dotted", iconColor: AppColor.warning, title: "知识图谱", subtitle: "知识点关联与语义向量") {
                                showGraph = true
                            }
                        }
                        .appCardStyle(radius: AppRadius.lg, padding: 0)
                    }
                    .padding(.horizontal, AppSpacing.lg)

                    // 今日推荐
                    VStack(spacing: AppSpacing.md) {
                        AppSectionHeader(title: "今日推荐", subtitle: "精选高频考点")

                        if !recommendCards.isEmpty {
                            LazyVStack(spacing: 12) {
                                ForEach(recommendCards) { card in
                                    Button {
                                        selectedCard = card
                                        showCardDetail = true
                                    } label: {
                                        RecommendCardItem(card: card)
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                            .padding(.horizontal, AppSpacing.lg)
                        } else {
                            AppEmptyStateView(
                                icon: "sparkles",
                                title: "暂无推荐卡片",
                                subtitle: "切换专业或下拉刷新试试"
                            )
                        }
                    }
                }
                .padding(.top, AppSpacing.sm)
                .padding(.bottom, AppSpacing.xl)
            }
            .background(AppColor.pageBackground)
            .navigationTitle("408 卡片")
            .navigationBarTitleDisplayMode(.large)
            .toolbar {
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button {
                        showSearch = true
                    } label: {
                        Image(systemName: "magnifyingglass")
                    }
                }
            }
            .refreshable {
                // 等待刷新真正完成后再结束下拉动画
                await refreshData()
            }
            .navigationDestination(isPresented: $showStudy) {
                if let subject = selectedSubject {
                    StudyView(subjectId: subject.subjectId, subjectName: subject.subjectName)
                }
            }
            .navigationDestination(isPresented: $showCardDetail) {
                if let card = selectedCard {
                    CardDetailView(
                        cardList: [card],
                        currentIndex: 0,
                        subjectId: card.subjectId,
                        subjectName: card.subjectName ?? "知识点卡片"
                    )
                }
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
            .navigationDestination(isPresented: $showChapters) {
                ChapterTreeView()
            }
            .navigationDestination(isPresented: $showQuiz) {
                QuizView()
            }
            .navigationDestination(isPresented: $showTutor) {
                TutorChatView()
            }
            .navigationDestination(isPresented: $showSprintRisk) {
                SprintRiskView()
            }
            .navigationDestination(isPresented: $showFocusTimer) {
                FocusTimerView()
            }
            .navigationDestination(isPresented: $showSearch) {
                UnifiedSearchView()
            }
            .navigationDestination(isPresented: $showBriefing) {
                BriefingAndReadinessView()
            }
            .navigationDestination(isPresented: $showGraph) {
                KnowledgeGraphView()
            }
            .navigationDestination(isPresented: $showAudio) {
                AudioPlaylistView()
            }
            .navigationDestination(isPresented: $showQuestionBank) {
                QuestionBankView()
            }
            .navigationDestination(isPresented: $showAiDiscussion) {
                AiDiscussionView()
            }
        }
        .onAppear {
            if !initialized {
                initializePage()
            } else {
                // 已初始化，恢复用户之前选择的专业
                restoreSelectedMajor()
            }
        }
    }

    // 初始化页面（只在第一次onAppear时调用）
    private func initializePage() {
        Task {
            isLoading = true
            initialized = true

            // 获取冲刺配置
            do {
                sprintConfig = try await apiService.getSprintConfig()
                if let config = sprintConfig, config.enabled, !(config.isExpired ?? true) {
                    countdownDays = config.daysRemaining ?? 0
                    countdownText = getCountdownText(days: countdownDays)
                } else {
                    calculateDefaultCountdown()
                }
            } catch {
                calculateDefaultCountdown()
            }

            // 获取专业列表
            do {
                majorList = try await apiService.getMajorList()

                // 尝试恢复用户之前选择的专业
                if let savedMajorId = appState.selectedMajorId {
                    // 检查保存的专业是否在列表中
                    let majorExists = majorList.contains { $0.majorId == savedMajorId }
                    if majorExists {
                        await fetchSubjects(majorId: savedMajorId)
                        await fetchRecommendCards(majorId: savedMajorId)
                    } else {
                        // 如果保存的专业不存在，加载第一个专业并保存
                        loadFirstMajor()
                    }
                } else {
                    // 没有保存的专业，加载第一个专业并保存
                    loadFirstMajor()
                }
            } catch {
                majorList = []
            }

            isLoading = false
        }
    }

    // 加载第一个专业
    private func loadFirstMajor() {
        if let firstMajor = majorList.first {
            appState.saveSelectedMajor(majorId: firstMajor.majorId, majorName: firstMajor.majorName)
            Task {
                await fetchSubjects(majorId: firstMajor.majorId)
                await fetchRecommendCards(majorId: firstMajor.majorId)
            }
        }
    }

    // 恢复用户选择的专业
    private func restoreSelectedMajor() {
        // 更新冲刺配置
        Task {
            do {
                sprintConfig = try await apiService.getSprintConfig()
                if let config = sprintConfig, config.enabled, !(config.isExpired ?? true) {
                    countdownDays = config.daysRemaining ?? 0
                    countdownText = getCountdownText(days: countdownDays)
                } else {
                    calculateDefaultCountdown()
                }
            } catch {
                calculateDefaultCountdown()
            }
        }

        // 如果有保存的专业且与当前显示不同，重新加载
        if let savedMajorId = appState.selectedMajorId {
            let needsReload = subjectList.isEmpty ||
                majorList.first(where: { $0.majorId == savedMajorId })?.majorId != savedMajorId

            if needsReload {
                Task {
                    await fetchSubjects(majorId: savedMajorId)
                    await fetchRecommendCards(majorId: savedMajorId)
                }
            }
        }
    }

    // 刷新数据（下拉刷新时调用）
    // 改为 async 并去掉内部 Task 包装：.refreshable 会真正等待全部请求结束再收起动画
    @MainActor
    private func refreshData() async {
        // 更新冲刺配置
        do {
            sprintConfig = try await apiService.getSprintConfig()
            if let config = sprintConfig, config.enabled, !(config.isExpired ?? true) {
                countdownDays = config.daysRemaining ?? 0
                countdownText = getCountdownText(days: countdownDays)
            } else {
                calculateDefaultCountdown()
            }
        } catch {
            calculateDefaultCountdown()
        }

        // 重新获取专业列表
        do {
            majorList = try await apiService.getMajorList()

            // 恢复之前选择的专业
            if let savedMajorId = appState.selectedMajorId {
                let majorExists = majorList.contains { $0.majorId == savedMajorId }
                if majorExists {
                    await fetchSubjects(majorId: savedMajorId)
                    await fetchRecommendCards(majorId: savedMajorId)
                } else {
                    await loadFirstMajorAsync()
                }
            } else if majorList.first != nil {
                await loadFirstMajorAsync()
            }
        } catch {
            majorList = []
        }
    }

    /// refreshData 专用：加载第一个专业并等待其子请求完成（原 loadFirstMajor 内部另起 Task 无法被 await）
    @MainActor
    private func loadFirstMajorAsync() async {
        if let firstMajor = majorList.first {
            appState.saveSelectedMajor(majorId: firstMajor.majorId, majorName: firstMajor.majorName)
            await fetchSubjects(majorId: firstMajor.majorId)
            await fetchRecommendCards(majorId: firstMajor.majorId)
        }
    }

    private func fetchSubjects(majorId: Int) async {
        isLoadingSubjects = true
        do {
            subjectList = try await apiService.getSubjectList(majorId: majorId)
        } catch {
            subjectList = []
        }
        isLoadingSubjects = false
    }

    private func fetchRecommendCards(majorId: Int) async {
        do {
            recommendCards = try await apiService.getRecommendCards(majorId: majorId)
        } catch {
            recommendCards = []
        }
    }

    private func selectMajor(_ major: Major) {
        // 保存用户选择的专业
        appState.saveSelectedMajor(majorId: major.majorId, majorName: major.majorName)

        subjectList = []
        recommendCards = []

        Task {
            await fetchSubjects(majorId: major.majorId)
            await fetchRecommendCards(majorId: major.majorId)
        }
    }

    private func calculateDefaultCountdown() {
        let now = Date()
        let currentYear = Calendar.current.component(.year, from: now)
        guard let examDate = Calendar.current.date(from: DateComponents(year: currentYear, month: 12, day: 21)) else {
            countdownDays = 0
            countdownText = ""
            sprintConfig = SprintConfig(enabled: false, examName: nil, examDate: nil, daysRemaining: nil, isExpired: true)
            return
        }
        let diffDays = Calendar.current.dateComponents([.day], from: now, to: examDate).day ?? 0

        countdownDays = max(diffDays, 0)
        countdownText = getCountdownText(days: countdownDays)

        sprintConfig = SprintConfig(
            enabled: false,
            examName: nil,
            examDate: nil,
            daysRemaining: nil,
            isExpired: true
        )
    }

    private func getCountdownText(days: Int) -> String {
        if days > 365 { return "备战考研" }
        if days > 100 { return "冲刺阶段" }
        if days > 30 { return "考前冲刺" }
        if days > 7 { return "最后冲刺" }
        if days > 0 { return "考前一周" }
        return "考试进行中"
    }
}

// 倒计时组件
struct CountdownBar: View {
    let days: Int
    let text: String
    let examName: String

    var body: some View {
        ZStack(alignment: .topTrailing) {
            LinearGradient(
                colors: [AppColor.primary, AppColor.primaryGradientEnd],
                startPoint: .topLeading,
                endPoint: .bottomTrailing
            )

            // 装饰光晕
            Circle()
                .fill(Color.white.opacity(0.08))
                .frame(width: 150, height: 150)
                .offset(x: 40, y: -50)

            HStack(alignment: .center, spacing: AppSpacing.md) {
                VStack(alignment: .leading, spacing: 6) {
                    Text(text)
                        .font(.system(size: 11, weight: .medium))
                        .foregroundColor(.white.opacity(0.85))
                        .padding(.horizontal, 10)
                        .padding(.vertical, 4)
                        .background(Color.white.opacity(0.18))
                        .clipShape(Capsule())

                    Text(examName == "距离考研还有" ? "考研倒计时" : examName)
                        .font(.system(size: 17, weight: .bold))
                        .foregroundColor(.white)

                    Text("每天进步一点点，坚持就是胜利")
                        .font(.system(size: 12))
                        .foregroundColor(.white.opacity(0.75))
                }

                Spacer(minLength: AppSpacing.sm)

                HStack(alignment: .firstTextBaseline, spacing: 3) {
                    Text("\(days)")
                        .font(.system(size: 40, weight: .bold, design: .rounded))
                        .monospacedDigit()
                        .foregroundColor(.white)
                    Text("天")
                        .font(.system(size: 14, weight: .medium))
                        .foregroundColor(.white.opacity(0.85))
                }
            }
            .padding(AppSpacing.xl)
        }
        .frame(height: 140)
        .clipShape(RoundedRectangle(cornerRadius: AppRadius.xl, style: .continuous))
        .shadow(color: AppColor.primary.opacity(0.2), radius: 14, x: 0, y: 6)
        .padding(.horizontal, AppSpacing.lg)
    }
}

// 科目项目组件
struct SubjectItem: View {
    let subject: Subject

    private var theme: (icon: String, color: Color) {
        SubjectVisualTheme.theme(for: subject.subjectName)
    }

    var body: some View {
        VStack(alignment: .leading, spacing: AppSpacing.md) {
            HStack(alignment: .top) {
                ZStack {
                    RoundedRectangle(cornerRadius: 10, style: .continuous)
                        .fill(theme.color.opacity(0.14))
                    Image(systemName: theme.icon)
                        .font(.system(size: 18, weight: .semibold))
                        .foregroundColor(theme.color)
                }
                .frame(width: 38, height: 38)

                Spacer()

                Image(systemName: "arrow.up.right")
                    .font(.system(size: 12, weight: .medium))
                    .foregroundColor(AppColor.disabledText)
            }

            VStack(alignment: .leading, spacing: 3) {
                Text(subject.subjectName)
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundColor(AppColor.textPrimary)
                    .lineLimit(2)
                    .multilineTextAlignment(.leading)
                    .frame(maxWidth: .infinity, alignment: .leading)

                Text("进入学习")
                    .font(.system(size: 11))
                    .foregroundColor(AppColor.textSecondary)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .appCardStyle(radius: AppRadius.lg, padding: 14)
        .scaleEffect(1.0)
    }
}

// 推荐卡片组件
struct RecommendCardItem: View {
    let card: Card

    private var theme: (icon: String, color: Color) {
        SubjectVisualTheme.theme(for: card.subjectName ?? "")
    }

    var body: some View {
        VStack(alignment: .leading, spacing: AppSpacing.md) {
            HStack {
                HStack(spacing: 4) {
                    Image(systemName: theme.icon)
                    Text(card.subjectName ?? "")
                    Spacer()
                }
                .font(.system(size: 11, weight: .medium))
                .foregroundColor(theme.color)
                .padding(.horizontal, 8)
                .padding(.vertical, 4)
                .background(theme.color.opacity(0.12))
                .clipShape(Capsule())

                Spacer()

                HStack(spacing: 3) {
                    ForEach(0..<5, id: \.self) { index in
                        Circle()
                            .frame(width: 5, height: 5)
                            .foregroundColor(index < (card.difficultyLevel ?? 1) ? theme.color : AppColor.divider)
                    }
                }
            }

            Text(card.frontContent)
                .font(.system(size: 15, weight: .medium))
                .foregroundColor(AppColor.textPrimary)
                .lineSpacing(4)
                .lineLimit(3)

            HStack {
                Text("点击查看答案")
                    .font(.system(size: 12, weight: .medium))
                    .foregroundColor(AppColor.primary)

                Spacer()

                Image(systemName: "chevron.right")
                    .font(.system(size: 12, weight: .medium))
                    .foregroundColor(AppColor.primary)
            }
        }
        .appCardStyle(radius: AppRadius.lg, padding: AppSpacing.lg)
    }
}
