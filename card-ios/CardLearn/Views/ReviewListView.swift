import SwiftUI

/// 复习计划列表页面
struct ReviewListView: View {
    @EnvironmentObject var appState: AppState
    @State private var reviewPlans: [ReviewPlanResponse] = []
    @State private var isLoading = false
    @State private var errorMessage: String?
    @State private var selectedCard: ReviewPlanResponse?
    @State private var showHistorySheet = false
    @State private var historyCardId: Int?
    @State private var studyHistory: [StudyHistoryRecordItem] = []
    @State private var isLoadingHistory = false

    // FSRS 记忆算法概览与单卡间隔预览（v2.7）
    @State private var fsrsSettings: V2FsrsSettingsVO?
    @State private var fsrsForecast: V2FsrsForecastVO?
    @State private var fsrsPreviewByCard: [Int: V2FsrsCardPreviewVO] = [:]
    @State private var showFsrsSettings = false

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                if isLoading && reviewPlans.isEmpty {
                    LoadingSection()
                } else if reviewPlans.isEmpty {
                    emptyState
                } else {
                    planList
                }
            }
            .background(AppColor.pageBackground)
            .navigationTitle("复习计划")
            .navigationBarTitleDisplayMode(.inline)
            .refreshable {
                await loadReviewPlan()
            }
            .sheet(isPresented: $showHistorySheet) {
                if let cardId = historyCardId {
                    studyHistorySheet(cardId: cardId)
                }
            }
            .sheet(item: $selectedCard) { card in
                ReviewCardDetailView(
                    card: card,
                    userId: appState.userInfo?.userId,
                    onDismiss: { selectedCard = nil }
                )
            }
            .navigationDestination(isPresented: $showFsrsSettings) {
                SmartReviewAndFsrsView()
            }
        }
        .task {
            await loadReviewPlan()
        }
    }

    // MARK: - 空状态

    private var emptyState: some View {
        AppEmptyStateView(
            icon: "checkmark.seal.fill",
            iconColor: AppColor.success,
            title: "暂无待复习卡片",
            subtitle: "今日卡片都已复习完毕，继续保持！"
        )
    }

    // MARK: - 计划列表

    private var planList: some View {
        ScrollView {
            LazyVStack(spacing: 12) {
                // FSRS 记忆算法概览（保留率与未来负荷）
                fsrsOverviewCard

                // 概览卡片
                overviewCard

                // 按日期分组
                ForEach(groupedPlans.keys.sorted(), id: \.self) { date in
                    Section(header: dateHeader(date)) {
                        ForEach(groupedPlans[date] ?? []) { plan in
                            ReviewPlanCard(
                                plan: plan,
                                onTap: {
                                    selectedCard = plan
                                },
                                onHistoryTap: {
                                    historyCardId = plan.cardId
                                    showHistorySheet = true
                                    Task { await loadStudyHistory(cardId: plan.cardId) }
                                }
                            )
                        }
                    }
                }
            }
            .padding(.horizontal, AppSpacing.lg)
            .padding(.bottom, AppSpacing.xl)
        }
    }

    // MARK: - 概览卡片

    private var overviewCard: some View {
        VStack(spacing: 14) {
            HStack(spacing: 20) {
                VStack(spacing: 4) {
                    Text("\(reviewPlans.count)")
                        .font(.system(size: 28, weight: .bold, design: .rounded))
                        .monospacedDigit()
                        .foregroundColor(AppColor.primary)
                    Text("待复习")
                        .font(.system(size: 12))
                        .foregroundColor(AppColor.textSecondary)
                }
                .frame(maxWidth: .infinity)

                Divider()
                    .frame(height: 40)

                VStack(spacing: 4) {
                    Text(todayCount)
                        .font(.system(size: 28, weight: .bold, design: .rounded))
                        .monospacedDigit()
                        .foregroundColor(AppColor.warning)
                    Text("今日")
                        .font(.system(size: 12))
                        .foregroundColor(AppColor.textSecondary)
                }
                .frame(maxWidth: .infinity)
            }

            Button {
                if let first = reviewPlans.first {
                    selectedCard = first
                }
            } label: {
                HStack(spacing: 8) {
                    Image(systemName: "clock.arrow.circlepath")
                    Text("开始复习（共 \(reviewPlans.count) 张）")
                }
                .font(.system(size: 15, weight: .semibold))
                .foregroundColor(.white)
                .frame(maxWidth: .infinity)
                .frame(height: 46)
                .background(
                    LinearGradient(
                        colors: [AppColor.primary, AppColor.primaryGradientEnd],
                        startPoint: .leading,
                        endPoint: .trailing
                    )
                )
                .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
            }
            .buttonStyle(.plain)
            .disabled(reviewPlans.isEmpty)
        }
        .appCardStyle()
    }

    // MARK: - FSRS 概览卡片

    private var fsrsOverviewCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Image(systemName: "brain.head.profile")
                    .foregroundColor(AppColor.primary)
                Text("FSRS 记忆算法")
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundColor(AppColor.textPrimary)
                Spacer()
                if let algo = fsrsSettings?.schedulerAlgorithm, !algo.isEmpty {
                    Text(algo)
                        .font(.system(size: 11, weight: .semibold))
                        .foregroundColor(AppColor.primary)
                        .padding(.horizontal, 8)
                        .padding(.vertical, 3)
                        .background(AppColor.primarySoft)
                        .clipShape(Capsule())
                }
                Button("设置") {
                    showFsrsSettings = true
                }
                .font(.system(size: 12, weight: .semibold))
                .foregroundColor(AppColor.primary)
            }

            HStack(spacing: AppSpacing.md) {
                fsrsMetric(title: "目标保留率", value: formatRetention(fsrsSettings?.desiredRetention))
                fsrsMetric(title: "日均到期", value: formatDailyDue(fsrsForecast?.avgDailyDue))
                fsrsMetric(title: "追踪卡片", value: "\(fsrsForecast?.totalTrackedCards ?? 0)")
            }

            if let preview = fsrsPreviewByCard[reviewPlans.first?.cardId ?? -1] {
                HStack(spacing: 6) {
                    Text("当前卡保留率 \(formatRetention(preview.currentRetrievabilityPercent))")
                    if let good = preview.options.first(where: { $0.grade == 3 }) {
                        Text("· Good 间隔 \(good.intervalDays) 天")
                    }
                }
                .font(.system(size: 11))
                .foregroundColor(AppColor.textSecondary)
            }
        }
        .appCardStyle()
    }

    private func fsrsMetric(title: String, value: String) -> some View {
        VStack(spacing: 3) {
            Text(value)
                .font(.system(size: 16, weight: .bold, design: .rounded))
                .foregroundColor(AppColor.primary)
            Text(title)
                .font(.system(size: 10))
                .foregroundColor(AppColor.textSecondary)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 8)
        .background(AppColor.subtleBackground)
        .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))
    }

    private func formatRetention(_ value: Double?) -> String {
        guard let value = value else { return "--" }
        return value <= 1.0 ? String(format: "%.0f%%", value * 100) : String(format: "%.0f%%", value)
    }

    private func formatDailyDue(_ value: Double?) -> String {
        guard let value = value else { return "0" }
        return String(format: "%.1f", value)
    }

    @MainActor
    private func loadFsrsOverview() async {
        guard !appState.token.isEmpty else { return }
        let token = appState.token
        async let settingsTask = V2ApiService.shared.fsrsSettings(token: token)
        async let forecastTask = V2ApiService.shared.fsrsForecast(days: 14, token: token)
        do {
            fsrsSettings = try await settingsTask
            fsrsForecast = try await forecastTask
        } catch {
            // FSRS 概览失败时保持页面主流程可用
        }
        for plan in reviewPlans.prefix(3) {
            if let preview = try? await V2ApiService.shared.fsrsPreview(cardId: plan.cardId, token: token) {
                fsrsPreviewByCard[plan.cardId] = preview
            }
        }
    }

    // MARK: - 日期分组

    private var groupedPlans: [String: [ReviewPlanResponse]] {
        Dictionary(grouping: reviewPlans, by: { $0.scheduledDate })
    }

    private func dateHeader(_ date: String) -> some View {
        HStack {
            Text(formatDate(date))
                .font(.system(size: 14, weight: .semibold))
                .foregroundColor(AppColor.textMedium)
            Spacer()
            Text("\(groupedPlans[date]?.count ?? 0)张")
                .font(.system(size: 12))
                .foregroundColor(AppColor.textSecondary)
        }
        .padding(.top, 8)
    }

    // MARK: - 数据加载

    private var todayCount: String {
        let today = formatDateString(Date())
        let count = reviewPlans.filter { $0.scheduledDate == today }.count
        return "\(count)"
    }

    private func loadReviewPlan() async {
        guard appState.isLoggedIn, let userId = appState.userInfo?.userId else { return }
        isLoading = true
        defer { isLoading = false }

        do {
            reviewPlans = try await LearningApiService.shared.getReviewPlan(appUserId: userId)
        } catch {
            errorMessage = error.localizedDescription
        }
        await loadFsrsOverview()
    }

    private func formatDate(_ dateStr: String) -> String {
        let today = formatDateString(Date())
        let tomorrow = formatDateString(Calendar.current.date(byAdding: .day, value: 1, to: Date())!)

        if dateStr == today {
            return "今天"
        } else if dateStr == tomorrow {
            return "明天"
        } else {
            let parts = dateStr.split(separator: "-")
            if parts.count == 3 {
                return "\(parts[1])月\(parts[2])日"
            }
            return dateStr
        }
    }

    private func formatDateString(_ date: Date) -> String {
        let formatter = DateFormatter()
        formatter.dateFormat = "yyyy-MM-dd"
        return formatter.string(from: date)
    }

    // MARK: - 学习历史

    private func loadStudyHistory(cardId: Int) async {
        guard let userId = appState.userInfo?.userId else { return }
        isLoadingHistory = true
        studyHistory = []
        defer { isLoadingHistory = false }

        do {
            let response = try await LearningApiService.shared.getCardStudyHistory(cardId: cardId, userId: userId)
            studyHistory = response.records ?? []
        } catch {
            studyHistory = []
        }
    }

    private func studyHistorySheet(cardId: Int) -> some View {
        NavigationStack {
            VStack(spacing: 0) {
                if isLoadingHistory {
                    Spacer()
                    LoadingSection()
                    Spacer()
                } else if studyHistory.isEmpty {
                    AppEmptyStateView(
                        icon: "clock.arrow.circlepath",
                        title: "暂无学习记录",
                        subtitle: "复习后这里会显示每次的学习情况"
                    )
                } else {
                    List {
                        ForEach(studyHistory) { record in
                            HStack(spacing: 12) {
                                Circle()
                                    .fill(Color(hex: record.statusColorHex))
                                    .frame(width: 8, height: 8)

                                VStack(alignment: .leading, spacing: 2) {
                                    Text(record.statusText)
                                        .font(.system(size: 14))
                                        .foregroundColor(AppColor.textPrimary)

                                    if let time = record.createTime {
                                        Text(time)
                                            .font(.system(size: 12))
                                            .foregroundColor(AppColor.textSecondary)
                                    }
                                }

                                Spacer()
                            }
                            .padding(.vertical, 4)
                        }
                    }
                    .listStyle(.plain)
                }
            }
            .background(AppColor.pageBackground)
            .navigationTitle("学习记录")
            .navigationBarTitleDisplayMode(.inline)
        }
        .presentationDetents([.medium, .large])
    }
}

