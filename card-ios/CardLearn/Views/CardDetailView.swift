import SwiftUI

struct CardDetailView: View {
    @EnvironmentObject var appState: AppState
    @Environment(\.dismiss) private var dismiss

    let cardList: [Card]
    let currentIndex: Int
    let subjectId: Int
    let subjectName: String

    @State private var currentCardIndex: Int = 0
    @State private var isFlipped: Bool = false
    @State private var progress: Int = 0
    @State private var showFeedback: Bool = false
    @State private var showComments: Bool = false
    @State private var commentCount: Int = 0
    @State private var showError: Bool = false
    @State private var errorMessage: String = ""

    // AI 伴学（v1.5）
    @State private var showAiSheet: Bool = false
    @State private var aiAction: String = "explain"
    @State private var aiEnabled: Bool = false

    // FSRS 实时记忆保留率与四档间隔预览（v2.7）
    @State private var fsrsPreview: V2FsrsCardPreviewVO?

    // v7.2 - v7.4 双向题卡闭环：真题考频徽章与关联真题验真
    @State private var cardExamMeta: CardExamMetaVO?
    @State private var showLinkedQuestions: Bool = false

    private let apiService = LearningApiService.shared

    private var currentCard: Card? {
        if currentCardIndex >= 0 && currentCardIndex < cardList.count {
            return cardList[currentCardIndex]
        }
        return nil
    }

    private var totalCount: Int {
        cardList.count
    }

    var body: some View {
        VStack(spacing: 0) {
            // 顶部导航：返回 / 科目名+进度 / 下一张
            HStack(spacing: AppSpacing.md) {
                Button(action: { dismiss() }) {
                    Image(systemName: "chevron.left")
                        .font(.system(size: 18, weight: .semibold))
                        .foregroundColor(AppColor.primary)
                        .frame(width: 36, height: 36)
                        .background(AppColor.cardBackground)
                        .clipShape(Circle())
                }
                .buttonStyle(.plain)

                Spacer(minLength: 4)

                VStack(spacing: 4) {
                    Text(subjectName)
                        .font(.system(size: 15, weight: .semibold))
                        .foregroundColor(AppColor.textPrimary)
                        .onTapGesture(count: 2) {
                            dismiss()
                        }
                    Text("\(currentCardIndex + 1) / \(totalCount)")
                        .font(.system(size: 12, weight: .medium, design: .rounded))
                        .monospacedDigit()
                        .foregroundColor(AppColor.textSecondary)
                }

                Spacer(minLength: 4)

                Button(action: goToNext) {
                    Image(systemName: "chevron.right")
                        .font(.system(size: 18, weight: .semibold))
                        .foregroundColor(AppColor.primary)
                        .frame(width: 36, height: 36)
                        .background(AppColor.cardBackground)
                        .clipShape(Circle())
                }
                .buttonStyle(.plain)
            }
            .padding(.horizontal, AppSpacing.lg)
            .padding(.vertical, AppSpacing.md)
            .background(AppColor.cardBackground)

            AppProgressBar(
                progress: totalCount > 0 ? Double(currentCardIndex + 1) / Double(totalCount) : 0,
                height: 5
            )

            if let card = currentCard {
                // FSRS 实时记忆保留率标签 + v7.3/v7.4 真题考频徽章
                HStack(spacing: 8) {
                    if let preview = fsrsPreview {
                        HStack(spacing: 5) {
                            Image(systemName: "brain.head.profile")
                            Text("保留率 \(formatPercent(preview.currentRetrievabilityPercent))")
                            if let algo = preview.schedulerAlgorithm {
                                Text(algo)
                            }
                        }
                        .font(.system(size: 11, weight: .semibold))
                        .foregroundColor(AppColor.primary)
                        .padding(.horizontal, 10)
                        .padding(.vertical, 5)
                        .background(AppColor.primarySoft)
                        .clipShape(Capsule())
                    }

                    if let meta = cardExamMeta, (meta.totalCount ?? 0) > 0 {
                        Button {
                            showLinkedQuestions = true
                        } label: {
                            HStack(spacing: 4) {
                                Image(systemName: "flame.fill")
                                Text("关联 \(meta.totalCount ?? 0) 题" + ((meta.realExamCount ?? 0) > 0 ? " · 真题 \(meta.realExamCount ?? 0)" : ""))
                            }
                            .font(.system(size: 11, weight: .semibold))
                            .foregroundColor(AppColor.warning)
                            .padding(.horizontal, 10)
                            .padding(.vertical, 5)
                            .background(AppColor.warningLight)
                            .clipShape(Capsule())
                        }
                        .buttonStyle(.plain)
                    }
                    Spacer()
                }
                .padding(.horizontal, AppSpacing.lg)
                .padding(.top, AppSpacing.sm)

                // 统一 3D 翻转卡片
                UnifiedFlashcardView(
                    frontContent: card.frontContent,
                    backContent: card.backContent,
                    tags: card.tags ?? [],
                    starCount: card.difficultyLevel ?? 1,
                    isFlipped: $isFlipped,
                    onComment: {
                        showComments = true
                    },
                    onReport: {
                        showFeedback = true
                    },
                    onFlip: nil
                )
                .padding(.horizontal, AppSpacing.lg)
                .padding(.top, AppSpacing.lg)
                .gesture(
                    DragGesture(minimumDistance: 60)
                        .onEnded { value in
                            guard abs(value.translation.width) > abs(value.translation.height) * 1.4 else {
                                return
                            }
                            if value.translation.width > 80 {
                                goToPrev()
                            } else if value.translation.width < -80 {
                                goToNext()
                            }
                        }
                )

                Spacer(minLength: AppSpacing.md)

                // 掌握度评分条：未翻转显示"查看答案"，已翻转显示三档评分
                MasteryRatingBar(
                    isFlipped: isFlipped,
                    onShowAnswer: {
                        withAnimation(.spring(response: 0.42, dampingFraction: 0.78)) {
                            isFlipped = true
                        }
                    },
                    onRate: { status in
                        handleStatus(status)
                    }
                )
                .padding(.horizontal, AppSpacing.lg)
                .padding(.bottom, isFlipped && aiEnabled ? AppSpacing.sm : AppSpacing.lg)

                // FSRS 四档预计下次间隔
                if let preview = fsrsPreview, !preview.options.isEmpty {
                    HStack(spacing: 6) {
                        ForEach(preview.options, id: \.grade) { option in
                            VStack(spacing: 2) {
                                Text(option.label ?? "档位 \(option.grade)")
                                    .font(.system(size: 10))
                                    .foregroundColor(AppColor.textSecondary)
                                Text("\(option.intervalDays) 天")
                                    .font(.system(size: 12, weight: .semibold))
                                    .foregroundColor(AppColor.primary)
                            }
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 6)
                            .background(AppColor.subtleBackground)
                            .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))
                        }
                    }
                    .padding(.horizontal, AppSpacing.lg)
                    .padding(.bottom, AppSpacing.sm)
                }

