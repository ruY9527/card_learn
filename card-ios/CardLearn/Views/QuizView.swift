import SwiftUI

/// v1.6 冲刺快测：模式选择 / 逐题自评作答 / 诊断报告 / 历史记录
struct QuizView: View {
    var presetSubjectId: Int? = nil
    var presetChapterId: Int? = nil

    @EnvironmentObject var appState: AppState
    @State private var mode: String = "WEAK_FIRST"
    @State private var count: Int = 10
    @State private var syncToSm2: Bool = true
    @State private var session: QuizStartVO?
    @State private var currentIndex = 0
    @State private var showAnswer = false
    @State private var itemStartTime = Date()
    @State private var report: QuizReportVO?
    @State private var history: [QuizHistoryVO] = []
    @State private var isLoading = false
    @State private var errorMessage: String?

    var body: some View {
        ScrollView {
            VStack(spacing: AppSpacing.md) {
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
                    reportView(report)
                } else if let session = session {
                    takingView(session)
                } else {
                    setupView
                }
            }
            .padding(.vertical, AppSpacing.md)
        }
        .background(AppColor.pageBackground)
        .navigationTitle("冲刺快测")
        .navigationBarTitleDisplayMode(.inline)
        .overlay {
            if isLoading { LoadingSection() }
        }
        .task {
            if presetChapterId != nil {
                mode = "CHAPTER"
            }
            await loadHistory()
        }
    }

    private var setupView: some View {
        VStack(alignment: .leading, spacing: AppSpacing.md) {
            VStack(alignment: .leading, spacing: 12) {
                Text("快测配置")
                    .font(.system(size: 16, weight: .semibold))
                    .foregroundColor(AppColor.textPrimary)

                Picker("出题模式", selection: $mode) {
                    Text("薄弱优先").tag("WEAK_FIRST")
                    Text("章节专项").tag("CHAPTER")
                    Text("随机抽测").tag("RANDOM")
                }
                .pickerStyle(.segmented)

                Stepper("题量：\(count) 张", value: $count, in: 5...50, step: 5)
                    .font(.system(size: 14))

                Toggle("交卷后同步至记忆调度", isOn: $syncToSm2)
                    .font(.system(size: 14))

                Button {
                    Task { await startQuiz() }
                } label: {
                    Text("开始快测")
                        .font(.system(size: 15, weight: .semibold))
                        .foregroundColor(.white)
                        .frame(maxWidth: .infinity)
                        .frame(height: 44)
                        .background(AppColor.primary)
                        .clipShape(RoundedRectangle(cornerRadius: AppRadius.md, style: .continuous))
                }
                .buttonStyle(.plain)
            }
            .appCardStyle()
            .padding(.horizontal, AppSpacing.lg)

            AppSectionHeader(title: "最近快测记录", subtitle: "\(history.count) 次")
            if history.isEmpty {
                AppEmptyStateView(icon: "timer", title: "暂无快测记录")
            } else {
                LazyVStack(spacing: 8) {
                    ForEach(history, id: \.sessionId) { item in
                        Button {
                            Task { await loadReport(sessionId: item.sessionId) }
                        } label: {
                            HStack {
                                VStack(alignment: .leading, spacing: 3) {
                                    Text("模式：\(item.mode) · \(item.totalCount ?? 0) 题")
                                        .font(.system(size: 14, weight: .medium))
                                        .foregroundColor(AppColor.textPrimary)
                                    Text(item.startTime ?? "")
                                        .font(.system(size: 11))
                                        .foregroundColor(AppColor.textSecondary)
                                }
                                Spacer()
                                Text("\(item.score ?? 0) 分")
                                    .font(.system(size: 15, weight: .bold, design: .rounded))
                                    .foregroundColor(AppColor.primary)
                            }
                            .appCardStyle(radius: AppRadius.md, padding: AppSpacing.md)
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(.horizontal, AppSpacing.lg)
            }
        }
    }

    private func takingView(_ session: QuizStartVO) -> some View {
        let item = session.items[min(currentIndex, max(0, session.items.count - 1))]
        let progress = session.items.isEmpty ? 0 : Double(currentIndex + 1) / Double(session.items.count)
        return VStack(spacing: AppSpacing.md) {
            VStack(spacing: 8) {
                HStack {
                    Text("第 \(currentIndex + 1) / \(session.items.count) 题")
                        .font(.system(size: 13, weight: .semibold))
                        .foregroundColor(AppColor.primary)
                    Spacer()
                    Text(session.mode)
                        .font(.system(size: 11))
                        .foregroundColor(AppColor.textSecondary)
                }
                AppProgressBar(progress: progress, foregroundColor: AppColor.primary)
            }
            .padding(.horizontal, AppSpacing.lg)

            VStack(alignment: .leading, spacing: 14) {
                Text(item.frontContent.replacingOccurrences(of: "\\n", with: "\n"))
                    .font(.system(size: 17, weight: .semibold))
                    .foregroundColor(AppColor.textPrimary)

                Divider()

                if showAnswer {
                    Text((item.backContent ?? "暂无答案").replacingOccurrences(of: "\\n", with: "\n"))
                        .font(.system(size: 15))
                        .foregroundColor(AppColor.textMedium)
                } else {
                    Button {
                        showAnswer = true
                    } label: {
                        Text("点击显示参考答案")
                            .font(.system(size: 14, weight: .medium))
                            .foregroundColor(AppColor.primary)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 24)
                            .background(AppColor.primarySoft)
                            .clipShape(RoundedRectangle(cornerRadius: AppRadius.md, style: .continuous))
                    }
                    .buttonStyle(.plain)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .appCardStyle()
            .padding(.horizontal, AppSpacing.lg)

            HStack(spacing: 10) {
                gradeButton(title: "不会", status: 0, color: AppColor.error, session: session, item: item)
                gradeButton(title: "模糊", status: 1, color: AppColor.warning, session: session, item: item)
                gradeButton(title: "掌握", status: 2, color: AppColor.success, session: session, item: item)
            }
            .padding(.horizontal, AppSpacing.lg)

            Button("提前交卷") {
                Task { await finishQuiz(sessionId: session.sessionId) }
            }
            .font(.system(size: 13))
            .foregroundColor(AppColor.textSecondary)
        }
    }

    private func gradeButton(title: String, status: Int, color: Color, session: QuizStartVO, item: QuizItemVO) -> some View {
        Button {
            Task { await submitAnswer(session: session, item: item, status: status) }
        } label: {
            Text(title)
                .font(.system(size: 15, weight: .semibold))
                .foregroundColor(.white)
                .frame(maxWidth: .infinity)
                .frame(height: 44)
                .background(color)
                .clipShape(RoundedRectangle(cornerRadius: AppRadius.md, style: .continuous))
        }
        .buttonStyle(.plain)
    }

    private func reportView(_ report: QuizReportVO) -> some View {
        VStack(alignment: .leading, spacing: AppSpacing.md) {
            VStack(spacing: 8) {
                Text("\(report.score)")
                    .font(.system(size: 40, weight: .bold, design: .rounded))
                    .foregroundColor(.white)
                Text("掌握 \(report.correctCount) · 模糊 \(report.fuzzyCount) · 不会 \(report.wrongCount)")
                    .font(.system(size: 13))
                    .foregroundColor(.white.opacity(0.9))
                Text("耗时 \(report.timeSpentSec) 秒 · 作答 \(report.answeredCount)/\(report.totalCount)")
                    .font(.system(size: 12))
                    .foregroundColor(.white.opacity(0.75))
            }
            .frame(maxWidth: .infinity)
            .padding(AppSpacing.xl)
            .background(AppColor.primary)
            .clipShape(RoundedRectangle(cornerRadius: AppRadius.lg, style: .continuous))
            .padding(.horizontal, AppSpacing.lg)

            if !report.chapterAccuracy.isEmpty {
                AppSectionHeader(title: "章节正确率")
                ForEach(report.chapterAccuracy, id: \.chapterName) { item in
                    HStack {
                        Text(item.chapterName ?? "未分类")
                            .font(.system(size: 13))
                        Spacer()
                        Text("\(item.correct)/\(item.total) · \(String(format: "%.0f%%", item.accuracy * (item.accuracy <= 1 ? 100 : 1)))")
                            .font(.system(size: 12))
                            .foregroundColor(AppColor.textSecondary)
                    }
                    .appCardStyle(radius: AppRadius.md, padding: AppSpacing.md)
                    .padding(.horizontal, AppSpacing.lg)
                }
            }

            Button("返回快测") {
                self.report = nil
                Task { await loadHistory() }
            }
            .font(.system(size: 14, weight: .semibold))
            .foregroundColor(AppColor.primary)
            .frame(maxWidth: .infinity)
            .padding(.top, 8)
        }
    }

    @MainActor
    private func loadHistory() async {
        do {
            let page = try await DeepStudyApiService.shared.quizHistory(pageNum: 1, pageSize: 15, token: appState.token)
            history = page.records
        } catch {
            // 历史为空或失败时不阻断开始快测
        }
    }

    @MainActor
    private func startQuiz() async {
        isLoading = true
        errorMessage = nil
        let dto = QuizStartDTO(
            mode: mode,
            subjectId: presetSubjectId,
            chapterId: presetChapterId,
            deckId: nil,
            count: count,
            timeLimitSec: count * 60
        )
        do {
            let started = try await DeepStudyApiService.shared.quizStart(dto: dto, token: appState.token)
            if started.items.isEmpty {
                errorMessage = "当前条件下暂无可用卡片"
            } else {
                session = started
                currentIndex = 0
                showAnswer = false
                itemStartTime = Date()
            }
        } catch {
            errorMessage = error.localizedDescription
        }
        isLoading = false
    }

    @MainActor
    private func submitAnswer(session: QuizStartVO, item: QuizItemVO, status: Int) async {
        let spent = max(1, Int(Date().timeIntervalSince(itemStartTime)))
        let dto = QuizAnswerDTO(seqNo: item.seqNo, resultStatus: status, timeSpentSec: spent)
        do {
            try await DeepStudyApiService.shared.quizAnswer(sessionId: session.sessionId, dto: dto, token: appState.token)
            if currentIndex + 1 < session.items.count {
                currentIndex += 1
                showAnswer = false
                itemStartTime = Date()
            } else {
                await finishQuiz(sessionId: session.sessionId)
            }
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    @MainActor
    private func finishQuiz(sessionId: Int) async {
        isLoading = true
        do {
            report = try await DeepStudyApiService.shared.quizFinish(sessionId: sessionId, syncToSm2: syncToSm2, token: appState.token)
            session = nil
        } catch {
            errorMessage = error.localizedDescription
        }
        isLoading = false
    }

    @MainActor
    private func loadReport(sessionId: Int) async {
        isLoading = true
        do {
            report = try await DeepStudyApiService.shared.quizReport(sessionId: sessionId, token: appState.token)
        } catch {
            errorMessage = error.localizedDescription
        }
        isLoading = false
    }
}
