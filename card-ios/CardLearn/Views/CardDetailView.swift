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
    @State private var dragOffset: CGFloat = 0
    @State private var isDragging: Bool = false
    @State private var showFeedback: Bool = false
    @State private var showComments: Bool = false
    @State private var commentCount: Int = 0
    @State private var showError: Bool = false
    @State private var errorMessage: String = ""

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
            // 顶部导航栏
            HStack {
                // 左上角返回：直接退出当前页面，而不是切到上一张卡片
                Button(action: { dismiss() }) {
                    Image(systemName: "chevron.left")
                        .font(.system(size: 20))
                        .foregroundColor(AppColor.primary)
                }
                
                Spacer()
                
                Text(subjectName)
                    .font(.system(size: 16, weight: .medium))
                    .foregroundColor(AppColor.textPrimary)
                    .onTapGesture(count: 2) {
                        dismiss()
                    }
                
                Spacer()
                
                Button(action: goToNext) {
                    Image(systemName: "chevron.right")
                        .font(.system(size: 20))
                        .foregroundColor(AppColor.primary)
                }
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
            .background(Color.white)
            
            // 进度指示器
            HStack(spacing: 4) {
                ForEach(0..<min(totalCount, 10), id: \.self) { index in
                    Circle()
                        .fill(index <= currentCardIndex ? AppColor.primary : AppColor.divider)
                        .frame(width: 8, height: 8)
                }
                
                if totalCount > 10 {
                    Text("...")
                        .font(.system(size: 12))
                        .foregroundColor(AppColor.textSecondary)
                }
            }
            .padding(.vertical, 12)
            
            // 进度文字
            Text("\(currentCardIndex + 1) / \(totalCount)")
                .font(.system(size: 14))
                .foregroundColor(AppColor.textSecondary)
                .padding(.bottom, 12)
            
            // 卡片滑动区域
            if let card = currentCard {
                GeometryReader { geometry in
                    VStack(spacing: 0) {
                        ZStack {
                            // 滑动提示
                            if isDragging && dragOffset > 50 && currentCardIndex > 0 {
                                HStack {
                                    Text("← 上一张")
                                        .font(.system(size: 14))
                                        .foregroundColor(AppColor.primary)
                                        .padding(.leading, 20)

                                    Spacer()
                                }
                            }

                            if isDragging && dragOffset < -50 {
                                HStack {
                                    Spacer()

                                    Text("下一张 →")
                                        .font(.system(size: 14))
                                        .foregroundColor(AppColor.primary)
                                        .padding(.trailing, 20)
                                }
                            }

                            // 3D翻转卡片
                            FlipCardView(
                                frontContent: card.frontContent,
                                backContent: card.backContent,
                                difficulty: card.difficultyLevel ?? 1,
                                isFlipped: isFlipped,
                                commentCount: commentCount,
                                onTap: {
                                    withAnimation(.easeInOut(duration: 0.3)) {
                                        isFlipped.toggle()
                                    }
                                },
                                onFeedbackTap: {
                                    showFeedback = true
                                },
                                onCommentTap: {
                                    showComments = true
                                }
                            )
                            .offset(x: dragOffset)
                            .gesture(
                                DragGesture()
                                    .onChanged { value in
                                        isDragging = true
                                        dragOffset = value.translation.width
                                    }
                                    .onEnded { value in
                                        isDragging = false
                                        withAnimation(.easeOut) {
                                            dragOffset = 0
                                        }

                                        if value.translation.width > 80 {
                                            goToPrev()
                                        } else if value.translation.width < -80 {
                                            goToNext()
                                        }
                                    }
                            )
                        }
                        .frame(maxHeight: .infinity)

                        // 标签展示
                        if let tags = card.tags, !tags.isEmpty {
                            HStack(spacing: 8) {
                                ForEach(tags, id: \.self) { tag in
                                    Text(tag)
                                        .font(.system(size: 12))
                                        .foregroundColor(AppColor.textSecondary)
                                        .padding(.horizontal, 10)
                                        .padding(.vertical, 4)
                                        .background(AppColor.backgroundLight)
                                        .cornerRadius(6)
                                }
                            }
                            .padding(.horizontal, 16)
                            .padding(.vertical, 8)
                        }

                        // 学习状态按钮
                        if isFlipped {
                            StatusButtons(
                                onSelect: { status in
                                    handleStatus(status)
                                }
                            )
                        }
                    }
                }

                // 底部进度条
                VStack(spacing: 8) {
                    GeometryReader { geometry in
                        ZStack(alignment: .leading) {
                            RoundedRectangle(cornerRadius: 4)
                                .fill(AppColor.divider)
                                .frame(height: 8)

                            RoundedRectangle(cornerRadius: 4)
                                .fill(AppColor.primary)
                                .frame(width: geometry.size.width * CGFloat(progress) / 100, height: 8)
                        }
                    }
                    .frame(height: 8)

                    HStack {
                        Text("\(progress)%")
                            .font(.system(size: 12))
                            .foregroundColor(AppColor.primary)

                        Spacer()

                        Text("剩余 \(totalCount - currentCardIndex - 1) 张")
                            .font(.system(size: 12))
                            .foregroundColor(AppColor.textSecondary)
                    }
                }
                .padding(16)
                .background(Color.white)
            } else {
                // 加载状态
                VStack(spacing: 12) {
                    ProgressView()
                        .progressViewStyle(CircularProgressViewStyle(tint: AppColor.primary))
                    
                    Text("加载中...")
                        .font(.system(size: 14))
                        .foregroundColor(AppColor.textSecondary)
                }
            }
        }
        .background(AppColor.backgroundLight)
        .navigationBarHidden(true)
        .navigationDestination(isPresented: $showFeedback) {
            if let card = currentCard {
                FeedbackView(cardId: card.cardId, cardContent: card.frontContent)
            }
        }
        .sheet(isPresented: $showComments) {
            if let card = currentCard {
                // 游客不传 userId=0：未登录时传 nil，避免后端把 0 当作真实用户查询
                CommentSheetView(cardId: card.cardId, userId: appState.userInfo?.userId)
            }
        }
        .onAppear {
            currentCardIndex = currentIndex
            updateProgress()
            fetchCommentCount()
        }
        .onChange(of: currentCardIndex) { _ in
            commentCount = 0
            fetchCommentCount()
        }
        .alert("提交失败", isPresented: $showError) {
            Button("确定", role: .cancel) {}
        } message: {
            Text(errorMessage)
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
}

