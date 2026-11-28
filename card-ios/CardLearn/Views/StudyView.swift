import SwiftUI

struct StudyView: View {
    @EnvironmentObject var appState: AppState
    let subjectId: Int
    let subjectName: String

    @State private var cardList: [Card] = []
    @State private var cardListTotal: Int = 0
    @State private var learnedCount: Int = 0
    @State private var masteredCount: Int = 0
    @State private var reviewCount: Int = 0
    @State private var totalCount: Int = 0
    @State private var currentTab: String = "all"
    @State private var pageNum: Int = 1
    @State private var hasMore: Bool = true
    @State private var isLoading: Bool = false
    @State private var searchKeyword: String = ""
    @FocusState private var isSearchFocused: Bool
    @State private var showError: Bool = false
    @State private var errorMessage: String = ""

    @State private var navigateToCardDetail: Bool = false
    @State private var selectedCard: Card?
    @State private var selectedCardIndex: Int = 0
    @State private var navigateToProgressCards: Bool = false
    @State private var progressCardsType: String = "learned"

    private let apiService = CardApiService.shared

    private var masteryProgress: Double {
        guard totalCount > 0 else { return 0 }
        return Double(masteredCount) / Double(totalCount)
    }

    var body: some View {
        // StudyView 由 HomeView 的 NavigationStack push 进来，自身不再嵌套 NavigationStack
        VStack(spacing: 0) {
            // 紧凑头部统计 + 快速开始
            HeaderSection(
                subjectName: subjectName,
                learned: learnedCount,
                mastered: masteredCount,
                review: reviewCount,
                total: totalCount,
                progress: masteryProgress,
                canStart: !cardList.isEmpty,
                onStatTap: { type in
                    progressCardsType = type
                    navigateToProgressCards = true
                },
                onStart: {
                    startStudy()
                }
            )

            ScrollView {
                VStack(spacing: AppSpacing.lg) {
                    // 筛选标签
                    FilterTabs(
                        currentTab: currentTab,
                        total: cardListTotal,
                        learned: learnedCount,
                        onChange: { tab in
                            currentTab = tab
                            pageNum = 1
                            fetchCards()
                        }
                    )

                    // 卡片列表
                    LazyVStack(spacing: 12) {
                        ForEach(Array(cardList.enumerated()), id: \.element.cardId) { index, card in
                            Button {
                                selectedCard = card
                                selectedCardIndex = index
                                navigateToCardDetail = true
                            } label: {
                                CardListItem(card: card)
                            }
                            .buttonStyle(.plain)
                        }

                        // 加载更多
                        if hasMore && !isLoading {
                            LoadMoreButton {
                                loadMore()
                            }
                        }

                        // 已加载全部
                        if !hasMore && !cardList.isEmpty {
                            AllLoadedText(total: cardListTotal)
                        }
                    }
                    .padding(.horizontal, AppSpacing.lg)

                    // 加载中指示器（列表底部，不影响已有内容）
                    if isLoading {
                        HStack(spacing: 8) {
                            ProgressView()
                                .progressViewStyle(CircularProgressViewStyle(tint: AppColor.primary))
                                .scaleEffect(0.8)
                            Text("加载中...")
                                .font(.system(size: 13))
                                .foregroundColor(AppColor.textSecondary)
                        }
                        .padding(.vertical, 12)
                    }

                    // 空状态（仅在非加载且列表为空时显示）
                    if cardList.isEmpty && !isLoading {
                        EmptyState(tab: currentTab)
                    }
                }
                .padding(.top, AppSpacing.md)
                .padding(.bottom, AppSpacing.xl)
            }
            .background(AppColor.pageBackground)
        }
        .background(AppColor.pageBackground)
        .navigationTitle(subjectName)
        .navigationBarTitleDisplayMode(.inline)
        .searchable(text: $searchKeyword, placement: .navigationBarDrawer(displayMode: .always), prompt: "搜索知识点卡片")
        .onSubmit(of: .search) {
            pageNum = 1
            fetchCards()
        }
        .onChange(of: searchKeyword) { keyword in
            if keyword.isEmpty {
                pageNum = 1
                fetchCards()
            }
        }
        .toolbar(.hidden, for: .tabBar)
        .navigationDestination(isPresented: $navigateToCardDetail) {
            if selectedCard != nil {
                CardDetailView(
                    cardList: cardList,
                    currentIndex: selectedCardIndex,
                    subjectId: subjectId,
                    subjectName: subjectName
                )
            }
        }
        .navigationDestination(isPresented: $navigateToProgressCards) {
            ProgressCardsView(type: progressCardsType, subjectId: subjectId)
        }
        .onAppear {
            pageNum = 1
            cardList = []
            hasMore = true
            fetchCards()
            fetchStats()
        }
        .alert("加载失败", isPresented: $showError) {
            Button("重试") {
                fetchCards()
                fetchStats()
            }
            Button("确定", role: .cancel) {}
        } message: {
            Text(errorMessage)
        }
    }