                // AI 伴学入口：翻转后且服务端开启 AI 时展示
                if isFlipped && aiEnabled {
                    HStack(spacing: AppSpacing.sm) {
                        aiBarButton(title: "深入讲解", action: "explain")
                        aiBarButton(title: "易混对比", action: "compare")
                        aiBarButton(title: "费曼自测", action: "feynman")
                    }
                    .padding(.horizontal, AppSpacing.lg)
                    .padding(.bottom, AppSpacing.lg)
                }
            } else {
                VStack(spacing: 12) {
                    ProgressView()
                        .progressViewStyle(CircularProgressViewStyle(tint: AppColor.primary))
                    Text("加载中...")
                        .font(.system(size: 14))
                        .foregroundColor(AppColor.textSecondary)
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
            }
        }
        .background(AppColor.pageBackground)
        .navigationBarHidden(true)
        .toolbar(.hidden, for: .navigationBar)
        .navigationDestination(isPresented: $showFeedback) {
            if let card = currentCard {
                FeedbackView(cardId: card.cardId, cardContent: card.frontContent)
            }
        }
        .navigationDestination(isPresented: $showLinkedQuestions) {
            if let card = currentCard {
                QuestionBankView(presetSubjectId: card.subjectId, presetCardId: card.cardId)
            }
        }
        .sheet(isPresented: $showComments) {
            if let card = currentCard {
                // 游客不传 userId=0：未登录时传 nil，避免后端把 0 当作真实用户查询
                CommentSheetView(cardId: card.cardId, userId: appState.userInfo?.userId)
            }
        }
        .sheet(isPresented: $showAiSheet) {
            if let card = currentCard {
                AiCompanionSheetView(
                    cardId: card.cardId,
                    action: aiAction,
                    token: appState.token,
                    onAdopt: { status in
                        handleStatus(status)
                    }
                )
            }
        }
        .onAppear {
            currentCardIndex = currentIndex
            updateProgress()
            fetchCommentCount()
            loadAiQuota()
            loadFsrsPreview()
            loadCardExamMeta()
        }
        .onChange(of: currentCardIndex) { _ in
            commentCount = 0
            showAiSheet = false
            fsrsPreview = nil
            cardExamMeta = nil
            fetchCommentCount()
            loadFsrsPreview()
            loadCardExamMeta()
        }
        .alert("提交失败", isPresented: $showError) {
            Button("确定", role: .cancel) {}
        } message: {
            Text(errorMessage)
        }
    }

    private func formatPercent(_ value: Double?) -> String {
        guard let value = value else { return "0%" }
        return String(format: "%.1f%%", value)
    }

    private func loadCardExamMeta() {
        guard let card = currentCard else { return }
        let cardId = card.cardId
        let token = appState.token
        Task {
            if let map = try? await QuestionAndV7ApiService.shared.getCardExamMeta(cardIds: [cardId], token: token),
               let meta = map[String(cardId)] {
                await MainActor.run {
                    if currentCard?.cardId == cardId {
                        cardExamMeta = meta
                    }
                }
            }
        }
    }

    private func loadFsrsPreview() {
        guard let card = currentCard, !appState.token.isEmpty else { return }
        let cardId = card.cardId
        let token = appState.token
        Task {
            if let preview = try? await V2ApiService.shared.fsrsPreview(cardId: cardId, token: token),
               preview.cardId == cardId {
                await MainActor.run { self.fsrsPreview = preview }
            }
        }
    }

    private func goToPrev() {
        guard currentCardIndex > 0 else {
            dismiss()
            return
        }

        currentCardIndex -= 1
        isFlipped = false
        updateProgress()
    }

    private func goToNext() {
        guard currentCardIndex < cardList.count - 1 else {
            // 已完成所有卡片
            dismiss()
            return
        }

        currentCardIndex += 1
        isFlipped = false
        updateProgress()
    }

    @MainActor
    private func handleStatus(_ status: Int) {
        guard let card = currentCard else { return }

        // 先记录旧状态：卡片是 let 常量数组，提交后本地不会自动更新 status，
        // 必须在刷新/切卡前捕获 prevStatus，否则掌握计数判断会失准
        let prevStatus = card.status ?? 0

        Task {
            do {
                // 游客不传 userId=0：未登录时按 nil 处理
                let userId = appState.userInfo?.userId

                // 使用服务端SM-2计算（一个接口完成所有逻辑）
                let result = try await apiService.submitSimpleReview(
                    cardId: card.cardId,
                    userId: userId,
                    status: status
                )

                // 所有 @Published / @State 状态更新统一在主线程执行
                await MainActor.run {
                    self.updateLocalStats(prevStatus: prevStatus, newStatus: status)

                    // 可选：显示下次复习间隔
                    print("下次复习: \(result.intervalDays)天后")
                }

                // 自动跳转到下一张（主线程）
                await MainActor.run {
                    self.goToNext()
                }
            } catch {
                await MainActor.run {
                    self.errorMessage = error.localizedDescription
                    self.showError = true
                }
            }
        }
    }

    /// 仅在 @MainActor 上下文中调用：更新本地学习统计
    @MainActor
    private func updateLocalStats(prevStatus: Int, newStatus: Int) {
        // 新学：从"未学(0)"进入任意学习态
        if prevStatus == 0 && newStatus >= 1 {
            appState.stats.learned += 1
        }
        // 掌握：从"未学(0)"或"模糊(1)"进入"掌握(2)"都要 +1
        if (prevStatus == 0 || prevStatus == 1) && newStatus == 2 {
            appState.stats.mastered += 1
            if prevStatus == 1 {
                appState.stats.review -= 1
            }
        }
        // 从"未学(0)"进入"模糊(1)"计入待复习
        if prevStatus == 0 && newStatus == 1 {
            appState.stats.review += 1
        }
        // 从"掌握(2)"退回"模糊(1)"
        if prevStatus == 2 && newStatus == 1 {
            appState.stats.mastered -= 1
            appState.stats.review += 1
        }
        // 从"掌握(2)"退回"未学(0)"
        if prevStatus == 2 && newStatus == 0 {
            appState.stats.mastered -= 1
        }

        // 确保数值不为负
        appState.stats.learned = max(0, appState.stats.learned)
        appState.stats.mastered = max(0, appState.stats.mastered)
        appState.stats.review = max(0, appState.stats.review)

        appState.saveStats()
    }

    private func updateProgress() {
        progress = Int(Double(currentCardIndex + 1) / Double(totalCount) * 100)
    }

    private func fetchCommentCount() {
        guard let card = currentCard else { return }
        Task {
            do {
                let stats = try await CommentApiService.shared.getCommentStats(cardId: card.cardId)
                await MainActor.run {
                    commentCount = stats.totalComments ?? 0
                }
            } catch {
                // Silent fail
            }
        }
    }

    @ViewBuilder
    private func aiBarButton(title: String, action: String) -> some View {
        Button(action: {
            aiAction = action
            showAiSheet = true
        }) {
            Text(title)
                .font(.system(size: 13, weight: .semibold))
                .foregroundColor(AppColor.primary)
                .frame(maxWidth: .infinity)
                .frame(height: 38)
                .background(AppColor.primarySoft)
                .cornerRadius(999)
        }
        .buttonStyle(.plain)
    }

    private func loadAiQuota() {
        let token = appState.token
        guard !token.isEmpty else {
            aiEnabled = false
            return
        }
        Task {
            do {
                let quota = try await AiCompanionApiService.shared.getQuota(token: token)
                await MainActor.run {
                    self.aiEnabled = quota.enabled
                }
            } catch {
                await MainActor.run {
                    self.aiEnabled = false
                }
            }
        }
    }
}

