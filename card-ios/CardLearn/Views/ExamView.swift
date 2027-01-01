import SwiftUI

/// v2.7 真题模考：试卷列表 / 答题 / 诊断报告 / 错题一键转闪卡
struct ExamView: View {
    @EnvironmentObject var appState: AppState

    @State private var papers: [V2ExamPaperVO] = []
    @State private var inProgress: [V2ExamAttemptSummaryVO] = []
    @State private var history: [V2ExamAttemptSummaryVO] = []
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
            if !inProgress.isEmpty {
                AppSectionHeader(title: "未完成的模考", subtitle: "支持断点续考")
                ForEach(inProgress, id: \.attemptId) { item in
                    VStack(alignment: .leading, spacing: 8) {
                        Text(item.paperTitle ?? "未命名试卷")
                            .font(.system(size: 14, weight: .semibold))
                        Text("已用时 \(item.spentSeconds ?? 0) 秒 · 开始于 \(item.startedAt ?? "--")")
                            .font(.system(size: 11))
                            .foregroundColor(AppColor.textSecondary)
                        HStack(spacing: 10) {
                            Button("继续答题") {
                                Task { await resumeAttempt(attemptId: item.attemptId) }
                            }
                            .buttonStyle(CompactActionButtonStyle(tint: AppColor.primary))

                            Button("放弃") {
                                Task { await discardAttempt(attemptId: item.attemptId) }
                            }
                            .buttonStyle(CompactActionButtonStyle(tint: AppColor.error))
                        }
                    }
                    .appCardStyle(radius: AppRadius.md, padding: AppSpacing.md)
                    .padding(.horizontal, AppSpacing.lg)
                }
            }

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

            if !history.isEmpty {
                AppSectionHeader(title: "模考历史", subtitle: "\(history.count) 次")
                ForEach(history, id: \.attemptId) { item in
                    HStack {
                        VStack(alignment: .leading, spacing: 3) {
                            Text(item.paperTitle ?? "试卷")
                                .font(.system(size: 13, weight: .medium))
                            Text(item.submittedAt ?? item.startedAt ?? "")
                                .font(.system(size: 11))
                                .foregroundColor(AppColor.textSecondary)
                        }
                        Spacer()
                        Text("\(formatScore(item.obtainedScore))/\(formatScore(item.totalScore))")
                            .font(.system(size: 13, weight: .bold, design: .rounded))
                            .foregroundColor(AppColor.primary)
                    }
                    .appCardStyle(radius: AppRadius.md, padding: AppSpacing.md)
                    .padding(.horizontal, AppSpacing.lg)
                }
            }

