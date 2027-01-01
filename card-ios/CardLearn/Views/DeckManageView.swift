import SwiftUI

/// v1.6+ 自定义卡组管理：CRUD / 分享码预览克隆 / 卡片管理 / 合并 / 移出已掌握 / 文本导入 / 导出
struct DeckManageView: View {
    @EnvironmentObject var appState: AppState
    @State private var decks: [UserDeckVO] = []
    @State private var isLoading = false
    @State private var message: String?
    @State private var showCreateSheet = false
    @State private var showCloneSheet = false
    @State private var selectedDeck: UserDeckVO?
    @State private var newDeckName = ""
    @State private var newDeckDesc = ""
    @State private var shareCodeInput = ""
    @State private var previewShare: DeckShareVO?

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

                HStack(spacing: 10) {
                    Button {
                        newDeckName = ""
                        newDeckDesc = ""
                        showCreateSheet = true
                    } label: {
                        Label("新建卡组", systemImage: "plus.circle.fill")
                            .frame(maxWidth: .infinity)
                    }
                    .buttonStyle(CompactActionButtonStyle(tint: AppColor.primary))

                    Button {
                        shareCodeInput = ""
                        previewShare = nil
                        showCloneSheet = true
                    } label: {
                        Label("分享码克隆", systemImage: "square.and.arrow.down")
                            .frame(maxWidth: .infinity)
                    }
                    .buttonStyle(CompactActionButtonStyle(tint: AppColor.success))
                }
                .padding(.horizontal, AppSpacing.lg)