// MARK: - 兼容 shim：旧卡片视图符号保留（内部统一委托给 UnifiedFlashcardView / MasteryRatingBar）

struct FlipCardView: View {
    let frontContent: String
    let backContent: String
    let difficulty: Int
    let isFlipped: Bool
    let commentCount: Int
    let onTap: () -> Void
    let onFeedbackTap: () -> Void
    let onCommentTap: () -> Void

    var body: some View {
        UnifiedFlashcardView(
            frontContent: frontContent,
            backContent: backContent,
            starCount: difficulty,
            isFlipped: .constant(isFlipped),
            onComment: onCommentTap,
            onReport: onFeedbackTap,
            onFlip: onTap
        )
    }
}

struct CardFrontView: View {
    let content: String
    let difficulty: Int
    let onTap: () -> Void

    var body: some View {
        UnifiedFlashcardView(
            frontContent: content,
            backContent: "",
            starCount: difficulty,
            isFlipped: .constant(false),
            onFlip: onTap
        )
    }
}

struct CardBackView: View {
    let content: String
    let difficulty: Int
    let commentCount: Int
    let onTap: () -> Void
    let onFeedbackTap: () -> Void
    let onCommentTap: () -> Void

    var body: some View {
        UnifiedFlashcardView(
            frontContent: "",
            backContent: content,
            starCount: difficulty,
            isFlipped: .constant(true),
            onComment: onCommentTap,
            onReport: onFeedbackTap,
            onFlip: onTap
        )
    }
}

