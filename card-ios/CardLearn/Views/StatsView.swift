import SwiftUI

/// 学习统计页面
struct StatsView: View {
    @EnvironmentObject var appState: AppState
    @State private var stats: LearningStatsResponse?
    @State private var subjectProgress: [SubjectProgressResponse] = []
    @State private var weakTags: [V3WeakTagVO] = []
    @State private var stageNames: [String] = []
    @State private var selectedMajorId: Int? = nil
    @State private var isLoading = false
    @State private var navigateToTodayLearned = false
    @State private var navigateToTodayMastered = false
    @State private var navigateToCurrentStreak = false
    @State private var navigateToLongestStreak = false
    @State private var navigateToTotalDays = false
    @State private var navigateToReport = false

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: AppSpacing.lg) {
                    if isLoading && stats == nil {
                        LoadingSection()
                    } else {
                        // Streak 卡片
                        streakCard

                        // 今日学习
                        todayCard

                        // 学习报告入口
                        reportEntry

                        // 全学段支持徽章（v6.6）
                        if !stageNames.isEmpty {
                            Text("支持学段：" + stageNames.joined(separator: " · "))
                                .font(.system(size: 12))
                                .foregroundColor(AppColor.textSecondary)
                                .frame(maxWidth: .infinity, alignment: .leading)
                        }

                        // 薄弱标签诊断（v5.4 接线）
                        if !weakTags.isEmpty {
                            weakTagsSection
                        }

                        // 科目进度
                        subjectProgressSection
                    }
                }
                .padding(.horizontal, AppSpacing.lg)
                .padding(.bottom, AppSpacing.xl)
            }
            .background(AppColor.pageBackground)
            .navigationTitle("学习统计")
            .navigationBarTitleDisplayMode(.inline)
            .refreshable {
                await loadData()
            }
            .navigationDestination(isPresented: $navigateToTodayLearned) {
                TodayCardsView(type: "todayLearned", date: todayDateString)
            }
            .navigationDestination(isPresented: $navigateToTodayMastered) {
                TodayCardsView(type: "todayMastered", date: todayDateString)
            }
            .navigationDestination(isPresented: $navigateToCurrentStreak) {
                StreakDetailView(streakType: .current, streakValue: stats?.currentStreak ?? 0)
            }
            .navigationDestination(isPresented: $navigateToLongestStreak) {
                StreakDetailView(streakType: .longest, streakValue: stats?.longestStreak ?? 0)
            }
            .navigationDestination(isPresented: $navigateToTotalDays) {
                StreakDetailView(streakType: .total, streakValue: stats?.totalStudyDays ?? 0)
            }
        }
        .task {
            await loadData()
        }
    }

    // MARK: - Streak 卡片

    private var streakCard: some View {
        VStack(spacing: AppSpacing.lg) {
            HStack(spacing: 8) {
                Image(systemName: "flame.fill")
                    .font(.system(size: 16))
                    .foregroundColor(.white)
                Text("学习连续记录")
                    .font(.system(size: 16, weight: .semibold))
                    .foregroundColor(.white)
                Spacer()
            }

            HStack(spacing: 0) {
                streakItem(
                    value: stats?.currentStreak ?? 0,
                    label: "当前连续",
                    icon: "flame.fill"
                )
                .contentShape(Rectangle())
                .onTapGesture { navigateToCurrentStreak = true }

                Divider()
                    .frame(height: 40)
                    .background(Color.white.opacity(0.3))

                streakItem(
                    value: stats?.longestStreak ?? 0,
                    label: "最长连续",
                    icon: "trophy.fill"
                )
                .contentShape(Rectangle())
                .onTapGesture { navigateToLongestStreak = true }

                Divider()
                    .frame(height: 40)
                    .background(Color.white.opacity(0.3))

                streakItem(
                    value: stats?.totalStudyDays ?? 0,
                    label: "累计天数",
                    icon: "calendar"
                )
                .contentShape(Rectangle())
                .onTapGesture { navigateToTotalDays = true }
            }
        }
        .padding(AppSpacing.xl)
        .background(
            LinearGradient(
                colors: [AppColor.primary, AppColor.primaryGradientEnd],
                startPoint: .topLeading,
                endPoint: .bottomTrailing
            )
        )
        .clipShape(RoundedRectangle(cornerRadius: AppRadius.lg, style: .continuous))
        .shadow(color: AppColor.primary.opacity(0.3), radius: 8, x: 0, y: 4)
    }

    private func streakItem(value: Int, label: String, icon: String) -> some View {
        VStack(spacing: 8) {
            Image(systemName: icon)
                .font(.system(size: 18))
                .foregroundColor(.white.opacity(0.85))

            Text("\(value)")
                .font(.system(size: 28, weight: .bold, design: .rounded))
                .monospacedDigit()
                .foregroundColor(.white)

            Text(label)
                .font(.system(size: 11))
                .foregroundColor(.white.opacity(0.8))
        }
        .frame(maxWidth: .infinity)
    }

    // MARK: - 今日学习

    private var todayCard: some View {
        VStack(spacing: 0) {
            HStack(spacing: 0) {
                todayItem(
                    icon: "book.closed.fill",
                    count: stats?.learnedToday ?? 0,
                    label: "今日学习",
                    color: AppColor.info
                )
                .contentShape(Rectangle())
                .onTapGesture { navigateToTodayLearned = true }

                Divider()
                    .frame(height: 44)

                todayItem(
                    icon: "checkmark.seal.fill",
                    count: stats?.masteredToday ?? 0,
                    label: "今日掌握",
                    color: AppColor.success
                )
                .contentShape(Rectangle())
                .onTapGesture { navigateToTodayMastered = true }
            }
        }
        .appCardStyle(radius: AppRadius.lg, padding: 0)
    }

    private func todayItem(icon: String, count: Int, label: String, color: Color) -> some View {
        HStack(spacing: 12) {
            ZStack {
                RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous)
                    .fill(color.opacity(0.14))
                Image(systemName: icon)
                    .font(.system(size: 17, weight: .semibold))
                    .foregroundColor(color)
            }
            .frame(width: 36, height: 36)

            VStack(alignment: .leading, spacing: 2) {
                Text("\(count)")
                    .font(.system(size: 22, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundColor(AppColor.textPrimary)
                Text(label)
                    .font(.system(size: 12))
                    .foregroundColor(AppColor.textSecondary)
            }

            Spacer(minLength: 0)
        }
        .padding(AppSpacing.lg)
        .frame(maxWidth: .infinity)
    }

    // MARK: - 学习报告入口

    private var reportEntry: some View {
        AppMenuRow(
            icon: "doc.text.magnifyingglass",
            iconColor: AppColor.primary,
            title: "学习报告",
            subtitle: "查看周报和月报，了解学习趋势"
        ) {
            navigateToReport = true
        }
        .appCardStyle(radius: AppRadius.lg, padding: 0)
        .navigationDestination(isPresented: $navigateToReport) {
            ReportView()
        }
    }

    // MARK: - 科目进度

    /// 去重后的专业列表
    private var majors: [(id: Int?, name: String)] {
        var seen = Set<Int>()
        var result: [(id: Int?, name: String)] = []
        for s in subjectProgress {
            if let mid = s.majorId, !seen.contains(mid) {
                seen.insert(mid)
                result.append((id: mid, name: s.majorName ?? "未知专业"))
            }
        }
        return result
    }

    /// 根据选择的专业过滤科目
    private var filteredSubjects: [SubjectProgressResponse] {
        if let selectedId = selectedMajorId {
            return subjectProgress.filter { $0.majorId == selectedId }
        }
        return subjectProgress
    }

    private var subjectProgressSection: some View {
        VStack(alignment: .leading, spacing: AppSpacing.md) {
            AppSectionHeader(
                title: "科目进度",
                trailing: AnyView(
                    Menu {
                        Button("全部专业") { selectedMajorId = nil }
                        ForEach(majors, id: \.id) { major in
                            Button(major.name) { selectedMajorId = major.id }
                        }
                    } label: {
                        HStack(spacing: 4) {
                            Text(selectedMajorName)
                                .font(.system(size: 13, weight: .medium))
                            Image(systemName: "chevron.up.chevron.down")
                                .font(.system(size: 10))
                        }
                        .foregroundColor(AppColor.primary)
                        .padding(.horizontal, 10)
                        .padding(.vertical, 6)
                        .background(AppColor.primarySoft)
                        .clipShape(Capsule())
                    }
                )
            )

            if filteredSubjects.isEmpty {
                AppEmptyStateView(
                    icon: "chart.bar",
                    iconColor: AppColor.primary,
                    title: "暂无学习数据",
                    subtitle: "开始学习后这里会显示各科目掌握情况"
                )
                .appCardStyle(radius: AppRadius.lg, padding: 0)
            } else {
                ForEach(filteredSubjects) { subject in
                    SubjectProgressCard(subject: subject)
                }
            }
        }
    }

    private var selectedMajorName: String {
        if let selectedId = selectedMajorId,
           let major = majors.first(where: { $0.id == selectedId }) {
            return major.name
        }
        return "全部专业"
    }

    // MARK: - 数据加载

    private var todayDateString: String {
        let formatter = DateFormatter()
        formatter.dateFormat = "yyyy-MM-dd"
        return formatter.string(from: Date())
    }

    private func loadData() async {
        guard appState.isLoggedIn, let userId = appState.userInfo?.userId else { return }
        isLoading = true
        defer { isLoading = false }

        do {
            async let statsResult = LearningApiService.shared.getLearningStats(appUserId: userId)
            async let progressResult = LearningApiService.shared.getSubjectProgress(appUserId: userId)

            stats = try await statsResult
            subjectProgress = try await progressResult
            weakTags = (try? await V2ApiService.shared.weakTags(limit: 8, token: appState.token)) ?? []
            let rawStages = (try? await V2ApiService.shared.learningStages()) ?? []
            stageNames = rawStages.compactMap { $0["stageName"] as? String }
        } catch {
            print("[StatsView] 加载数据失败: \(error)")
        }
    }

    private var weakTagsSection: some View {
        VStack(alignment: .leading, spacing: AppSpacing.sm) {
            Text("薄弱标签榜")
                .font(.system(size: 16, weight: .semibold))
                .foregroundColor(AppColor.textPrimary)

            VStack(spacing: 8) {
                ForEach(weakTags.indices, id: \.self) { idx in
                    let tag = weakTags[idx]
                    HStack {
                        Text(tag.tagName ?? "未命名标签")
                            .font(.system(size: 14, weight: .medium))
                            .foregroundColor(AppColor.textPrimary)
                        Spacer()
                        Text("薄弱 \(tag.weakCards ?? 0)/\(tag.totalCards ?? 0) · 掌握 \(String(format: "%.0f%%", tag.masteryRatePercent ?? 0))")
                            .font(.system(size: 12))
                            .foregroundColor(AppColor.textSecondary)
                    }
                    .appCardStyle(radius: AppRadius.md, padding: AppSpacing.md)
                }
            }
        }
    }
}