                if isLoading && decks.isEmpty {
                    LoadingSection()
                } else if decks.isEmpty {
                    AppEmptyStateView(
                        icon: "square.stack.3d.up",
                        title: "暂无自定义卡组",
                        subtitle: "把错题、重点或考纲专题归集到卡组中高效刷题"
                    )
                } else {
                    LazyVStack(spacing: 10) {
                        ForEach(decks, id: \.deckId) { deck in
                            deckRow(deck)
                        }
                    }
                    .padding(.horizontal, AppSpacing.lg)
                }
            }
            .padding(.vertical, AppSpacing.md)
        }
        .background(AppColor.pageBackground)
        .navigationTitle("自定义卡组")
        .navigationBarTitleDisplayMode(.inline)
        .refreshable {
            await loadDecks()
        }
        .sheet(isPresented: $showCreateSheet) {
            NavigationStack {
                Form {
                    Section("卡组信息") {
                        TextField("卡组名称", text: $newDeckName)
                        TextField("简介（可选）", text: $newDeckDesc)
                    }
                }
                .navigationTitle("新建卡组")
                .navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    ToolbarItem(placement: .navigationBarLeading) {
                        Button("取消") { showCreateSheet = false }
                    }
                    ToolbarItem(placement: .navigationBarTrailing) {
                        Button("创建") {
                            Task { await createDeck() }
                        }
                        .disabled(newDeckName.trimmingCharacters(in: .whitespaces).isEmpty)
                    }
                }
            }
        }
        .sheet(isPresented: $showCloneSheet) {
            NavigationStack {
                VStack(spacing: AppSpacing.md) {
                    TextField("输入卡组分享码", text: $shareCodeInput)
                        .padding(AppSpacing.md)
                        .background(AppColor.subtleBackground)
                        .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))

                    HStack(spacing: 10) {
                        Button("预览") {
                            Task { await previewDeck() }
                        }
                        .buttonStyle(CompactActionButtonStyle(tint: AppColor.primary))

                        Button("一键克隆") {
                            Task { await cloneDeck() }
                        }
                        .buttonStyle(CompactActionButtonStyle(tint: AppColor.success))
                    }

                    if let preview = previewShare {
                        VStack(alignment: .leading, spacing: 6) {
                            Text(preview.deckName)
                                .font(.system(size: 16, weight: .semibold))
                            Text(preview.description ?? "暂无简介")
                                .font(.system(size: 13))
                                .foregroundColor(AppColor.textSecondary)
                            Text("共 \(preview.cardCount) 张 · 已被克隆 \(preview.cloneCount ?? 0) 次")
                                .font(.system(size: 12))
                                .foregroundColor(AppColor.primary)
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .appCardStyle()
                    }
                    Spacer()
                }
                .padding(AppSpacing.lg)
                .navigationTitle("分享码克隆卡组")
                .navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    ToolbarItem(placement: .navigationBarTrailing) {
                        Button("关闭") { showCloneSheet = false }
                    }
                }
            }
        }
        .navigationDestination(item: $selectedDeck) { deck in
            DeckDetailView(deck: deck)
        }
        .task {
            await loadDecks()
        }
    }

    private func deckRow(_ deck: UserDeckVO) -> some View {
        let total = deck.cardCount ?? 0
        let mastered = deck.masteredCount ?? 0
        let progress = total > 0 ? Double(mastered) / Double(total) : 0
        return VStack(alignment: .leading, spacing: 8) {
            HStack {
                Text(deck.deckName)
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundColor(AppColor.textPrimary)
                Spacer()
                if let code = deck.shareCode, !code.isEmpty {
                    Text("码: \(code)")
                        .font(.system(size: 10, design: .monospaced))
                        .foregroundColor(AppColor.textSecondary)
                        .padding(.horizontal, 6)
                        .padding(.vertical, 2)
                        .background(AppColor.subtleBackground)
                        .clipShape(Capsule())
                }
            }
            if let desc = deck.description, !desc.isEmpty {
                Text(desc)
                    .font(.system(size: 12))
                    .foregroundColor(AppColor.textSecondary)
                    .lineLimit(2)
            }
            AppProgressBar(progress: progress, foregroundColor: AppColor.primary)
            HStack {
                Text("已掌握 \(mastered) / \(total) 张")
                    .font(.system(size: 11))
                    .foregroundColor(AppColor.textSecondary)
                Spacer()
                Button("进入") {
                    selectedDeck = deck
                }
                .font(.system(size: 12, weight: .semibold))
                .foregroundColor(AppColor.primary)

                Button("删除") {
                    Task { await deleteDeck(deckId: deck.deckId) }
                }
                .font(.system(size: 12, weight: .medium))
                .foregroundColor(AppColor.error)
                .padding(.leading, 8)
            }
        }
        .appCardStyle(radius: AppRadius.md, padding: AppSpacing.md)
    }

    @MainActor
    private func loadDecks() async {
        isLoading = true
        message = nil
        do {
            decks = try await DeepStudyApiService.shared.deckList(token: appState.token)
        } catch {
            message = error.localizedDescription
        }
        isLoading = false
    }

    @MainActor
    private func createDeck() async {
        let dto = UserDeckDTO(
            deckId: nil,
            deckName: newDeckName.trimmingCharacters(in: .whitespaces),
            description: newDeckDesc.trimmingCharacters(in: .whitespaces).isEmpty ? nil : newDeckDesc,
            coverTheme: "indigo",
            isPublic: 0
        )
        do {
            _ = try await DeepStudyApiService.shared.deckCreate(dto: dto, token: appState.token)
            showCreateSheet = false
            message = "卡组已创建"
            await loadDecks()
        } catch {
            message = error.localizedDescription
        }
    }

    @MainActor
    private func deleteDeck(deckId: Int) async {
        do {
            try await DeepStudyApiService.shared.deckDelete(deckId: deckId, token: appState.token)
            decks.removeAll { $0.deckId == deckId }
            message = "卡组已删除"
        } catch {
            message = error.localizedDescription
        }
    }

    @MainActor
    private func previewDeck() async {
        let code = shareCodeInput.trimmingCharacters(in: .whitespaces)
        guard !code.isEmpty else { return }
        do {
            previewShare = try await DeepStudyApiService.shared.deckSharePreview(shareCode: code, token: appState.token)
        } catch {
            message = error.localizedDescription
        }
    }

    @MainActor
    private func cloneDeck() async {
        let code = shareCodeInput.trimmingCharacters(in: .whitespaces)
        guard !code.isEmpty else { return }
        do {
            _ = try await DeepStudyApiService.shared.deckClone(shareCode: code, token: appState.token)
            showCloneSheet = false
            message = "克隆成功"
            await loadDecks()
        } catch {
            message = error.localizedDescription
        }
    }
}

extension UserDeckVO: Identifiable, Hashable {
    var id: Int { deckId }
    static func == (lhs: UserDeckVO, rhs: UserDeckVO) -> Bool { lhs.deckId == rhs.deckId }
    func hash(into hasher: inout Hasher) { hasher.combine(deckId) }
}