struct StatusButtons: View {
    let onSelect: (Int) -> Void

    var body: some View {
        MasteryRatingBar(isFlipped: true, onShowAnswer: {}, onRate: onSelect)
    }
}

struct StatusButton: View {
    let icon: String
    let label: String
    let color: Color
    let bgColor: Color
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            VStack(spacing: 5) {
                Image(systemName: "circle.fill")
                    .font(.system(size: 20))
                Text(label)
                    .font(.system(size: 13, weight: .semibold))
            }
            .foregroundColor(color)
            .frame(maxWidth: .infinity)
            .frame(height: 68)
            .background(bgColor)
            .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
        }
        .buttonStyle(.plain)
    }
}

// 徽章（签名保持兼容）
struct BadgeView: View {
    let text: String
    let color: Color

    var body: some View {
        Text(text)
            .font(.system(size: 12, weight: .medium))
            .foregroundColor(.white)
            .padding(.horizontal, 10)
            .padding(.vertical, 4)
            .background(color)
            .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))
    }
}

// Markdown 渲染（签名保持兼容）
struct MarkdownText: View {
    let content: String
    let fontSize: CGFloat
    let textColor: Color

    init(_ content: String, fontSize: CGFloat = 16, textColor: Color = AppColor.textPrimary) {
        self.content = content
        self.fontSize = fontSize
        self.textColor = textColor
    }

    var body: some View {
        if let attributedString = parseMarkdown(content) {
            Text(attributedString)
                .font(.system(size: fontSize))
        } else {
            Text(content)
                .font(.system(size: fontSize))
                .foregroundColor(textColor)
        }
    }

    private func parseMarkdown(_ text: String) -> AttributedString? {
        do {
            // NOTE(审计已记录): 当前原生端仅解析行内 Markdown；代码块/表格/LaTeX 复杂排版请优先使用 Web 或小程序。
            var result = try AttributedString(markdown: text, options: AttributedString.MarkdownParsingOptions(
                interpretedSyntax: .inlineOnlyPreservingWhitespace
            ))
            result.foregroundColor = textColor
            return result
        } catch {
            return nil
        }
    }
}