            DeckQuickToolsSection(token: appState.token)
                .padding(.horizontal, AppSpacing.lg)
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
                Text("答对 \(report.correctCount ?? 0) 题 · 答错 \(report.wrongCount ?? 0) 题 · 待评简答 \(report.pendingEssayCount ?? 0) 题")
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
                    Text("\(item.correct ?? 0)/\(item.total ?? 0) · \(String(format: "%.1f%%", item.accuracyPercent ?? 0))")
                        .font(.system(size: 12))
                        .foregroundColor(AppColor.textSecondary)
                }
                .appCardStyle(radius: AppRadius.md, padding: AppSpacing.md)
                .padding(.horizontal, AppSpacing.lg)
            }

            VStack(spacing: AppSpacing.sm) {
                if (report.pendingEssayCount ?? 0) > 0 {
                    Button {
                        Task { await gradeEssays(attemptId: report.attemptId) }
                    } label: {
                        Text("AI 批改简答题")
                            .font(.system(size: 15, weight: .semibold))
                            .foregroundColor(.white)
                            .frame(maxWidth: .infinity)
                            .frame(height: 44)
                            .background(AppColor.info)
                            .clipShape(RoundedRectangle(cornerRadius: AppRadius.md, style: .continuous))
                    }
                    .buttonStyle(.plain)
                }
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

                Button {
                    Task { await packWrongToDeck(attemptId: report.attemptId) }
                } label: {
                    Text("错题打包为专项卡组")
                        .font(.system(size: 15, weight: .semibold))
                        .foregroundColor(AppColor.primary)
                        .frame(maxWidth: .infinity)
                        .frame(height: 44)
                        .background(AppColor.primary.opacity(0.12))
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
            inProgress = (try? await V2ApiService.shared.listInProgressAttempts(token: appState.token)) ?? []
            history = (try? await V2ApiService.shared.examHistory(token: appState.token)) ?? []
        } catch {
            errorMessage = error.localizedDescription
        }
        isLoading = false
    }

    @MainActor
    private func resumeAttempt(attemptId: Int) async {
        isLoading = true
        errorMessage = nil
        do {
            let resumed = try await V2ApiService.shared.resumeExamAttempt(attemptId: attemptId, token: appState.token)
            session = resumed
            var restored: [Int: String] = [:]
            for q in resumed.questions {
                if let ans = q.userAnswer, !ans.isEmpty {
                    restored[q.questionId] = ans
                }
            }
            answers = restored
            report = nil
        } catch {
            errorMessage = error.localizedDescription
        }
        isLoading = false
    }

    @MainActor
    private func discardAttempt(attemptId: Int) async {
        do {
            try await V2ApiService.shared.discardExamAttempt(attemptId: attemptId, token: appState.token)
            inProgress.removeAll { $0.attemptId == attemptId }
            errorMessage = "已放弃该次模考"
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    @MainActor
    private func gradeEssays(attemptId: Int) async {
        do {
            _ = try await V2ApiService.shared.examGradeEssays(attemptId: attemptId, token: appState.token)
            errorMessage = "简答题 AI 批改已完成"
        } catch {
            errorMessage = error.localizedDescription
        }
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
            _ = try await V2ApiService.shared.examConvertWrongToCards(
                attemptId: attemptId,
                questionIds: nil,
                syncToScheduler: true,
                token: appState.token
            )
            errorMessage = "错题已转存并回流复习调度"
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    @MainActor
    private func packWrongToDeck(attemptId: Int) async {
        do {
            _ = try await V2ApiService.shared.createDeckFromExamAttempt(
                attemptId: attemptId,
                token: appState.token
            )
            errorMessage = "已打包为专项卡组，可在卡组列表中开刷"
        } catch {
            errorMessage = error.localizedDescription
        }
    }
}

// MARK: - v5.4 卡组快捷工具（硬骨头瘦身 / 合并 / 文本导入预演与一键入库）

private struct DeckQuickToolsSection: View {
    let token: String
    @State private var expanded = false
    @State private var targetDeckId = ""
    @State private var sourceDeckId = ""
    @State private var importText = ""
    @State private var statusMessage: String?

    var body: some View {
        VStack(alignment: .leading, spacing: AppSpacing.sm) {
            HStack {
                Text("卡组快捷工具")
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundColor(AppColor.textPrimary)
                Spacer()
                Button(expanded ? "收起" : "展开") {
                    expanded.toggle()
                }
                .font(.system(size: 13))
            }

            if expanded {
                if let msg = statusMessage {
                    Text(msg)
                        .font(.system(size: 12))
                        .foregroundColor(AppColor.primary)
                }

                HStack(spacing: 8) {
                    TextField("目标卡组 ID", text: $targetDeckId)
                        .keyboardType(.numberPad)
                        .padding(8)
                        .background(AppColor.subtleBackground)
                        .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))
                    TextField("源卡组 ID（合并）", text: $sourceDeckId)
                        .keyboardType(.numberPad)
                        .padding(8)
                        .background(AppColor.subtleBackground)
                        .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))
                }

                HStack(spacing: 8) {
                    Button("移出已掌握") {
                        guard let tid = Int(targetDeckId.trimmingCharacters(in: .whitespaces)) else {
                            statusMessage = "请输入有效的目标卡组 ID"
                            return
                        }
                        Task {
                            do {
                                _ = try await V2ApiService.shared.pruneMasteredFromDeck(deckId: tid, token: token)
                                statusMessage = "已移出卡组 #\(tid) 内已掌握卡片"
                            } catch {
                                statusMessage = error.localizedDescription
                            }
                        }
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 8)
                    .background(AppColor.primary.opacity(0.12))
                    .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))

                    Button("合并卡组") {
                        guard let tid = Int(targetDeckId.trimmingCharacters(in: .whitespaces)),
                              let sid = Int(sourceDeckId.trimmingCharacters(in: .whitespaces)) else {
                            statusMessage = "请输入有效的目标/源卡组 ID"
                            return
                        }
                        Task {
                            do {
                                _ = try await V2ApiService.shared.mergeDecks(targetDeckId: tid, sourceDeckId: sid, token: token)
                                statusMessage = "已将 #\(sid) 合并至 #\(tid)"
                            } catch {
                                statusMessage = error.localizedDescription
                            }
                        }
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 8)
                    .background(AppColor.primary.opacity(0.12))
                    .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))
                }
                .font(.system(size: 13, weight: .medium))

                TextEditor(text: $importText)
                    .frame(height: 80)
                    .padding(4)
                    .background(AppColor.subtleBackground)
                    .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))

                HStack(spacing: 8) {
                    Button("导入预演") {
                        let content = importText.trimmingCharacters(in: .whitespacesAndNewlines)
                        guard !content.isEmpty else {
                            statusMessage = "请先粘贴待导入文本"
                            return
                        }
                        Task {
                            do {
                                _ = try await V2ApiService.shared.previewDeckImport(content: content, token: token)
                                statusMessage = "预演解析完成，格式有效"
                            } catch {
                                statusMessage = error.localizedDescription
                            }
                        }
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 8)
                    .background(AppColor.primary.opacity(0.12))
                    .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))

                    Button("一键入库") {
                        guard let tid = Int64(targetDeckId.trimmingCharacters(in: .whitespaces)),
                              !importText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else {
                            statusMessage = "请填写目标卡组 ID 与导入文本"
                            return
                        }
                        Task {
                            do {
                                _ = try await V2ApiService.shared.importDeckText(deckId: tid, content: importText, token: token)
                                statusMessage = "已一键入库至卡组 #\(tid)"
                            } catch {
                                statusMessage = error.localizedDescription
                            }
                        }
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 8)
                    .background(AppColor.primary)
                    .foregroundColor(.white)
                    .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))
                }
                .font(.system(size: 13, weight: .medium))
            }
        }
        .appCardStyle(radius: AppRadius.lg, padding: AppSpacing.md)
    }
}
