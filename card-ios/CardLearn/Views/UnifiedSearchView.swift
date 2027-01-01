import SwiftUI

/// v3.5 全局统一搜索：同时检索卡片 / 章节 / 真题题目
struct UnifiedSearchView: View {
    @EnvironmentObject var appState: AppState
    @State private var query = ""
    @State private var result: V3UnifiedSearchVO?
    @State private var isLoading = false
    @State private var errorMessage: String?

    var body: some View {
        ScrollView {
            VStack(spacing: AppSpacing.md) {
                HStack(spacing: 8) {
                    TextField("搜索考点、章节或真题关键词...", text: $query)
                        .font(.system(size: 14))
                        .submitLabel(.search)
                        .onSubmit {
                            Task { await performSearch() }
                        }
                    if !query.isEmpty {
                        Button {
                            query = ""
                            result = nil
                        } label: {
                            Image(systemName: "xmark.circle.fill")
                                .foregroundColor(AppColor.textSecondary)
                        }
                    }
                    Button("搜索") {
                        Task { await performSearch() }
                    }
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundColor(AppColor.primary)
                }
                .padding(.horizontal, 12)
                .padding(.vertical, 10)
                .background(AppColor.cardBackground)
                .clipShape(RoundedRectangle(cornerRadius: AppRadius.md, style: .continuous))
                .padding(.horizontal, AppSpacing.lg)

                if let error = errorMessage {
                    Text(error)
                        .font(.system(size: 13))
                        .foregroundColor(AppColor.error)
                        .padding(.horizontal, AppSpacing.lg)
                }

                if isLoading {
                    LoadingSection()
                } else if let result = result {
                    let cards = result.cards ?? []
                    let chapters = result.chapters ?? []
                    let questions = result.questions ?? []

                    if cards.isEmpty && chapters.isEmpty && questions.isEmpty {
                        AppEmptyStateView(icon: "magnifyingglass", title: "未找到匹配结果", subtitle: "换个关键词试试")
                    } else {
                        if !cards.isEmpty {
                            AppSectionHeader(title: "知识卡片", subtitle: "\(cards.count) 条")
                            LazyVStack(spacing: 8) {
                                ForEach(Array(cards.enumerated()), id: \.offset) { _, card in
                                    VStack(alignment: .leading, spacing: 4) {
                                        Text((card.frontContent ?? "").replacingOccurrences(of: "\\n", with: "\n"))
                                            .font(.system(size: 14, weight: .medium))
                                            .foregroundColor(AppColor.textPrimary)
                                            .lineLimit(2)
                                        Text(card.cardType ?? "STANDARD")
                                            .font(.system(size: 10))
                                            .foregroundColor(AppColor.primary)
                                    }
                                    .frame(maxWidth: .infinity, alignment: .leading)
                                    .appCardStyle(radius: AppRadius.md, padding: AppSpacing.md)
                                }
                            }
                            .padding(.horizontal, AppSpacing.lg)
                        }

                        if !chapters.isEmpty {
                            AppSectionHeader(title: "章节目录", subtitle: "\(chapters.count) 条")
                            LazyVStack(spacing: 8) {
                                ForEach(Array(chapters.enumerated()), id: \.offset) { _, ch in
                                    VStack(alignment: .leading, spacing: 3) {
                                        Text(ch.chapterName ?? "")
                                            .font(.system(size: 14, weight: .semibold))
                                        if let desc = ch.description, !desc.isEmpty {
                                            Text(desc)
                                                .font(.system(size: 12))
                                                .foregroundColor(AppColor.textSecondary)
                                                .lineLimit(2)
                                        }
                                    }
                                    .frame(maxWidth: .infinity, alignment: .leading)
                                    .appCardStyle(radius: AppRadius.md, padding: AppSpacing.md)
                                }
                            }
                            .padding(.horizontal, AppSpacing.lg)
                        }

                        if !questions.isEmpty {
                            AppSectionHeader(title: "真题题目", subtitle: "\(questions.count) 条")
                            LazyVStack(spacing: 8) {
                                ForEach(Array(questions.enumerated()), id: \.offset) { _, q in
                                    VStack(alignment: .leading, spacing: 4) {
                                        Text(q.paperTitle ?? "试卷")
                                            .font(.system(size: 11, weight: .semibold))
                                            .foregroundColor(AppColor.info)
                                        Text((q.stem ?? "").replacingOccurrences(of: "\\n", with: "\n"))
                                            .font(.system(size: 13))
                                            .foregroundColor(AppColor.textPrimary)
                                            .lineLimit(3)
                                    }
                                    .frame(maxWidth: .infinity, alignment: .leading)
                                    .appCardStyle(radius: AppRadius.md, padding: AppSpacing.md)
                                }
                            }
                            .padding(.horizontal, AppSpacing.lg)
                        }
                    }
                } else {
                    AppEmptyStateView(
                        icon: "magnifyingglass.circle",
                        title: "全局统一检索",
                        subtitle: "一键搜索卡片、章节与历年真题"
                    )
                }
            }
            .padding(.vertical, AppSpacing.md)
        }
        .background(AppColor.pageBackground)
        .navigationTitle("全局搜索")
        .navigationBarTitleDisplayMode(.inline)
    }

    @MainActor
    private func performSearch() async {
        let keyword = query.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !keyword.isEmpty else { return }
        isLoading = true
        errorMessage = nil
        do {
            result = try await V2ApiService.shared.unifiedSearch(q: keyword, limit: 20, token: appState.token)
        } catch {
            errorMessage = error.localizedDescription
        }
        isLoading = false
    }
}
