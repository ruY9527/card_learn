import SwiftUI

/// v1.6+ 错题本：概览统计 / 科目筛选 / 排序 / 批量移出 / 打包卡组 / 导出 / 错题周报
struct WrongBookView: View {
    @EnvironmentObject var appState: AppState
    @State private var summary: WrongBookSummaryVO?
    @State private var cards: [WrongCardVO] = []
    @State private var total = 0
    @State private var pageNum = 1
    @State private var selectedSubjectId: Int?
    @State private var sortBy: String = "failStreak"
    @State private var selectedIds: Set<Int> = []
    @State private var isLoading = false
    @State private var message: String?
    @State private var digestText: String?
    @State private var showDigestSheet = false
    @State private var exportText: String?
    @State private var showExportSheet = false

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

                // 概览卡片
                summaryCard
                    .padding(.horizontal, AppSpacing.lg)

                // 操作工具条
                actionToolbar
                    .padding(.horizontal, AppSpacing.lg)

                // 科目筛选
                if let subjectCounts = summary?.subjectCounts, !subjectCounts.isEmpty {
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            filterChip(title: "全部 (\(summary?.totalCount ?? 0))", active: selectedSubjectId == nil) {
                                selectedSubjectId = nil
                                Task { await reload() }
                            }
                            ForEach(subjectCounts, id: \.subjectId) { item in
                                filterChip(
                                    title: "\(item.subjectName ?? "科目") (\(item.count))",
                                    active: selectedSubjectId == item.subjectId
                                ) {
                                    selectedSubjectId = item.subjectId
                                    Task { await reload() }
                                }
                            }
                        }
                        .padding(.horizontal, AppSpacing.lg)
                    }
                }

                // 排序切换
                Picker("排序方式", selection: $sortBy) {
                    Text("连续错次").tag("failStreak")
                    Text("最近练习").tag("recent")
                }
                .pickerStyle(.segmented)
                .padding(.horizontal, AppSpacing.lg)
                .onChange(of: sortBy) { _ in
                    Task { await reload() }
                }

                // 错题列表
                if isLoading && cards.isEmpty {
                    LoadingSection()
                } else if cards.isEmpty {
                    AppEmptyStateView(
                        icon: "checkmark.seal.fill",
                        iconColor: AppColor.success,
                        title: "错题本是空的",
                        subtitle: "做错或标记不会的卡片会自动收录到这里"
                    )
                } else {
                    LazyVStack(spacing: 10) {
                        ForEach(cards, id: \.cardId) { card in
                            wrongCardRow(card)
                        }
                        if cards.count < total {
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
        .navigationTitle("错题本")
        .navigationBarTitleDisplayMode(.inline)
        .refreshable {
            await reload()
        }
        .sheet(isPresented: $showDigestSheet) {
            NavigationStack {
                ScrollView {
                    Text(digestText ?? "暂无周报内容")
                        .font(.system(size: 14))
                        .foregroundColor(AppColor.textPrimary)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(AppSpacing.lg)
                }
                .navigationTitle("错题周报")
                .navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    ToolbarItem(placement: .navigationBarTrailing) {
                        Button("关闭") { showDigestSheet = false }
                    }
                }
            }
        }
        .sheet(isPresented: $showExportSheet) {
            NavigationStack {
                ScrollView {
                    Text(exportText ?? "")
                        .font(.system(size: 12, design: .monospaced))
                        .foregroundColor(AppColor.textPrimary)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(AppSpacing.lg)
                }
                .navigationTitle("导出错题本")
                .navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    ToolbarItem(placement: .navigationBarLeading) {
                        Button("复制") {
                            UIPasteboard.general.string = exportText ?? ""
                            message = "已复制到剪贴板"
                        }
                    }
                    ToolbarItem(placement: .navigationBarTrailing) {
                        Button("关闭") { showExportSheet = false }
                    }
                }
            }
        }
        .task {
            await reload()
        }
    }

    private var summaryCard: some View {
        HStack(spacing: AppSpacing.md) {
            statBox(title: "待攻克错题", value: "\(summary?.totalCount ?? 0)", color: AppColor.error)
            statBox(title: "今日已移出", value: "\(summary?.todayDismissed ?? 0)", color: AppColor.success)
            statBox(title: "已勾选", value: "\(selectedIds.count)", color: AppColor.primary)
        }
        .appCardStyle()
    }

    private func statBox(title: String, value: String, color: Color) -> some View {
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

    private var actionToolbar: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                Button {
                    Task { await packToDeck() }
                } label: {
                    Label("打包卡组", systemImage: "square.stack.3d.up")
                }
                .buttonStyle(CompactActionButtonStyle(tint: AppColor.primary))

                Button {
                    Task { await loadWeeklyDigest() }
                } label: {
                    Label("错题周报", systemImage: "doc.plaintext")
                }
                .buttonStyle(CompactActionButtonStyle(tint: AppColor.info))

                Button {
                    Task { await exportWrongBook() }
                } label: {
                    Label("导出", systemImage: "square.and.arrow.up")
                }
                .buttonStyle(CompactActionButtonStyle(tint: AppColor.success))

                if !selectedIds.isEmpty {
                    Button {
                        Task { await batchDismiss() }
                    } label: {
                        Label("批量移出(\(selectedIds.count))", systemImage: "trash")
                    }
                    .buttonStyle(CompactActionButtonStyle(tint: AppColor.error))
                }
            }
        }
    }

    private func filterChip(title: String, active: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(title)
                .font(.system(size: 12, weight: .medium))
                .foregroundColor(active ? .white : AppColor.textPrimary)
                .padding(.horizontal, 12)
                .padding(.vertical, 6)
                .background(active ? AppColor.primary : AppColor.cardBackground)
                .clipShape(Capsule())
        }
        .buttonStyle(.plain)
    }

    private func wrongCardRow(_ card: WrongCardVO) -> some View {
        let isSelected = selectedIds.contains(card.cardId)
        return VStack(alignment: .leading, spacing: 8) {
            HStack(alignment: .top, spacing: 10) {
                Button {
                    if isSelected {
                        selectedIds.remove(card.cardId)
                    } else {
                        selectedIds.insert(card.cardId)
                    }
                } label: {
                    Image(systemName: isSelected ? "checkmark.circle.fill" : "circle")
                        .font(.system(size: 20))
                        .foregroundColor(isSelected ? AppColor.primary : AppColor.textSecondary)
                }
                .buttonStyle(.plain)

                VStack(alignment: .leading, spacing: 4) {
                    Text(card.frontContent.replacingOccurrences(of: "\\n", with: "\n"))
                        .font(.system(size: 14, weight: .medium))
                        .foregroundColor(AppColor.textPrimary)
                        .lineLimit(3)
                    HStack(spacing: 8) {
                        if let subject = card.subjectName {
                            Text(subject)
                                .font(.system(size: 11, weight: .medium))
                                .foregroundColor(AppColor.primary)
                                .padding(.horizontal, 6)
                                .padding(.vertical, 2)
                                .background(AppColor.primarySoft)
                                .clipShape(Capsule())
                        }
                        if let streak = card.failStreak, streak > 0 {
                            Text("连错 \(streak) 次")
                                .font(.system(size: 11))
                                .foregroundColor(AppColor.error)
                        }
                    }
                }
                Spacer()
            }

            HStack {
                if let back = card.backContent, !back.isEmpty {
                    Text(back.replacingOccurrences(of: "\\n", with: "\n"))
                        .font(.system(size: 12))
                        .foregroundColor(AppColor.textSecondary)
                        .lineLimit(2)
                }
                Spacer()
                Button("移出") {
                    Task { await dismissOne(cardId: card.cardId) }
                }
                .font(.system(size: 12, weight: .semibold))
                .foregroundColor(AppColor.success)
            }
        }
        .appCardStyle(radius: AppRadius.md, padding: AppSpacing.md)
    }

    @MainActor
    private func reload() async {
        isLoading = true
        message = nil
        pageNum = 1
        selectedIds = []
        let token = appState.token
        do {
            async let summaryTask = DeepStudyApiService.shared.wrongBookSummary(token: token)
            async let listTask = DeepStudyApiService.shared.wrongBookList(
                subjectId: selectedSubjectId,
                sortBy: sortBy,
                pageNum: 1,
                pageSize: pageSize,
                token: token
            )
            summary = try await summaryTask
            let page = try await listTask
            cards = page.records
            total = page.total
        } catch {
            message = error.localizedDescription
        }
        isLoading = false
    }

    @MainActor
    private func loadMore() async {
        let nextPage = pageNum + 1
        do {
            let page = try await DeepStudyApiService.shared.wrongBookList(
                subjectId: selectedSubjectId,
                sortBy: sortBy,
                pageNum: nextPage,
                pageSize: pageSize,
                token: appState.token
            )
            cards.append(contentsOf: page.records)
            total = page.total
            pageNum = nextPage
        } catch {
            message = error.localizedDescription
        }
    }

    @MainActor
    private func dismissOne(cardId: Int) async {
        do {
            try await DeepStudyApiService.shared.wrongBookDismiss(cardId: cardId, token: appState.token)
            cards.removeAll { $0.cardId == cardId }
            selectedIds.remove(cardId)
            total = max(0, total - 1)
            message = "已移出错题本"
            summary = try? await DeepStudyApiService.shared.wrongBookSummary(token: appState.token)
        } catch {
            message = error.localizedDescription
        }
    }

    @MainActor
    private func batchDismiss() async {
        let ids = Array(selectedIds)
        guard !ids.isEmpty else { return }
        do {
            let count = try await V2ApiService.shared.batchDismissWrongCards(cardIds: ids, token: appState.token)
            message = "已批量移出 \(count) 张错题"
            await reload()
        } catch {
            message = error.localizedDescription
        }
    }

    @MainActor
    private func packToDeck() async {
        do {
            let res = try await V2ApiService.shared.createDeckFromWrongBook(subjectId: selectedSubjectId, token: appState.token)
            let name = (res["deckName"] as? String) ?? "错题专项卡组"
            message = "已打包为卡组「\(name)」"
        } catch {
            message = error.localizedDescription
        }
    }

    @MainActor
    private func loadWeeklyDigest() async {
        do {
            let res = try await V2ApiService.shared.wrongWeeklyDigest(token: appState.token)
            if let data = try? JSONSerialization.data(withJSONObject: res, options: .prettyPrinted),
               let text = String(data: data, encoding: .utf8) {
                digestText = text
            } else {
                digestText = "\(res)"
            }
            showDigestSheet = true
        } catch {
            message = error.localizedDescription
        }
    }

    @MainActor
    private func exportWrongBook() async {
        do {
            let res = try await V2ApiService.shared.exportWrongBook(subjectId: selectedSubjectId, token: appState.token)
            if let content = res["content"] as? String {
                exportText = content
            } else if let data = try? JSONSerialization.data(withJSONObject: res, options: .prettyPrinted),
                      let text = String(data: data, encoding: .utf8) {
                exportText = text
            } else {
                exportText = "\(res)"
            }
            showExportSheet = true
        } catch {
            message = error.localizedDescription
        }
    }
}

struct CompactActionButtonStyle: ButtonStyle {
    let tint: Color

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.system(size: 12, weight: .semibold))
            .foregroundColor(tint)
            .padding(.horizontal, 12)
            .padding(.vertical, 8)
            .background(tint.opacity(configuration.isPressed ? 0.22 : 0.12))
            .clipShape(Capsule())
    }
}