    private func fetchCards() {
        guard !isLoading else { return }

        Task {
            isLoading = true

            do {
                let userId = appState.userInfo?.userId
                let pageData = try await apiService.getCardPage(
                    subjectId: subjectId,
                    frontContent: searchKeyword.isEmpty ? nil : searchKeyword,
                    appUserId: userId,
                    status: currentTab,
                    pageNum: pageNum,
                    pageSize: 20
                )

                let cards = pageData.records
                let total = pageData.total

                if pageNum == 1 {
                    cardList = cards
                } else {
                    cardList.append(contentsOf: cards)
                }

                cardListTotal = total
                hasMore = cardList.count < total
            } catch {
                if pageNum == 1 {
                    cardList = []
                }
                errorMessage = error.localizedDescription
                showError = true
            }

            isLoading = false
        }
    }

    private func fetchStats() {
        Task {
            do {
                let userId = appState.userInfo?.userId
                let stats = try await apiService.getSubjectStats(subjectId: subjectId, appUserId: userId)

                learnedCount = stats.learned ?? 0
                masteredCount = stats.mastered ?? 0
                reviewCount = stats.review ?? 0
                totalCount = stats.total ?? 0
            } catch {
                // 统计加载失败不影响卡片显示，静默处理
            }
        }
    }

    private func loadMore() {
        guard hasMore && !isLoading else { return }
        pageNum += 1
        fetchCards()
    }

    private func startStudy() {
        // 找到第一个未学习的卡片
        let firstUnlearned = cardList.first { ($0.status ?? 0) == 0 }
        selectedCard = firstUnlearned ?? cardList.first
        selectedCardIndex = cardList.firstIndex(of: selectedCard!) ?? 0
        navigateToCardDetail = true
    }
}

// 搜索区域（兼容符号保留；现使用原生 .searchable，此组件不再在 body 中调用）
struct SearchSection: View {
    @Binding var keyword: String
    var isFocused: FocusState<Bool>.Binding
    let onSearch: () -> Void
    let onClear: () -> Void

    var body: some View {
        HStack(spacing: 12) {
            HStack(spacing: 8) {
                Image(systemName: "magnifyingglass")
                    .font(.system(size: 15))
                    .foregroundColor(AppColor.disabledText)

                TextField("搜索卡片内容", text: $keyword)
                    .focused(isFocused)
                    .font(.system(size: 15))
                    .submitLabel(.search)
                    .onSubmit {
                        onSearch()
                    }

                if !keyword.isEmpty {
                    Button(action: onClear) {
                        Image(systemName: "xmark.circle.fill")
                            .font(.system(size: 15))
                            .foregroundColor(AppColor.disabledText)
                    }
                }
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 11)
            .background(AppColor.cardBackground)
            .clipShape(RoundedRectangle(cornerRadius: AppRadius.md, style: .continuous))

            Button(action: onSearch) {
                Image(systemName: "magnifyingglass")
                    .font(.system(size: 15, weight: .medium))
                    .foregroundColor(.white)
                    .frame(width: 44, height: 44)
                    .background(AppColor.primary)
                    .clipShape(RoundedRectangle(cornerRadius: AppRadius.md, style: .continuous))
            }
        }
        .padding(.horizontal, AppSpacing.lg)
    }
}

// 头部统计区域（紧凑合并卡）
struct HeaderSection: View {
    let subjectName: String
    let learned: Int
    let mastered: Int
    let review: Int
    let total: Int
    var progress: Double = 0
    var canStart: Bool = true
    let onStatTap: (String) -> Void
    var onStart: (() -> Void)? = nil

