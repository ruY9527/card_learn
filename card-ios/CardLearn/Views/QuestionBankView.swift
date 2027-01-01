import SwiftUI

/// v7.2 - v7.4 学习端统一题库与双向题卡闭环刷题中心
struct QuestionBankView: View {
    var presetSubjectId: Int? = nil
    var presetChapterId: Int? = nil
    var presetCardId: Int? = nil

    @EnvironmentObject var appState: AppState
    @State private var todaySummary: QuestionTodaySummaryVO?
    @State private var bankStats: QuestionBankStatsVO?
    @State private var sources: [QuestionSourceVO] = []
    @State private var questions: [QuestionVO] = []
    @State private var total = 0
    @State private var pageNum = 1
    @State private var drillFilter: String = ""
    @State private var selectedSourceId: Int?
    @State private var keyword = ""
    @State private var isLoading = false
    @State private var message: String?

    @State private var activeQuestion: QuestionVO?
    @State private var mistakeStats: QuestionMistakeStatsVO?
    @State private var showMistakeSheet = false

    private let pageSize = 20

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

                // 今日刷题摘要
                summaryCard
                    .padding(.horizontal, AppSpacing.lg)

                // 筛选条（单卡验真模式隐藏）
                if presetCardId == nil {
                    filterSection
                        .padding(.horizontal, AppSpacing.lg)
                }

