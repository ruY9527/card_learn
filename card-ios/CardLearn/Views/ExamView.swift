import SwiftUI

/// v2.7 真题模考：试卷列表 / 答题 / 诊断报告 / 错题一键转闪卡
struct ExamView: View {
    @EnvironmentObject var appState: AppState

    @State private var papers: [V2ExamPaperVO] = []
    @State private var session: V2ExamStartVO?
    @State private var report: V2ExamReportVO?
    @State private var answers: [Int: String] = [:]
    @State private var isLoading = false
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

                if let report = report {
                    reportSection(report)
                } else if let session = session {
                    takingSection(session)
                } else {
                    listSection
                }
            }
            .padding(.vertical, AppSpacing.md)
        }
        .background(AppColor.pageBackground)
        .navigationTitle("真题模考")
        .navigationBarTitleDisplayMode(.inline)
        .overlay {
            if isLoading { LoadingSection() }
        }
        .task {
            await loadPapers()
        }
    }

    // MARK: - 试卷列表

    private var listSection: some View {
        VStack(alignment: .leading, spacing: AppSpacing.sm) {
            AppSectionHeader(title: "已发布试卷", subtitle: "限时答题 · 自动判分 · 错题回流")
            if papers.isEmpty && !isLoading {
                AppEmptyStateView(icon: "doc.text", title: "暂无已发布真题试卷")
            } else {
                ForEach(papers, id: \.paperId) { paper in
                    VStack(alignment: .leading, spacing: 8) {
                        Text(paper.title)
                            .font(.system(size: 15, weight: .semibold))
                            .foregroundColor(AppColor.textPrimary)
                        Text("时长 \(paper.durationMinutes ?? 0) 分钟 · 共 \(paper.questionCount ?? 0) 题 · 满分 \(formatScore(paper.totalScore))")
                            .font(.system(size: 12))
                            .foregroundColor(AppColor.textSecondary)
                        if let best = paper.bestScore {
                            Text("历史最高 \(formatScore(best)) · 已考 \(paper.attemptCount ?? 0) 次")
                                .font(.system(size: 11))
                                .foregroundColor(AppColor.success)
                        }
                        Button {
                            Task { await startExam(paperId: paper.paperId) }
                        } label: {
                            Text("开始模考")
                                .font(.system(size: 13, weight: .semibold))
                                .foregroundColor(.white)
                                .frame(maxWidth: .infinity)
                                .frame(height: 36)
                                .background(AppColor.primary)
                                .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))
                        }
                        .buttonStyle(.plain)
                    }
                    .appCardStyle(radius: AppRadius.lg, padding: AppSpacing.md)
                    .padding(.horizontal, AppSpacing.lg)
                }
            }
        }
    }

    // MARK: - 答题页

    private func takingSection(_ session: V2ExamStartVO) -> some View {
        VStack(alignment: .leading, spacing: AppSpacing.sm) {
            AppSectionHeader(title: session.title ?? "正在答题", subtitle: "共 \(session.questions.count) 题")
            ForEach(session.questions, id: \.questionId) { question in
                VStack(alignment: .leading, spacing: 8) {
                    Text("\(question.questionNo ?? 0). [\(question.questionType ?? "")] \(question.stem ?? "")")
                        .font(.system(size: 14, weight: .medium))
                        .foregroundColor(AppColor.textPrimary)
                    TextField("输入答案（如 A 或 AC）", text: binding(for: question.questionId))
                        .font(.system(size: 14))
                        .padding(AppSpacing.md)
                        .background(AppColor.subtleBackground)
                        .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))
                }
                .appCardStyle(radius: AppRadius.md, padding: AppSpacing.md)
                .padding(.horizontal, AppSpacing.lg)
            }

            VStack(spacing: AppSpacing.sm) {
                Button {
                    Task { await submitExam(attemptId: session.attemptId) }
                } label: {
                    Text("交卷判分")
                        .font(.system(size: 15, weight: .semibold))
                        .foregroundColor(.white)
                        .frame(maxWidth: .infinity)
                        .frame(height: 44)
                        .background(AppColor.primary)
                        .clipShape(RoundedRectangle(cornerRadius: AppRadius.md, style: .continuous))
                }
                .buttonStyle(.plain)

                Button("返回试卷列表") {
                    self.session = nil
                    self.answers = [:]
                }
                .font(.system(size: 13))
                .foregroundColor(AppColor.textSecondary)
            }
            .padding(.horizontal, AppSpacing.lg)
        }
    }

    // MARK: - 诊断报告

    private func reportSection(_ report: V2ExamReportVO) -> some View {
        VStack(alignment: .leading, spacing: AppSpacing.md) {
            VStack(alignment: .leading, spacing: 10) {
                Text("诊断报告")
                    .font(.system(size: 17, weight: .semibold))
                    .foregroundColor(.white)
                Text("得分 \(formatScore(report.obtainedScore)) / \(formatScore(report.totalScore))")
                    .font(.system(size: 26, weight: .bold, design: .rounded))
                    .foregroundColor(.white)
                Text("答对 \(report.correctCount) 题 · 答错 \(report.wrongCount) 题 · 待评简答 \(report.pendingEssayCount) 题")
                    .font(.system(size: 12))
                    .foregroundColor(.white.opacity(0.85))
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(AppSpacing.xl)
            .background(AppColor.primary)
            .clipShape(RoundedRectangle(cornerRadius: AppRadius.lg, style: .continuous))
            .padding(.horizontal, AppSpacing.lg)

            ForEach(report.typeAccuracies, id: \.questionType) { item in
                HStack {
                    Text(item.questionType ?? "")
                        .font(.system(size: 13))
                        .foregroundColor(AppColor.textPrimary)
                    Spacer()
                    Text("\(item.correct)/\(item.total) · \(String(format: "%.1f%%", item.accuracyPercent))")
                        .font(.system(size: 12))
                        .foregroundColor(AppColor.textSecondary)
                }
                .appCardStyle(radius: AppRadius.md, padding: AppSpacing.md)
                .padding(.horizontal, AppSpacing.lg)
            }

            VStack(spacing: AppSpacing.sm) {
                Button {
                    Task { await convertWrongToCards(attemptId: report.attemptId) }
                } label: {
                    Text("错题一键转闪卡回流")
                        .font(.system(size: 15, weight: .semibold))
                        .foregroundColor(.white)
                        .frame(maxWidth: .infinity)
                        .frame(height: 44)
                        .background(AppColor.success)
                        .clipShape(RoundedRectangle(cornerRadius: AppRadius.md, style: .continuous))
                }
                .buttonStyle(.plain)

                Button("返回试卷列表") {
                    self.report = nil
                    Task { await loadPapers() }
                }
                .font(.system(size: 13))
                .foregroundColor(AppColor.textSecondary)
            }
            .padding(.horizontal, AppSpacing.lg)
        }
    }

    // MARK: - Helpers

    private func binding(for questionId: Int) -> Binding<String> {
        Binding(
            get: { answers[questionId] ?? "" },
            set: { newValue in
                answers[questionId] = newValue
                if let session = session {
                    Task {
                        try? await V2ApiService.shared.examSaveAnswer(
                            attemptId: session.attemptId,
                            questionId: questionId,
                            userAnswer: newValue,
                            token: appState.token
                        )
                    }
                }
            }
        )
    }

    private func formatScore(_ value: Double?) -> String {
        guard let value = value else { return "0" }
        return value.truncatingRemainder(dividingBy: 1) == 0 ? String(Int(value)) : String(format: "%.1f", value)
    }

    @MainActor
    private func loadPapers() async {
        isLoading = true
        errorMessage = nil
        do {
            papers = try await V2ApiService.shared.examPapers(token: appState.token)
        } catch {
            errorMessage = error.localizedDescription
        }
        isLoading = false
    }

    @MainActor
    private func startExam(paperId: Int) async {
        isLoading = true
        errorMessage = nil
        do {
            session = try await V2ApiService.shared.examStart(paperId: paperId, token: appState.token)
            answers = [:]
            report = nil
        } catch {
            errorMessage = error.localizedDescription
        }
        isLoading = false
    }

    @MainActor
    private func submitExam(attemptId: Int) async {
        isLoading = true
        errorMessage = nil
        do {
            report = try await V2ApiService.shared.examSubmit(attemptId: attemptId, token: appState.token)
            session = nil
        } catch {
            errorMessage = error.localizedDescription
        }
        isLoading = false
    }

    @MainActor
    private func convertWrongToCards(attemptId: Int) async {
        do {
            let body: [String: Any] = ["syncToScheduler": true]
            _ = try await V2ApiService.shared.examConvertWrongToCards(
                attemptId: attemptId,
                body: body,
                token: appState.token
            )
            errorMessage = "错题已转存并回流复习调度"
        } catch {
            errorMessage = error.localizedDescription
        }
    }
}
