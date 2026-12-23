import SwiftUI

/// v2.7 自适应备考路线图：今日任务 / 周里程碑 / 一键动态重排
struct RoadmapView: View {
    @EnvironmentObject var appState: AppState
    @State private var today: V2RoadmapTodayVO?
    @State private var active: V2RoadmapDetailVO?
    @State private var isLoading = false
    @State private var isReplanning = false
    @State private var errorMessage: String?

    var body: some View {
        ScrollView {
            VStack(spacing: AppSpacing.lg) {
                if let error = errorMessage {
                    Text(error)
                        .font(.system(size: 13))
                        .foregroundColor(AppColor.error)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(AppSpacing.md)
                        .background(AppColor.errorLight)
                        .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))
                        .padding(.horizontal, AppSpacing.lg)
                }

                // 今日备考清单
                VStack(alignment: .leading, spacing: AppSpacing.md) {
                    HStack {
                        Text("今日备考清单")
                            .font(.system(size: 17, weight: .semibold))
                            .foregroundColor(AppColor.textPrimary)
                        Spacer()
                        if let days = today?.daysToExam, days > 0 {
                            Text("距考试 \(days) 天")
                                .font(.system(size: 12, weight: .semibold))
                                .foregroundColor(AppColor.primary)
                                .padding(.horizontal, 10)
                                .padding(.vertical, 5)
                                .background(AppColor.primarySoft)
                                .clipShape(Capsule())
                        }
                    }

                    HStack(spacing: AppSpacing.md) {
                        RoadmapMetric(title: "待新学", value: today?.dailyNewTarget ?? 0, color: AppColor.primary)
                        RoadmapMetric(title: "到期复习", value: today?.todayDueReviewCount ?? 0, color: AppColor.warning)
                        RoadmapMetric(title: "当前周", value: today?.currentWeekIndex ?? 0, color: AppColor.success)
                    }

                    if let title = today?.roadmapTitle, !title.isEmpty {
                        Text(title)
                            .font(.system(size: 13))
                            .foregroundColor(AppColor.textSecondary)
                    }

                    if let pace = today?.paceStatus, !pace.isEmpty {
                        Text("推进状态：\(pace)")
                            .font(.system(size: 12, weight: .medium))
                            .foregroundColor(AppColor.textMedium)
                    }

                    Button {
                        Task { await replan() }
                    } label: {
                        HStack(spacing: 6) {
                            Image(systemName: "arrow.triangle.2.circlepath")
                            Text(isReplanning ? "重排中..." : "一键动态重排")
                        }
                        .font(.system(size: 14, weight: .semibold))
                        .foregroundColor(.white)
                        .frame(maxWidth: .infinity)
                        .frame(height: 42)
                        .background(AppColor.primary)
                        .clipShape(RoundedRectangle(cornerRadius: AppRadius.md, style: .continuous))
                    }
                    .buttonStyle(.plain)
                    .disabled(isReplanning)
                }
                .appCardStyle()
                .padding(.horizontal, AppSpacing.lg)

                // 今日新学卡片
                if let newCards = today?.newCards, !newCards.isEmpty {
                    VStack(alignment: .leading, spacing: AppSpacing.sm) {
                        AppSectionHeader(title: "今日新学", subtitle: "\(newCards.count) 张")
                        ForEach(newCards, id: \.cardId) { item in
                            VStack(alignment: .leading, spacing: 4) {
                                Text(item.subjectName ?? "科目")
                                    .font(.system(size: 11, weight: .medium))
                                    .foregroundColor(AppColor.primary)
                                Text(item.frontContent ?? "")
                                    .font(.system(size: 14))
                                    .foregroundColor(AppColor.textPrimary)
                                    .lineLimit(2)
                            }
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .appCardStyle(radius: AppRadius.md, padding: AppSpacing.md)
                            .padding(.horizontal, AppSpacing.lg)
                        }
                    }
                }

                // 周里程碑
                VStack(alignment: .leading, spacing: AppSpacing.sm) {
                    AppSectionHeader(title: "周里程碑", subtitle: "按考期动态拆解")
                    if let milestones = active?.milestones, !milestones.isEmpty {
                        ForEach(milestones, id: \.milestoneId) { item in
                            VStack(alignment: .leading, spacing: 8) {
                                HStack {
                                    Text("第 \(item.weekIndex ?? 0) 周 · \(item.chapterName ?? item.subjectName ?? "复习任务")")
                                        .font(.system(size: 14, weight: .semibold))
                                        .foregroundColor(AppColor.textPrimary)
                                    Spacer()
                                    Text(item.status ?? "")
                                        .font(.system(size: 11))
                                        .foregroundColor(AppColor.textSecondary)
                                }
                                AppProgressBar(
                                    progress: milestoneProgress(item),
                                    foregroundColor: AppColor.primary
                                )
                                Text("已完成 \(item.completedCards ?? 0) / \(item.targetCards ?? 0) 张")
                                    .font(.system(size: 11))
                                    .foregroundColor(AppColor.textSecondary)
                            }
                            .appCardStyle(radius: AppRadius.md, padding: AppSpacing.md)
                            .padding(.horizontal, AppSpacing.lg)
                        }
                    } else if !isLoading {
                        AppEmptyStateView(
                            icon: "calendar.badge.clock",
                            title: "尚未生成备考路线图",
                            subtitle: "点击一键动态重排，按剩余天数自动排程"
                        )
                    }
                }
            }
            .padding(.vertical, AppSpacing.md)
        }
        .background(AppColor.pageBackground)
        .navigationTitle("备考路线图")
        .navigationBarTitleDisplayMode(.inline)
        .overlay {
            if isLoading { LoadingSection() }
        }
        .task {
            await loadAll()
        }
    }

    private func milestoneProgress(_ item: V2MilestoneVO) -> Double {
        let target = item.targetCards ?? 0
        guard target > 0 else { return 0 }
        return Double(item.completedCards ?? 0) / Double(target)
    }

    @MainActor
    private func loadAll() async {
        isLoading = true
        errorMessage = nil
        let token = appState.token
        async let todayTask = V2ApiService.shared.roadmapToday(token: token)
        async let activeTask = V2ApiService.shared.roadmapActive(token: token)
        do {
            today = try await todayTask
            active = try await activeTask
        } catch {
            errorMessage = error.localizedDescription
        }
        isLoading = false
    }

    @MainActor
    private func replan() async {
        isReplanning = true
        errorMessage = nil
        do {
            active = try await V2ApiService.shared.roadmapReplan(token: appState.token)
            today = try await V2ApiService.shared.roadmapToday(token: appState.token)
        } catch {
            errorMessage = error.localizedDescription
        }
        isReplanning = false
    }
}

private struct RoadmapMetric: View {
    let title: String
    let value: Int
    let color: Color

    var body: some View {
        VStack(spacing: 4) {
            Text("\(value)")
                .font(.system(size: 22, weight: .bold, design: .rounded))
                .foregroundColor(color)
            Text(title)
                .font(.system(size: 11))
                .foregroundColor(AppColor.textSecondary)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 10)
        .background(AppColor.subtleBackground)
        .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))
    }
}