                if isLoading && questions.isEmpty {
                    LoadingSection()
                } else if questions.isEmpty {
                    AppEmptyStateView(
                        icon: "checklist",
                        title: "暂无匹配题目",
                        subtitle: presetCardId != nil ? "该卡片暂未关联真题，可返回卡片用 AI 生成巩固题" : "切换筛选条件或下拉刷新试试"
                    )
                } else {
                    LazyVStack(spacing: 10) {
                        ForEach(questions) { q in
                            questionRow(q)
                        }
                        if presetCardId == nil && questions.count < total {
                            LoadMoreButton {
                                Task { await loadMore() }
                            }
                        }
                    }
                    .padding(.horizontal, AppSpacing.lg)
                }
            }
            .padding(.vertical, AppSpacing.md)
        }
        .background(AppColor.pageBackground)
        .navigationTitle(presetCardId != nil ? "关联真题验真" : "统一题库刷题")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .navigationBarTrailing) {
                Button("错因统计") {
                    Task { await loadMistakeStats() }
                }
            }
        }
        .refreshable {
            await reload()
        }
        .navigationDestination(item: $activeQuestion) { q in
            QuestionAttemptDetailView(question: q)
        }
        .sheet(isPresented: $showMistakeSheet) {
            NavigationStack {
                ScrollView {
                    VStack(alignment: .leading, spacing: AppSpacing.md) {
                        Text("累计待攻克错题：\(mistakeStats?.totalWrong ?? 0) 题")
                            .font(.system(size: 16, weight: .semibold))

                        if let reasons = mistakeStats?.byReason, !reasons.isEmpty {
                            AppSectionHeader(title: "按错因分布")
                            ForEach(reasons) { item in
                                HStack {
                                    Text(item.label ?? item.key ?? "未分类")
                                    Spacer()
                                    Text("\(item.count ?? 0) 题")
                                        .font(.system(size: 13, weight: .semibold))
                                        .foregroundColor(AppColor.error)
                                }
                                .appCardStyle(radius: AppRadius.sm, padding: AppSpacing.md)
                            }
                        }

                        if let subjects = mistakeStats?.bySubject, !subjects.isEmpty {
                            AppSectionHeader(title: "按科目分布")
                            ForEach(subjects) { item in
                                HStack {
                                    Text(item.label ?? item.key ?? "未分类")
                                    Spacer()
                                    Text("\(item.count ?? 0) 题")
                                        .font(.system(size: 13, weight: .semibold))
                                        .foregroundColor(AppColor.primary)
                                }
                                .appCardStyle(radius: AppRadius.sm, padding: AppSpacing.md)
                            }
                        }
                    }
                    .padding(AppSpacing.lg)
                }
                .navigationTitle("错题归因统计")
                .navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    ToolbarItem(placement: .navigationBarTrailing) {
                        Button("关闭") { showMistakeSheet = false }
                    }
                }
            }
        }
        .task {
            await reload()
        }
    }

    private var summaryCard: some View {
        VStack(spacing: 10) {
            HStack(spacing: AppSpacing.sm) {
                qbMetric("今日已刷", "\(todaySummary?.todayAttemptCount ?? 0)", AppColor.primary)
                qbMetric("今日正确率", "\(todaySummary?.todayAccuracyRate ?? 0)%", AppColor.success)
                qbMetric("待攻克错题", "\(todaySummary?.totalWrongCount ?? (bankStats?.userWrongCount ?? 0))", AppColor.error)
                qbMetric("收藏题目", "\(todaySummary?.totalFavoritedCount ?? (bankStats?.userFavoritedCount ?? 0))", AppColor.gold)
            }
            if let totalQ = bankStats?.totalQuestions, let realQ = bankStats?.realExamQuestions {
                Text("题库总计 \(totalQ) 题 · 历年真题 \(realQ) 题 · 已关联知识卡 \(bankStats?.linkedQuestions ?? 0) 题")
                    .font(.system(size: 11))
                    .foregroundColor(AppColor.textSecondary)
            }
        }
        .appCardStyle()
    }

    private func qbMetric(_ title: String, _ value: String, _ color: Color) -> some View {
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

    private var filterSection: some View {
        VStack(spacing: 10) {
            Picker("刷题筛选", selection: $drillFilter) {
                Text("全部").tag("")
                Text("未做").tag("UNDO")
                Text("错题").tag("WRONG")
                Text("收藏").tag("FAVORITED")
            }
            .pickerStyle(.segmented)
            .onChange(of: drillFilter) { _ in
                Task { await reloadQuestionsOnly() }
            }

            HStack(spacing: 8) {
                TextField("搜索题干关键词...", text: $keyword)
                    .font(.system(size: 13))
                    .submitLabel(.search)
                    .onSubmit {
                        Task { await reloadQuestionsOnly() }
                    }
                    .padding(.horizontal, 10)
                    .padding(.vertical, 8)
                    .background(AppColor.cardBackground)
                    .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))

                if !sources.isEmpty {
                    Menu {
                        Button("全部题源") {
                            selectedSourceId = nil
                            Task { await reloadQuestionsOnly() }
                        }
                        ForEach(sources) { src in
                            Button(src.sourceName) {
                                selectedSourceId = src.sourceId
                                Task { await reloadQuestionsOnly() }
                            }
                        }
                    } label: {
                        Image(systemName: "line.3.horizontal.decrease.circle")
                            .font(.system(size: 20))
                            .foregroundColor(selectedSourceId != nil ? AppColor.primary : AppColor.textSecondary)
                    }
                }
            }
        }
    }

    private func questionRow(_ q: QuestionVO) -> some View {
        Button {
            activeQuestion = q
        } label: {
            VStack(alignment: .leading, spacing: 8) {
                HStack(spacing: 6) {
                    Text(q.questionType ?? "SINGLE")
                        .font(.system(size: 10, weight: .bold))
                        .foregroundColor(AppColor.primary)
                        .padding(.horizontal, 6)
                        .padding(.vertical, 2)
                        .background(AppColor.primarySoft)
                        .clipShape(Capsule())

                    if let src = q.sourceName, !src.isEmpty {
                        Text(src)
                            .font(.system(size: 10))
                            .foregroundColor(AppColor.textSecondary)
                            .lineLimit(1)
                    }
                    if let year = q.sourceYear {
                        Text("\(year)年")
                            .font(.system(size: 10, weight: .semibold))
                            .foregroundColor(AppColor.warning)
                    }
                    Spacer()
                    if let last = q.userStat?.lastIsCorrect {
                        Image(systemName: last == 1 ? "checkmark.circle.fill" : "xmark.circle.fill")
                            .foregroundColor(last == 1 ? AppColor.success : AppColor.error)
                            .font(.system(size: 14))
                    }
                    if q.userStat?.favorited == 1 {
                        Image(systemName: "star.fill")
                            .foregroundColor(AppColor.gold)
                            .font(.system(size: 12))
                    }
                }

                Text(q.stem.replacingOccurrences(of: "\\n", with: "\n"))
                    .font(.system(size: 14, weight: .medium))
                    .foregroundColor(AppColor.textPrimary)
                    .multilineTextAlignment(.leading)
                    .lineLimit(3)

                HStack {
                    if let subject = q.subjectName {
                        Text(subject)
                            .font(.system(size: 11))
                            .foregroundColor(AppColor.textSecondary)
                    }
                    Spacer()
                    if let count = q.cardLinks?.count, count > 0 {
                        Text("关联 \(count) 张卡")
                            .font(.system(size: 11, weight: .medium))
                            .foregroundColor(AppColor.info)
                    }
                }
            }
            .appCardStyle(radius: AppRadius.md, padding: AppSpacing.md)
        }
        .buttonStyle(.plain)
    }

    @MainActor
    private func reload() async {
        isLoading = true
        message = nil
        let token = appState.token
        todaySummary = try? await QuestionAndV7ApiService.shared.getTodaySummary(token: token)
        bankStats = try? await QuestionAndV7ApiService.shared.getStats(token: token)
        sources = (try? await QuestionAndV7ApiService.shared.listSources(subjectId: presetSubjectId, token: token)) ?? []
        await reloadQuestionsOnly()
        isLoading = false
    }

    @MainActor
    private func reloadQuestionsOnly() async {
        pageNum = 1
        do {
            if let cardId = presetCardId {
                let summary = try await QuestionAndV7ApiService.shared.getQuestionsByCard(cardId: cardId, token: appState.token)
                questions = summary.questions ?? []
                total = summary.totalCount ?? questions.count
            } else {
                let page = try await QuestionAndV7ApiService.shared.drillQuestions(
                    subjectId: presetSubjectId,
                    chapterId: presetChapterId,
                    sourceId: selectedSourceId,
                    keyword: keyword.trimmingCharacters(in: .whitespaces).isEmpty ? nil : keyword.trimmingCharacters(in: .whitespaces),
                    drillFilter: drillFilter.isEmpty ? nil : drillFilter,
                    pageNum: 1,
                    pageSize: pageSize,
                    token: appState.token
                )
                questions = page.records
                total = page.total
            }
        } catch {
            message = error.localizedDescription
        }
    }

    @MainActor
    private func loadMore() async {
        let next = pageNum + 1
        do {
            let page = try await QuestionAndV7ApiService.shared.drillQuestions(
                subjectId: presetSubjectId,
                chapterId: presetChapterId,
                sourceId: selectedSourceId,
                keyword: keyword.trimmingCharacters(in: .whitespaces).isEmpty ? nil : keyword.trimmingCharacters(in: .whitespaces),
                drillFilter: drillFilter.isEmpty ? nil : drillFilter,
                pageNum: next,
                pageSize: pageSize,
                token: appState.token
            )
            questions.append(contentsOf: page.records)
            total = page.total
            pageNum = next
        } catch {
            message = error.localizedDescription
        }
    }

    @MainActor
    private func loadMistakeStats() async {
        do {
            mistakeStats = try await QuestionAndV7ApiService.shared.getMistakeStats(token: appState.token)
            showMistakeSheet = true
        } catch {
            message = error.localizedDescription
        }
    }
}