// MARK: - 复习计划卡片

struct ReviewPlanCard: View {
    let plan: ReviewPlanResponse
    let onTap: () -> Void
    let onHistoryTap: () -> Void

    private var difficultyColor: Color {
        switch plan.difficultyLevel {
        case 1: return AppColor.success
        case 2: return AppColor.info
        case 3: return AppColor.warning
        case 4: return AppColor.error
        default: return AppColor.neutralGray
        }
    }

    var body: some View {
        Button(action: onTap) {
            HStack(spacing: 12) {
                // 难度指示器：高度自适应内容
                RoundedRectangle(cornerRadius: 3)
                    .fill(difficultyColor)
                    .frame(width: 4)

                VStack(alignment: .leading, spacing: 6) {
                    Text(plan.frontContent)
                        .font(.system(size: 15, weight: .medium))
                        .foregroundColor(AppColor.textPrimary)
                        .lineLimit(2)

                    HStack(spacing: 8) {
                        if let subject = plan.subjectName {
                            HStack(spacing: 3) {
                                Image(systemName: SubjectVisualTheme.theme(for: subject).icon)
                                Text(subject)
                            }
                            .font(.system(size: 11, weight: .medium))
                            .foregroundColor(AppColor.info)
                            .padding(.horizontal, 7)
                            .padding(.vertical, 3)
                            .background(AppColor.infoLight)
                            .clipShape(Capsule())
                        }

                        if let count = plan.studyCount, count > 0 {
                            Button(action: onHistoryTap) {
                                HStack(spacing: 3) {
                                    Image(systemName: "clock.arrow.circlepath")
                                    Text("学习\(count)次")
                                }
                                .font(.system(size: 11, weight: .medium))
                                .foregroundColor(AppColor.accentGreen)
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }

                Spacer(minLength: 4)

                Image(systemName: "chevron.right")
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundColor(AppColor.disabledText)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .appCardStyle(radius: AppRadius.md, padding: 14)
        }
        .buttonStyle(.plain)
    }
}

// MARK: - 复习卡片详情

struct ReviewCardDetailView: View {
    let card: ReviewPlanResponse
    let userId: Int?
    let onDismiss: () -> Void

    @State private var isFlipped = false
    @State private var isSubmitting = false
    @State private var submitted = false
    @State private var showError = false
    @State private var errorMessage = ""

    private let apiService = LearningApiService.shared

    var body: some View {
        NavigationStack {
            VStack(spacing: AppSpacing.lg) {
                if !submitted {
                    UnifiedFlashcardView(
                        frontContent: card.frontContent,
                        backContent: card.backContent ?? "暂无答案",
                        tags: [],
                        starCount: card.difficultyLevel ?? 1,
                        isFlipped: $isFlipped,
                        onComment: nil,
                        onReport: nil,
                        onFlip: nil
                    )

                    MasteryRatingBar(
                        isFlipped: isFlipped,
                        onShowAnswer: {
                            withAnimation(.spring(response: 0.42, dampingFraction: 0.78)) {
                                isFlipped = true
                            }
                        },
                        onRate: { status in
                            submitReview(status: status)
                        }
                    )
                    .disabled(isSubmitting)
                } else {
                    Spacer()
                    AppEmptyStateView(
                        icon: "checkmark.circle.fill",
                        iconColor: AppColor.success,
                        title: "复习记录已保存",
                        subtitle: "下一次复习时间已由系统安排"
                    )
                    Spacer()
                }
            }
            .padding(.horizontal, AppSpacing.lg)
            .padding(.vertical, AppSpacing.md)
            .background(AppColor.pageBackground)
            .navigationTitle("复习卡片")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .navigationBarLeading) {
                    Button("关闭") { onDismiss() }
                        .foregroundColor(AppColor.primary)
                }
            }
            .alert("提交失败", isPresented: $showError) {
                Button("确定", role: .cancel) {}
            } message: {
                Text(errorMessage)
            }
        }
    }

    private func submitReview(status: Int) {
        guard !isSubmitting, let userId = userId else { return }
        isSubmitting = true

        Task {
            do {
                _ = try await apiService.submitSimpleReview(
                    cardId: card.cardId,
                    userId: userId,
                    status: status
                )
                await MainActor.run {
                    submitted = true
                    isSubmitting = false
                }
            } catch {
                await MainActor.run {
                    errorMessage = error.localizedDescription
                    showError = true
                    isSubmitting = false
                }
            }
        }
    }
}

struct ReviewStatusButton: View {
    let title: String
    let color: Color
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(title)
                .font(.system(size: 16, weight: .semibold))
                .foregroundColor(.white)
                .frame(maxWidth: .infinity)
                .padding(14)
                .background(color)
                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
        }
        .buttonStyle(.plain)
    }
}