// 3D翻转卡片视图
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
        ZStack {
            // 卡片正面
            CardFrontView(
                content: frontContent,
                difficulty: difficulty,
                onTap: onTap
            )
                .opacity(isFlipped ? 0 : 1)
                .rotation3DEffect(
                    .degrees(isFlipped ? 180 : 0),
                    axis: (x: 0, y: 1, z: 0)
                )

            // 卡片反面
            CardBackView(
                content: backContent,
                difficulty: difficulty,
                commentCount: commentCount,
                onTap: onTap,
                onFeedbackTap: onFeedbackTap,
                onCommentTap: onCommentTap
            )
                .opacity(isFlipped ? 1 : 0)
                .rotation3DEffect(
                    .degrees(isFlipped ? 0 : -180),
                    axis: (x: 0, y: 1, z: 0)
                )
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .padding(.horizontal, 16)
        .padding(.vertical, 8)
    }
}

struct CardFrontView: View {
    let content: String
    let difficulty: Int
    let onTap: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            // Top bar: badge + difficulty
            HStack {
                BadgeView(text: "问题", color: AppColor.info)
                Spacer()
                HStack(spacing: 2) {
                    ForEach(1..<6, id: \.self) { index in
                        Text("★")
                            .font(.system(size: 11))
                            .foregroundColor(index <= difficulty ? AppColor.gold : AppColor.divider)
                    }
                }
                Text("难度")
                    .font(.system(size: 11))
                    .foregroundColor(AppColor.textSecondary)
            }
            .padding(.horizontal, 16)
            .padding(.top, 12)
            .padding(.bottom, 8)

