import SwiftUI

/// v2.9 + v3.3 今日备考晨报、备考就绪度、阶段战报与多维筛卡
struct BriefingAndReadinessView: View {
    @EnvironmentObject var appState: AppState
    @State private var briefing: V3DailyBriefingVO?
    @State private var readiness: V2ReadinessResultVO?
    @State private var milestone: V2MilestoneCardVO?
    @State private var filteredCards: [V3SmartFilterCardVO] = []
    @State private var statusFilter = "WEAK"
    @State private var isLoading = false
    @State private var errorMessage: String?

    var body: some View {
        ScrollView {
            VStack(spacing: AppSpacing.md) {
                if let error = errorMessage {
                    Text(error)
                        .font(.system(size: 13))
                        .foregroundColor(AppColor.error)
                        .padding(.horizontal, AppSpacing.lg)
                }

                // 今日晨报
                if let briefing = briefing {
                    VStack(alignment: .leading, spacing: 10) {
                        HStack {
                            Label("今日备考晨报", systemImage: "sun.max.fill")
                                .font(.system(size: 16, weight: .semibold))
                                .foregroundColor(AppColor.textPrimary)
                            Spacer()
                            if let days = briefing.daysToExam, days > 0 {
                                Text("倒计时 \(days) 天")
                                    .font(.system(size: 11, weight: .semibold))
                                    .foregroundColor(AppColor.primary)
                            }
                        }

                        HStack(spacing: AppSpacing.sm) {
                            briefMetric("待复习", "\(briefing.todayDueReviewCount ?? 0)", AppColor.warning)
                            briefMetric("待新学", "\(briefing.todayNewCardCount ?? 0)", AppColor.primary)
                            briefMetric("近期错题", "\(briefing.recentWrongCount ?? 0)", AppColor.error)
                            briefMetric("连胜", "\(briefing.currentStreak ?? 0)天", AppColor.success)
                        }

                        if let advice = briefing.advice, !advice.isEmpty {
                            Text(advice)
                                .font(.system(size: 13))
                                .foregroundColor(AppColor.textMedium)
                        }
                    }
                    .appCardStyle()
                    .padding(.horizontal, AppSpacing.lg)
                }

                // 备考就绪度
                if let readiness = readiness {
                    VStack(alignment: .leading, spacing: 10) {
                        HStack {
                            Text("备考就绪度")
                                .font(.system(size: 16, weight: .semibold))
                            Spacer()
                            Text("\(readiness.totalScore ?? 0) 分 · \(readiness.level ?? "--")")
                                .font(.system(size: 14, weight: .bold, design: .rounded))
                                .foregroundColor(AppColor.primary)
                        }
                        dimensionRow("FSRS 记忆稳固度", readiness.fsrsScore ?? 0)
                        dimensionRow("路线图达成度", readiness.roadmapScore ?? 0)
                        dimensionRow("模考得分率", readiness.examScore ?? 0)
                        dimensionRow("专注投入度", readiness.focusScore ?? 0)
                        if let tip = readiness.prioritySuggestion, !tip.isEmpty {
                            Text("建议：\(tip)")
                                .font(.system(size: 12))
                                .foregroundColor(AppColor.warning)
                        }
                    }
                    .appCardStyle()
                    .padding(.horizontal, AppSpacing.lg)
                }

                // 阶段战报
                if let m = milestone {
                    VStack(alignment: .leading, spacing: 8) {
                        Text("近 30 天阶段战报")
                            .font(.system(size: 16, weight: .semibold))
                        Text("累计学习 \(m.studyDays ?? 0) 天 · 最长连胜 \(m.maxStreak ?? 0) 天 · 掌握 \(m.masteredCount ?? 0) 张 · 专注 \(String(format: "%.1f", m.totalFocusHours ?? 0)) 小时")
                            .font(.system(size: 13))
                            .foregroundColor(AppColor.textMedium)
                        if let beat = m.beatPercentile {
                            Text("已超越 \(beat)% 的研友")
                                .font(.system(size: 12, weight: .semibold))
                                .foregroundColor(AppColor.success)
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .appCardStyle()
                    .padding(.horizontal, AppSpacing.lg)
                }

                // 多维智能筛卡
                VStack(alignment: .leading, spacing: 10) {
                    Text("多维智能筛卡")
                        .font(.system(size: 16, weight: .semibold))
                    Picker("筛选状态", selection: $statusFilter) {
                        Text("薄弱卡").tag("WEAK")
                        Text("未学卡").tag("UNLEARNED")
                        Text("已掌握").tag("MASTERED")
                    }
                    .pickerStyle(.segmented)
                    .onChange(of: statusFilter) { _ in
                        Task { await loadFilteredCards() }
                    }

                    ForEach(Array(filteredCards.prefix(10).enumerated()), id: \.offset) { _, card in
                        VStack(alignment: .leading, spacing: 3) {
                            Text((card.frontContent ?? "").replacingOccurrences(of: "\\n", with: "\n"))
                                .font(.system(size: 13, weight: .medium))
                                .lineLimit(2)
                            Text("难度 \(card.difficultyLevel ?? 1) · 连错 \(card.failStreak ?? 0)")
                                .font(.system(size: 11))
                                .foregroundColor(AppColor.textSecondary)
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(10)
                        .background(AppColor.subtleBackground)
                        .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))
                    }
                }
                .appCardStyle()
                .padding(.horizontal, AppSpacing.lg)
            }
            .padding(.vertical, AppSpacing.md)
        }
        .background(AppColor.pageBackground)
        .navigationTitle("备考晨报与诊断")
        .navigationBarTitleDisplayMode(.inline)
        .overlay {
            if isLoading && briefing == nil { LoadingSection() }
        }
        .refreshable {
            await loadAll()
        }
        .task {
            await loadAll()
        }
    }

    private func briefMetric(_ title: String, _ value: String, _ color: Color) -> some View {
        VStack(spacing: 3) {
            Text(value)
                .font(.system(size: 16, weight: .bold, design: .rounded))
                .foregroundColor(color)
            Text(title)
                .font(.system(size: 10))
                .foregroundColor(AppColor.textSecondary)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 8)
        .background(AppColor.subtleBackground)
        .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))
    }

    private func dimensionRow(_ title: String, _ score: Double) -> some View {
        VStack(alignment: .leading, spacing: 3) {
            HStack {
                Text(title).font(.system(size: 12))
                Spacer()
                Text("\(Int(score))%").font(.system(size: 12, weight: .semibold))
            }
            AppProgressBar(progress: score > 1 ? score / 100.0 : score, foregroundColor: AppColor.primary)
        }
    }

    @MainActor
    private func loadAll() async {
        isLoading = true
        errorMessage = nil
        let token = appState.token
        briefing = try? await V2ApiService.shared.todayBriefing(token: token)
        readiness = try? await V2ApiService.shared.readiness(token: token)
        milestone = try? await V2ApiService.shared.milestoneCard(range: "30d", token: token)
        await loadFilteredCards()
        isLoading = false
    }

    @MainActor
    private func loadFilteredCards() async {
        do {
            filteredCards = try await V2ApiService.shared.smartFilterCards(
                statusFilter: statusFilter,
                limit: 15,
                token: appState.token
            )
        } catch {
            errorMessage = error.localizedDescription
        }
    }
}