extension QuestionVO: Hashable {
    static func == (lhs: QuestionVO, rhs: QuestionVO) -> Bool { lhs.questionId == rhs.questionId }
    func hash(into hasher: inout Hasher) { hasher.combine(questionId) }
}

/// 单题作答与双向闭环详情页
struct QuestionAttemptDetailView: View {
    let question: QuestionVO
    @EnvironmentObject var appState: AppState
    @State private var detail: QuestionVO?
    @State private var selectedAnswer = ""
    @State private var attemptResult: QuestionAttemptResultVO?
    @State private var related: [QuestionVO] = []
    @State private var isFavorited = false
    @State private var personalNote = ""
    @State private var mistakeReason = ""
    @State private var message: String?
    @State private var isSubmitting = false
    @State private var startTime = Date()

    private var current: QuestionVO { detail ?? question }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: AppSpacing.md) {
                if let message = message {
                    Text(message)
                        .font(.system(size: 13))
                        .foregroundColor(AppColor.primary)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(AppSpacing.md)
                        .background(AppColor.primarySoft)
                        .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))
                }

                // 题干与来源
                VStack(alignment: .leading, spacing: 10) {
                    HStack {
                        Text(current.questionType ?? "SINGLE")
                            .font(.system(size: 11, weight: .bold))
                            .foregroundColor(AppColor.primary)
                        if let src = current.sourceName {
                            Text("· \(src)")
                                .font(.system(size: 11))
                                .foregroundColor(AppColor.textSecondary)
                        }
                        Spacer()
                        Button {
                            Task { await toggleFavorite() }
                        } label: {
                            Image(systemName: isFavorited ? "star.fill" : "star")
                                .foregroundColor(isFavorited ? AppColor.gold : AppColor.textSecondary)
                        }
                    }

                    if let mat = current.materialContent, !mat.isEmpty {
                        Text(mat.replacingOccurrences(of: "\\n", with: "\n"))
                            .font(.system(size: 12))
                            .foregroundColor(AppColor.textMedium)
                            .padding(10)
                            .background(AppColor.subtleBackground)
                            .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))
                    }

                    Text(current.stem.replacingOccurrences(of: "\\n", with: "\n"))
                        .font(.system(size: 16, weight: .semibold))
                        .foregroundColor(AppColor.textPrimary)

                    // 选项或文本输入
                    if let opts = current.options, !opts.isEmpty {
                        VStack(spacing: 8) {
                            ForEach(Array(opts.enumerated()), id: \.offset) { _, opt in
                                let key = opt.key ?? ""
                                let isSelected = selectedAnswer.contains(key)
                                Button {
                                    if (current.questionType ?? "") == "MULTIPLE" {
                                        if isSelected {
                                            selectedAnswer = selectedAnswer.replacingOccurrences(of: key, with: "")
                                        } else {
                                            selectedAnswer = String((selectedAnswer + key).sorted())
                                        }
                                    } else {
                                        selectedAnswer = key
                                    }
                                } label: {
                                    HStack(alignment: .top, spacing: 10) {
                                        Text(key)
                                            .font(.system(size: 13, weight: .bold))
                                            .foregroundColor(isSelected ? .white : AppColor.primary)
                                            .frame(width: 24, height: 24)
                                            .background(isSelected ? AppColor.primary : AppColor.primarySoft)
                                            .clipShape(Circle())
                                        Text((opt.text ?? "").replacingOccurrences(of: "\\n", with: "\n"))
                                            .font(.system(size: 14))
                                            .foregroundColor(AppColor.textPrimary)
                                            .multilineTextAlignment(.leading)
                                        Spacer()
                                    }
                                    .padding(10)
                                    .background(isSelected ? AppColor.primarySoft.opacity(0.6) : AppColor.subtleBackground)
                                    .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    } else {
                        TextField("输入你的答案（如 A、正确 或简答要点）", text: $selectedAnswer)
                            .font(.system(size: 14))
                            .padding(AppSpacing.md)
                            .background(AppColor.subtleBackground)
                            .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))
                    }

                    Button {
                        Task { await submit() }
                    } label: {
                        Text(isSubmitting ? "判分中..." : "提交作答")
                            .font(.system(size: 15, weight: .semibold))
                            .foregroundColor(.white)
                            .frame(maxWidth: .infinity)
                            .frame(height: 44)
                            .background(selectedAnswer.isEmpty || isSubmitting ? AppColor.disabledText : AppColor.primary)
                            .clipShape(RoundedRectangle(cornerRadius: AppRadius.md, style: .continuous))
                    }
                    .buttonStyle(.plain)
                    .disabled(selectedAnswer.isEmpty || isSubmitting)
                }
                .appCardStyle()

                // 判分结果与假会预警
                if let res = attemptResult {
                    VStack(alignment: .leading, spacing: 10) {
                        HStack {
                            Label(
                                res.isCorrect == 1 ? "回答正确" : "回答有误",
                                systemImage: res.isCorrect == 1 ? "checkmark.seal.fill" : "xmark.seal.fill"
                            )
                            .font(.system(size: 16, weight: .bold))
                            .foregroundColor(res.isCorrect == 1 ? AppColor.success : AppColor.error)
                            Spacer()
                            if let exp = res.expAwarded, exp > 0 {
                                Text("+\(exp) EXP")
                                    .font(.system(size: 12, weight: .semibold))
                                    .foregroundColor(AppColor.gold)
                            }
                        }
                        Text("参考答案：\(res.correctAnswer ?? "--")")
                            .font(.system(size: 13, weight: .semibold))
                        if let analysis = res.analysis, !analysis.isEmpty {
                            Text(analysis.replacingOccurrences(of: "\\n", with: "\n"))
                                .font(.system(size: 13))
                                .foregroundColor(AppColor.textMedium)
                        }

                        // 假会预警 + 一键降级
                        if res.fakeMasteryWarning == true {
                            VStack(alignment: .leading, spacing: 6) {
                                Text("假会预警：本题关联的已掌握卡片可能需要重新巩固")
                                    .font(.system(size: 12, weight: .semibold))
                                    .foregroundColor(AppColor.error)
                                if let ids = res.fakeMasteryCardIds {
                                    ForEach(ids, id: \.self) { cid in
                                        Button("将卡片 #\(cid) 降级并立即加入复习") {
                                            Task { await demoteCard(cardId: cid) }
                                        }
                                        .font(.system(size: 12, weight: .semibold))
                                        .foregroundColor(AppColor.warning)
                                    }
                                }
                            }
                            .padding(10)
                            .background(AppColor.errorLight)
                            .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))
                        }
                    }
                    .appCardStyle()
                }

                // 错因标签与解题心得
                VStack(alignment: .leading, spacing: 10) {
                    Text("错因与解题心得")
                        .font(.system(size: 15, weight: .semibold))
                    TextField("错因标签（如：概念混淆 / 粗心 / 计算错）", text: $mistakeReason)
                        .font(.system(size: 13))
                        .padding(10)
                        .background(AppColor.subtleBackground)
                        .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))
                    TextField("记录解题心得（会桥接回关联知识卡）", text: $personalNote)
                        .font(.system(size: 13))
                        .padding(10)
                        .background(AppColor.subtleBackground)
                        .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))
                    HStack(spacing: 10) {
                        Button("保存心得") {
                            Task { await saveNote() }
                        }
                        .buttonStyle(CompactActionButtonStyle(tint: AppColor.primary))

                        Button("AI 提炼知识卡") {
                            Task { await generateCard() }
                        }
                        .buttonStyle(CompactActionButtonStyle(tint: AppColor.success))
                    }
                }
                .appCardStyle()

                // 关联知识卡片溯源
                if let links = current.cardLinks, !links.isEmpty {
                    VStack(alignment: .leading, spacing: 8) {
                        Text("关联知识卡片（\(links.count)）")
                            .font(.system(size: 15, weight: .semibold))
                        ForEach(links) { link in
                            VStack(alignment: .leading, spacing: 4) {
                                HStack {
                                    Text(link.relationRole ?? "PRIMARY")
                                        .font(.system(size: 10, weight: .bold))
                                        .foregroundColor(AppColor.info)
                                    Spacer()
                                    if let cid = link.cardId, link.userMasteryStatus == 2 {
                                        Button("假会降级") {
                                            Task { await demoteCard(cardId: cid) }
                                        }
                                        .font(.system(size: 11))
                                        .foregroundColor(AppColor.warning)
                                    }
                                }
                                Text((link.cardFront ?? "卡片 #\(link.cardId ?? 0)").replacingOccurrences(of: "\\n", with: "\n"))
                                    .font(.system(size: 13))
                                    .lineLimit(2)
                            }
                            .padding(10)
                            .background(AppColor.subtleBackground)
                            .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))
                        }
                    }
                    .appCardStyle()
                }

                // 相关变式题
                if !related.isEmpty {
                    VStack(alignment: .leading, spacing: 8) {
                        Text("同母题变式 / 相关真题")
                            .font(.system(size: 15, weight: .semibold))
                        ForEach(related) { rq in
                            Text("· \(rq.stem.replacingOccurrences(of: "\\n", with: " "))")
                                .font(.system(size: 12))
                                .foregroundColor(AppColor.textMedium)
                                .lineLimit(2)
                        }
                    }
                    .appCardStyle()
                }
            }
            .padding(AppSpacing.lg)
        }
        .background(AppColor.pageBackground)
        .navigationTitle("题目详情")
        .navigationBarTitleDisplayMode(.inline)
        .task {
            await loadDetail()
        }
    }

    @MainActor
    private func loadDetail() async {
        let token = appState.token
        if let d = try? await QuestionAndV7ApiService.shared.getQuestionDetail(questionId: question.questionId, token: token) {
            detail = d
            isFavorited = d.userStat?.favorited == 1
            personalNote = d.userStat?.personalNote ?? ""
            mistakeReason = d.userStat?.lastMistakeReason ?? ""
        }
        related = (try? await QuestionAndV7ApiService.shared.getRelatedQuestions(questionId: question.questionId, limit: 4, token: token)) ?? []
        startTime = Date()
    }

    @MainActor
    private func submit() async {
        isSubmitting = true
        message = nil
        let spent = max(1, Int(Date().timeIntervalSince(startTime)))
        do {
            attemptResult = try await QuestionAndV7ApiService.shared.submitAttempt(
                questionId: question.questionId,
                userAnswer: selectedAnswer,
                mistakeReasonTag: mistakeReason.isEmpty ? nil : mistakeReason,
                spentSeconds: spent,
                token: appState.token
            )
        } catch {
            message = error.localizedDescription
        }
        isSubmitting = false
    }

    @MainActor
    private func toggleFavorite() async {
        let next = isFavorited ? 0 : 1
        do {
            _ = try await QuestionAndV7ApiService.shared.updateUserStat(
                questionId: question.questionId,
                favorited: next,
                token: appState.token
            )
            isFavorited = next == 1
            message = isFavorited ? "已收藏该题" : "已取消收藏"
        } catch {
            message = error.localizedDescription
        }
    }

    @MainActor
    private func saveNote() async {
        do {
            _ = try await QuestionAndV7ApiService.shared.updateUserStat(
                questionId: question.questionId,
                personalNote: personalNote,
                lastMistakeReason: mistakeReason,
                token: appState.token
            )
            message = "心得与错因已保存"
        } catch {
            message = error.localizedDescription
        }
    }

    @MainActor
    private func demoteCard(cardId: Int) async {
        do {
            try await QuestionAndV7ApiService.shared.demoteCardForReview(cardId: cardId, token: appState.token)
            message = "已将卡片 #\(cardId) 重置为待巩固并加入今日复习队列"
        } catch {
            message = error.localizedDescription
        }
    }

    @MainActor
    private func generateCard() async {
        do {
            let draft = try await QuestionAndV7ApiService.shared.generateCardFromQuestion(questionId: question.questionId, token: appState.token)
            message = "已提炼知识卡：\(draft.frontContent ?? "新卡片")"
        } catch {
            message = error.localizedDescription
        }
    }
}
