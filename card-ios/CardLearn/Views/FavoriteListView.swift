import SwiftUI

/// v1.6+ 收藏夹：分页列表 / 编辑备注 / 取消收藏 / 打包卡组 / 导出
struct FavoriteListView: View {
    @EnvironmentObject var appState: AppState
    @State private var items: [FavoriteCardVO] = []
    @State private var total = 0
    @State private var pageNum = 1
    @State private var isLoading = false
    @State private var message: String?
    @State private var editingItem: FavoriteCardVO?
    @State private var remarkDraft = ""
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

                // 顶部快捷操作
                HStack(spacing: 10) {
                    Button {
                        Task { await packFavoritesToDeck() }
                    } label: {
                        Label("打包为卡组", systemImage: "square.stack.3d.up")
                            .frame(maxWidth: .infinity)
                    }
                    .buttonStyle(CompactActionButtonStyle(tint: AppColor.primary))

                    Button {
                        Task { await exportFavorites() }
                    } label: {
                        Label("导出收藏", systemImage: "square.and.arrow.up")
                            .frame(maxWidth: .infinity)
                    }
                    .buttonStyle(CompactActionButtonStyle(tint: AppColor.success))
                }
                .padding(.horizontal, AppSpacing.lg)

                if isLoading && items.isEmpty {
                    LoadingSection()
                } else if items.isEmpty {
                    AppEmptyStateView(
                        icon: "star",
                        iconColor: AppColor.gold,
                        title: "还没有收藏的卡片",
                        subtitle: "在学习卡片时点击收藏，重要考点随时复习"
                    )
                } else {
                    LazyVStack(spacing: 10) {
                        ForEach(items, id: \.cardId) { item in
                            favoriteRow(item)
                        }
                        if items.count < total {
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
        .navigationTitle("我的收藏 (\(total))")
        .navigationBarTitleDisplayMode(.inline)
        .refreshable {
            await reload()
        }
        .alert("编辑收藏备注", isPresented: Binding(
            get: { editingItem != nil },
            set: { if !$0 { editingItem = nil } }
        )) {
            TextField("输入备注", text: $remarkDraft)
            Button("保存") {
                if let item = editingItem {
                    Task { await saveRemark(cardId: item.cardId, remark: remarkDraft) }
                }
            }
            Button("取消", role: .cancel) { editingItem = nil }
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
                .navigationTitle("导出收藏夹")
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

    private func favoriteRow(_ item: FavoriteCardVO) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                if let subject = item.subjectName {
                    Text(subject)
                        .font(.system(size: 11, weight: .semibold))
                        .foregroundColor(AppColor.primary)
                        .padding(.horizontal, 8)
                        .padding(.vertical, 3)
                        .background(AppColor.primarySoft)
                        .clipShape(Capsule())
                }
                Spacer()
                if let favTime = item.favoriteTime {
                    Text(DateUtils.formatDisplayTime(favTime))
                        .font(.system(size: 11))
                        .foregroundColor(AppColor.textSecondary)
                }
            }

            Text(item.frontContent.replacingOccurrences(of: "\\n", with: "\n"))
                .font(.system(size: 14, weight: .medium))
                .foregroundColor(AppColor.textPrimary)
                .lineLimit(3)

            if let back = item.backContent, !back.isEmpty {
                Text(back.replacingOccurrences(of: "\\n", with: "\n"))
                    .font(.system(size: 12))
                    .foregroundColor(AppColor.textSecondary)
                    .lineLimit(2)
            }

            if let remark = item.remark, !remark.isEmpty {
                HStack(spacing: 4) {
                    Image(systemName: "note.text")
                        .font(.system(size: 11))
                    Text("备注：\(remark)")
                        .font(.system(size: 12))
                }
                .foregroundColor(AppColor.warning)
            }

            HStack(spacing: 16) {
                Spacer()
                Button("备注") {
                    remarkDraft = item.remark ?? ""
                    editingItem = item
                }
                .font(.system(size: 12, weight: .medium))
                .foregroundColor(AppColor.primary)

                Button("取消收藏") {
                    Task { await toggleRemove(cardId: item.cardId) }
                }
                .font(.system(size: 12, weight: .medium))
                .foregroundColor(AppColor.error)
            }
        }
        .appCardStyle(radius: AppRadius.md, padding: AppSpacing.md)
    }

    @MainActor
    private func reload() async {
        isLoading = true
        message = nil
        pageNum = 1
        do {
            let page = try await DeepStudyApiService.shared.favoriteList(pageNum: 1, pageSize: pageSize, token: appState.token)
            items = page.records
            total = page.total
        } catch {
            message = error.localizedDescription
        }
        isLoading = false
    }

    @MainActor
    private func loadMore() async {
        let next = pageNum + 1
        do {
            let page = try await DeepStudyApiService.shared.favoriteList(pageNum: next, pageSize: pageSize, token: appState.token)
            items.append(contentsOf: page.records)
            total = page.total
            pageNum = next
        } catch {
            message = error.localizedDescription
        }
    }

    @MainActor
    private func toggleRemove(cardId: Int) async {
        do {
            _ = try await DeepStudyApiService.shared.favoriteToggle(cardId: cardId, token: appState.token)
            items.removeAll { $0.cardId == cardId }
            total = max(0, total - 1)
            message = "已取消收藏"
        } catch {
            message = error.localizedDescription
        }
    }

    @MainActor
    private func saveRemark(cardId: Int, remark: String) async {
        do {
            try await V2ApiService.shared.updateFavoriteRemark(cardId: cardId, remark: remark, token: appState.token)
            message = "备注已更新"
            editingItem = nil
            await reload()
        } catch {
            message = error.localizedDescription
        }
    }

    @MainActor
    private func packFavoritesToDeck() async {
        do {
            let res = try await V2ApiService.shared.createDeckFromFavorites(token: appState.token)
            let name = (res["deckName"] as? String) ?? "收藏专项卡组"
            message = "已打包为卡组「\(name)」"
        } catch {
            message = error.localizedDescription
        }
    }

    @MainActor
    private func exportFavorites() async {
        do {
            let res = try await V2ApiService.shared.exportFavorites(token: appState.token)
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