            // Content area: takes all available space
            ScrollView {
                MarkdownText(content, fontSize: 16)
                    .lineSpacing(6)
                    .padding(.horizontal, 16)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .layoutPriority(1)

            // Bottom hint
            HStack {
                Spacer()
                Text("点击翻转查看答案")
                    .font(.system(size: 11))
                    .foregroundColor(AppColor.info.opacity(0.6))
                Spacer()
            }
            .padding(.vertical, 8)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(Color.white)
        .cornerRadius(16)
        .shadow(color: Color.black.opacity(0.1), radius: 10, x: 0, y: 5)
        .onTapGesture(perform: onTap)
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
        VStack(alignment: .leading, spacing: 0) {
            // Top bar: badge + difficulty
            HStack {
                BadgeView(text: "答案", color: AppColor.success)
                Spacer()
                HStack(spacing: 2) {
                    ForEach(1..<6, id: \.self) { index in
                        Text("★")
                            .font(.system(size: 11))
                            .foregroundColor(index <= difficulty ? AppColor.gold : AppColor.divider)
                    }
                }
                Text("难度")
                    .font(.system(size: 11))
                    .foregroundColor(AppColor.textSecondary)
            }
            .padding(.horizontal, 16)
            .padding(.top, 12)
            .padding(.bottom, 8)

            // Content area: takes all available space
            ScrollView {
                MarkdownText(content, fontSize: 16)
                    .lineSpacing(6)
                    .padding(.horizontal, 16)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .layoutPriority(1)

            // Bottom action bar
            HStack {
                Color.clear.frame(width: 60)

                Spacer()

                Button(action: onCommentTap) {
                    ZStack(alignment: .topTrailing) {
                        HStack(spacing: 6) {
                            Image(systemName: "bubble.left.fill")
                                .font(.system(size: 14))
                            Text("评论")
                                .font(.system(size: 13, weight: .medium))
                        }
                        .foregroundColor(AppColor.primary)
                        .padding(.horizontal, 16)
                        .padding(.vertical, 8)
                        .background(AppColor.primary.opacity(0.1))
                        .cornerRadius(20)

                        if commentCount > 0 {
                            Text(commentCount > 99 ? "99+" : "\(commentCount)")
                                .font(.system(size: 10, weight: .bold))
                                .foregroundColor(.white)
                                .padding(.horizontal, commentCount > 99 ? 5 : 6)
                                .padding(.vertical, 2)
                                .background(AppColor.error)
                                .cornerRadius(10)
                                .offset(x: 8, y: -6)
                        }
                    }
                }

                Spacer()

                Button(action: onFeedbackTap) {
                    HStack(spacing: 4) {
                        Image(systemName: "exclamationmark.bubble")
                            .font(.system(size: 13))
                        Text("纠错")
                            .font(.system(size: 12))
                    }
                    .foregroundColor(AppColor.textSecondary)
                    .padding(.horizontal, 12)
                    .padding(.vertical, 8)
                    .background(AppColor.backgroundLight)
                    .cornerRadius(16)
                }
                .frame(width: 70)
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 10)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(Color.white)
        .cornerRadius(16)
        .shadow(color: Color.black.opacity(0.1), radius: 10, x: 0, y: 5)
        .onTapGesture(perform: onTap)
    }
}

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
            .cornerRadius(4)
    }
}

// 学习状态按钮
struct StatusButtons: View {
    let onSelect: (Int) -> Void
    
    var body: some View {
        HStack(spacing: 16) {
            StatusButton(
                icon: "✗",
                label: "不熟",
                color: AppColor.error,
                bgColor: AppColor.errorLight
            ) {
                onSelect(0)
            }
            
            StatusButton(
                icon: "~",
                label: "模糊",
                color: AppColor.warning,
                bgColor: AppColor.warningLight
            ) {
                onSelect(1)
            }
            
            StatusButton(
                icon: "✓",
                label: "掌握",
                color: AppColor.success,
                bgColor: AppColor.successLight
            ) {
                onSelect(2)
            }
        }
        .padding(16)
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
            VStack(spacing: 8) {
                ZStack {
                    Circle()
                        .fill(bgColor)
                        .frame(width: 50, height: 50)

                    Text(icon)
                        .font(.system(size: 20))
                        .foregroundColor(color)
                }

                Text(label)
                    .font(.system(size: 14))
                    .foregroundColor(color)
            }
            .frame(maxWidth: .infinity)
        }
    }
}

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
            // TODO(审计 4.2-可选): 当前仅解析行内 Markdown，代码块/表格/LaTeX 尚未支持。
            // 代码块与表格需 interpretedSyntax 改为 .blockOnly 或全量解析并自定义样式；
            // LaTeX 需引入渲染库（如 MathJax/KaTeX 的原生桥接），改动较大故暂缓。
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