/// 卡组详情：查看卡片 / 移出卡片 / 移出已掌握 / 导出
struct DeckDetailView: View {
    let deck: UserDeckVO
    @EnvironmentObject var appState: AppState
    @State private var cards: [DeckCardVO] = []
    @State private var isLoading = false
    @State private var message: String?
    @State private var exportText: String?
    @State private var showExportSheet = false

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

                HStack(spacing: 10) {
                    Button {
                        Task { await pruneMastered() }
                    } label: {
                        Label("移出已掌握", systemImage: "scissors")
                            .frame(maxWidth: .infinity)
                    }
                    .buttonStyle(CompactActionButtonStyle(tint: AppColor.warning))

                    Button {
                        Task { await exportDeck() }
                    } label: {
                        Label("导出 Markdown", systemImage: "square.and.arrow.up")
                            .frame(maxWidth: .infinity)
                    }
                    .buttonStyle(CompactActionButtonStyle(tint: AppColor.success))
                }
                .padding(.horizontal, AppSpacing.lg)

                if isLoading && cards.isEmpty {
                    LoadingSection()
                } else if cards.isEmpty {
                    AppEmptyStateView(icon: "tray", title: "卡组暂无卡片")
                } else {
                    LazyVStack(spacing: 10) {
                        ForEach(cards, id: \.cardId) { card in
                            VStack(alignment: .leading, spacing: 6) {
                                Text(card.frontContent.replacingOccurrences(of: "\\n", with: "\n"))
                                    .font(.system(size: 14, weight: .medium))
                                    .foregroundColor(AppColor.textPrimary)
                                if let back = card.backContent, !back.isEmpty {
                                    Text(back.replacingOccurrences(of: "\\n", with: "\n"))
                                        .font(.system(size: 12))
                                        .foregroundColor(AppColor.textSecondary)
                                        .lineLimit(2)
                                }
                                HStack {
                                    Spacer()
                                    Button("移出") {
                                        Task { await removeCard(cardId: card.cardId) }
                                    }
                                    .font(.system(size: 12))
                                    .foregroundColor(AppColor.error)
                                }
                            }
                            .appCardStyle(radius: AppRadius.md, padding: AppSpacing.md)
                        }
                    }
                    .padding(.horizontal, AppSpacing.lg)
                }
            }
            .padding(.vertical, AppSpacing.md)
        }
        .background(AppColor.pageBackground)
        .navigationTitle(deck.deckName)
        .navigationBarTitleDisplayMode(.inline)
        .sheet(isPresented: $showExportSheet) {
            NavigationStack {
                ScrollView {
                    Text(exportText ?? "")
                        .font(.system(size: 12, design: .monospaced))
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(AppSpacing.lg)
                }
                .navigationTitle("导出卡组")
                .navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    ToolbarItem(placement: .navigationBarLeading) {
                        Button("复制") { UIPasteboard.general.string = exportText ?? "" }
                    }
                    ToolbarItem(placement: .navigationBarTrailing) {
                        Button("关闭") { showExportSheet = false }
                    }
                }
            }
        }
        .task {
            await loadCards()
        }
    }

    @MainActor
    private func loadCards() async {
        isLoading = true
        do {
            cards = try await DeepStudyApiService.shared.deckCards(deckId: deck.deckId, token: appState.token)
        } catch {
            message = error.localizedDescription
        }
        isLoading = false
    }

    @MainActor
    private func removeCard(cardId: Int) async {
        do {
            _ = try await DeepStudyApiService.shared.deckRemoveCards(deckId: deck.deckId, cardIds: [cardId], token: appState.token)
            cards.removeAll { $0.cardId == cardId }
            message = "已移出"
        } catch {
            message = error.localizedDescription
        }
    }

    @MainActor
    private func pruneMastered() async {
        do {
            _ = try await V2ApiService.shared.pruneMasteredFromDeck(deckId: deck.deckId, token: appState.token)
            message = "已清理已掌握卡片"
            await loadCards()
        } catch {
            message = error.localizedDescription
        }
    }

    @MainActor
    private func exportDeck() async {
        do {
            let res = try await V2ApiService.shared.exportDeck(deckId: Int64(deck.deckId), format: "MARKDOWN", token: appState.token)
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