    var body: some View {
        VStack(spacing: AppSpacing.md) {
            HStack(alignment: .center, spacing: AppSpacing.md) {
                VStack(alignment: .leading, spacing: 6) {
                    Text("掌握进度")
                        .font(.system(size: 13, weight: .medium))
                        .foregroundColor(AppColor.textSecondary)
                    Text(String(format: "%.0f%%", progress * 100))
                        .font(.system(size: 20, weight: .bold, design: .rounded))
                        .monospacedDigit()
                        .foregroundColor(AppColor.primary)
                    AppProgressBar(progress: progress, height: 5)
                }

                Spacer(minLength: AppSpacing.sm)

                Button {
                    onStart?()
                } label: {
                    HStack(spacing: 6) {
                        Image(systemName: "play.fill")
                        Text("开始刷卡")
                    }
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundColor(.white)
                    .padding(.horizontal, 18)
                    .padding(.vertical, 11)
                    .background(canStart ? AppColor.primary : AppColor.subtleBackground)
                    .clipShape(Capsule())
                }
                .buttonStyle(.plain)
                .disabled(!canStart)
            }

            HStack(spacing: 0) {
                StatBox(value: learned, label: "已学习", color: AppColor.primary)
                    .onTapGesture { onStatTap("learned") }
                StatBox(value: mastered, label: "已掌握", color: AppColor.success)
                    .onTapGesture { onStatTap("mastered") }
                StatBox(value: review, label: "待复习", color: AppColor.warning)
                    .onTapGesture { onStatTap("review") }
                StatBox(value: total, label: "总卡片", color: AppColor.textMedium)
                    .onTapGesture { onStatTap("all") }
            }
            .padding(.top, AppSpacing.sm)
        }
        .padding(AppSpacing.lg)
        .background(AppColor.cardBackground)
        .clipShape(RoundedRectangle(cornerRadius: AppRadius.lg, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: AppRadius.lg, style: .continuous)
                .strokeBorder(AppColor.border.opacity(0.5), lineWidth: 0.5)
        )
        .shadow(color: Color.black.opacity(0.04), radius: 8, x: 0, y: 3)
        .padding(.horizontal, AppSpacing.lg)
        .padding(.top, AppSpacing.sm)
    }
}

struct StatBox: View {
    let value: Int
    let label: String
    let color: Color

    var body: some View {
        VStack(spacing: 4) {
            Text("\(value)")
                .font(.system(size: 17, weight: .bold, design: .rounded))
                .monospacedDigit()
                .foregroundColor(color)

            HStack(spacing: 2) {
                Text(label)
                    .font(.system(size: 11))
                    .foregroundColor(AppColor.textSecondary)

                Image(systemName: "chevron.right")
                    .font(.system(size: 8))
                    .foregroundColor(AppColor.disabledText)
            }
        }
        .frame(maxWidth: .infinity)
    }
}

// 快速开始按钮（兼容符号保留；现由 HeaderSection 内置开始刷卡胶囊替代）
struct QuickStartButton: View {
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 8) {
                Image(systemName: "play.fill")
                Text("开始刷卡")
                    .font(.system(size: 16, weight: .semibold))
            }
            .foregroundColor(.white)
            .frame(maxWidth: .infinity)
            .padding(16)
            .background(
                LinearGradient(
                    colors: [AppColor.primary, AppColor.primaryGradientEnd],
                    startPoint: .topLeading,
                    endPoint: .bottomTrailing
                )
            )
            .clipShape(RoundedRectangle(cornerRadius: AppRadius.lg, style: .continuous))
            .shadow(color: AppColor.primary.opacity(0.25), radius: 10, x: 0, y: 5)
        }
        .buttonStyle(.plain)
        .padding(.horizontal, AppSpacing.lg)
    }
}

// 筛选标签
struct FilterTabs: View {
    let currentTab: String
    let total: Int
    let learned: Int
    let onChange: (String) -> Void

    private struct TabItem {
        let key: String
        let title: String
        let selected: Bool
    }

    var body: some View {
        HStack(spacing: 4) {
            FilterTabItem(title: "全部 \(total)", isSelected: currentTab == "all") {
                onChange("all")
            }
            FilterTabItem(title: "已学 \(learned)", isSelected: currentTab == "learned") {
                onChange("learned")
            }
            FilterTabItem(title: "未学 \(max(0, total - learned))", isSelected: currentTab == "unlearned") {
                onChange("unlearned")
            }
        }
        .padding(4)
        .background(AppColor.subtleBackground)
        .clipShape(RoundedRectangle(cornerRadius: AppRadius.md, style: .continuous))
        .padding(.horizontal, AppSpacing.lg)
    }
}

