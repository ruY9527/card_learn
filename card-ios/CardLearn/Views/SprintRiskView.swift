import SwiftUI

/// v2.3 考前高危预测与速查讲义：风险报告 / 高中危统计 / 一键生成速记单
struct SprintRiskView: View {
    @EnvironmentObject var appState: AppState
    @State private var report: V2SprintRiskReportVO?
    @State private var cheatSheet: String?
    @State private var showCheatSheet = false
    @State private var isLoading = false
    @State private var message: String?

    var body: some View {
        ScrollView {
            VStack(spacing: AppSpacing.md) {
                if let message = message {
                    Text(message)
                        .font(.system(size: 13))
                        .foregroundColor(AppColor.primary)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(AppSpacing.md)
                        .background(AppColor.primarySoft)
                        .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))
                        .padding(.horizontal, AppSpacing.lg)
                }

                // 统计概览
                HStack(spacing: AppSpacing.md) {
                    riskMetric(title: "高危考点", value: "\(report?.highRiskCount ?? 0)", color: AppColor.error)
                    riskMetric(title: "中危考点", value: "\(report?.mediumRiskCount ?? 0)", color: AppColor.warning)
                    riskMetric(title: "总预测", value: "\(report?.totalReturned ?? 0)", color: AppColor.primary)
                }
                .appCardStyle()
                .padding(.horizontal, AppSpacing.lg)

                Button {
                    Task { await loadCheatSheet() }
                } label: {
                    Label("生成考前速查讲义（Markdown）", systemImage: "doc.richtext")
                        .font(.system(size: 14, weight: .semibold))
                        .foregroundColor(.white)
                        .frame(maxWidth: .infinity)
                        .frame(height: 44)
                        .background(AppColor.primary)
                        .clipShape(RoundedRectangle(cornerRadius: AppRadius.md, style: .continuous))
                }
                .buttonStyle(.plain)
                .padding(.horizontal, AppSpacing.lg)

                if isLoading && report == nil {
                    LoadingSection()
                } else if let items = report?.items, !items.isEmpty {
                    LazyVStack(spacing: 10) {
                        ForEach(items, id: \.cardId) { item in
                            VStack(alignment: .leading, spacing: 6) {
                                HStack {
                                    Text(item.riskLevel ?? "MEDIUM")
                                        .font(.system(size: 10, weight: .bold))
                                        .foregroundColor(item.riskLevel == "HIGH" ? AppColor.error : AppColor.warning)
                                        .padding(.horizontal, 8)
                                        .padding(.vertical, 3)
                                        .background(item.riskLevel == "HIGH" ? AppColor.errorLight : AppColor.warningLight)
                                        .clipShape(Capsule())
                                    Spacer()
                                    Text("风险分 \(item.riskScore ?? 0) · 保留率 \(String(format: "%.0f%%", item.retrievabilityPercent ?? 0))")
                                        .font(.system(size: 11))
                                        .foregroundColor(AppColor.textSecondary)
                                }
                                Text((item.frontContent ?? "").replacingOccurrences(of: "\\n", with: "\n"))
                                    .font(.system(size: 14, weight: .medium))
                                    .foregroundColor(AppColor.textPrimary)
                                if let back = item.backContent, !back.isEmpty {
                                    Text(back.replacingOccurrences(of: "\\n", with: "\n"))
                                        .font(.system(size: 12))
                                        .foregroundColor(AppColor.textSecondary)
                                        .lineLimit(3)
                                }
                            }
                            .appCardStyle(radius: AppRadius.md, padding: AppSpacing.md)
                        }
                    }
                    .padding(.horizontal, AppSpacing.lg)
                } else {
                    AppEmptyStateView(
                        icon: "shield.checkered",
                        iconColor: AppColor.success,
                        title: "暂无高危遗忘考点",
                        subtitle: "继续保持当前复习节奏！"
                    )
                }
            }
            .padding(.vertical, AppSpacing.md)
        }
        .background(AppColor.pageBackground)
        .navigationTitle("考前冲刺")
        .navigationBarTitleDisplayMode(.inline)
        .refreshable {
            await loadReport()
        }
        .sheet(isPresented: $showCheatSheet) {
            NavigationStack {
                ScrollView {
                    Text((cheatSheet ?? "").replacingOccurrences(of: "\\n", with: "\n"))
                        .font(.system(size: 13))
                        .foregroundColor(AppColor.textPrimary)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(AppSpacing.lg)
                }
                .navigationTitle("考前速查讲义")
                .navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    ToolbarItem(placement: .navigationBarLeading) {
                        Button("复制") {
                            UIPasteboard.general.string = cheatSheet ?? ""
                            message = "讲义已复制到剪贴板"
                        }
                    }
                    ToolbarItem(placement: .navigationBarTrailing) {
                        Button("关闭") { showCheatSheet = false }
                    }
                }
            }
        }
        .task {
            await loadReport()
        }
    }

    private func riskMetric(title: String, value: String, color: Color) -> some View {
        VStack(spacing: 4) {
            Text(value)
                .font(.system(size: 22, weight: .bold, design: .rounded))
                .foregroundColor(color)
            Text(title)
                .font(.system(size: 11))
                .foregroundColor(AppColor.textSecondary)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 8)
        .background(AppColor.subtleBackground)
        .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))
    }

    @MainActor
    private func loadReport() async {
        isLoading = true
        message = nil
        do {
            report = try await V2ApiService.shared.sprintRiskReport(topK: 30, token: appState.token)
        } catch {
            message = error.localizedDescription
        }
        isLoading = false
    }

    @MainActor
    private func loadCheatSheet() async {
        do {
            cheatSheet = try await V2ApiService.shared.sprintCheatSheet(topK: 30, token: appState.token)
            showCheatSheet = true
        } catch {
            message = error.localizedDescription
        }
    }
}