// MARK: - 科目进度卡片

struct SubjectProgressCard: View {
    let subject: SubjectProgressResponse

    private var theme: (icon: String, color: Color) {
        SubjectVisualTheme.theme(for: subject.subjectName)
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack(spacing: 10) {
                ZStack {
                    RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous)
                        .fill(theme.color.opacity(0.14))
                    Image(systemName: theme.icon)
                        .font(.system(size: 15, weight: .semibold))
                        .foregroundColor(theme.color)
                }
                .frame(width: 32, height: 32)

                Text(subject.subjectName)
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundColor(AppColor.textPrimary)

                Spacer(minLength: 4)

                Text(String(format: "%.1f%%", subject.masteryRate))
                    .font(.system(size: 14, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundColor(masteryColor)
            }

            AppProgressBar(
                progress: max(0, min(1, subject.masteryRate / 100)),
                height: 7,
                foregroundColor: masteryColor
            )

            HStack {
                Text("已学 \(subject.learnedCount)/\(subject.totalCards)")
                    .font(.system(size: 12))
                    .foregroundColor(AppColor.textSecondary)

                Spacer()

                Text("掌握 \(subject.masteredCount)")
                    .font(.system(size: 12))
                    .foregroundColor(AppColor.textSecondary)
            }
        }
        .appCardStyle(radius: AppRadius.md, padding: 14)
    }

    private var masteryColor: Color {
        if subject.masteryRate >= 80 { return AppColor.success }
        if subject.masteryRate >= 50 { return AppColor.info }
        if subject.masteryRate >= 20 { return AppColor.warning }
        return AppColor.error
    }
}