struct FilterTabItem: View {
    let title: String
    let isSelected: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(title)
                .font(.system(size: 13, weight: isSelected ? .semibold : .regular))
                .foregroundColor(isSelected ? AppColor.primary : AppColor.textSecondary)
                .frame(maxWidth: .infinity)
                .padding(.vertical, 8)
                .background(
                    RoundedRectangle(cornerRadius: 10, style: .continuous)
                        .fill(isSelected ? AppColor.cardBackground : Color.clear)
                )
                .shadow(color: isSelected ? Color.black.opacity(0.05) : Color.clear, radius: 3, x: 0, y: 1)
        }
        .buttonStyle(.plain)
    }
}

// 卡片列表项
struct CardListItem: View {
    let card: Card

    private var theme: (icon: String, color: Color) {
        SubjectVisualTheme.theme(for: card.subjectName ?? "")
    }

    var body: some View {
        VStack(alignment: .leading, spacing: AppSpacing.md) {
            HStack {
                DifficultyBadge(level: card.difficultyLevel ?? 1)
                StatusBadge(status: card.status ?? 0)

                Spacer()

                Image(systemName: "chevron.right")
                    .font(.system(size: 12, weight: .medium))
                    .foregroundColor(AppColor.disabledText)
            }

            Text(card.frontContent)
                .font(.system(size: 15, weight: .medium))
                .foregroundColor(AppColor.textPrimary)
                .lineSpacing(4)
                .lineLimit(3)

            if let subjectName = card.subjectName, !subjectName.isEmpty {
                HStack(spacing: 4) {
                    Image(systemName: theme.icon)
                    Text(subjectName)
                }
                .font(.system(size: 11, weight: .medium))
                .foregroundColor(theme.color)
                .padding(.horizontal, 8)
                .padding(.vertical, 4)
                .background(theme.color.opacity(0.12))
                .clipShape(Capsule())
            }

            if let tags = card.tags, !tags.isEmpty {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 6) {
                        ForEach(tags, id: \.self) { tag in
                            Text(tag)
                                .font(.system(size: 11))
                                .foregroundColor(AppColor.textSecondary)
                                .padding(.horizontal, 8)
                                .padding(.vertical, 4)
                                .background(AppColor.subtleBackground)
                                .clipShape(Capsule())
                        }
                    }
                }
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .appCardStyle(radius: AppRadius.md, padding: 14)
    }
}

struct DifficultyBadge: View {
    let level: Int

    private var color: Color {
        level <= 2 ? AppColor.success : level == 3 ? AppColor.warning : AppColor.error
    }
    private var background: Color {
        level <= 2 ? AppColor.successLight : level == 3 ? AppColor.warningLight : AppColor.errorLight
    }

    var body: some View {
        Text("难度 \(level)")
            .font(.system(size: 11, weight: .medium))
            .foregroundColor(color)
            .padding(.horizontal, 8)
            .padding(.vertical, 4)
            .background(background)
            .clipShape(Capsule())
    }
}

struct StatusBadge: View {
    let status: Int

    private var configuration: (icon: String, title: String, color: Color, background: Color) {
        switch status {
        case 2:
            return ("checkmark.circle.fill", "掌握", AppColor.success, AppColor.successLight)
        case 1:
            return ("clock.fill", "模糊", AppColor.warning, AppColor.warningLight)
        default:
            return ("circle", "未学", AppColor.textSecondary, AppColor.subtleBackground)
        }
    }

    var body: some View {
        let config = configuration
        return HStack(spacing: 4) {
            Image(systemName: config.icon)
            Text(config.title)
        }
        .font(.system(size: 11, weight: .medium))
        .foregroundColor(config.color)
        .padding(.horizontal, 8)
        .padding(.vertical, 4)
        .background(config.background)
        .clipShape(Capsule())
    }
}

// 空状态
struct EmptyState: View {
    let tab: String

    var body: some View {
        AppEmptyStateView(
            icon: tab == "all" ? "tray" : tab == "learned" ? "book.closed" : "checkmark.seal.fill",
            iconColor: AppColor.primary,
            title: tab == "all" ? "该科目暂无卡片数据" :
                   tab == "learned" ? "还没有学习过的卡片" :
                   "所有卡片都已学习",
            subtitle: tab == "all" ? "请通过管理后台添加知识点卡片" : nil
        )
    }
}
