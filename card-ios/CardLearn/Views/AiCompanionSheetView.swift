import SwiftUI

/// AI 伴学底部 Sheet：深入讲解 / 易混对比 / 费曼自测（v1.5）
struct AiCompanionSheetView: View {
    let cardId: Int
    let action: String
    let token: String
    let onAdopt: (Int) -> Void

    @Environment(\.dismiss) private var dismiss

    @State private var loading: Bool = false
    @State private var resultMarkdown: String = ""
    @State private var cacheHit: Bool = false
    @State private var errorMessage: String = ""
    @State private var feynmanAnswer: String = ""
    @State private var feynmanResult: FeynmanRecordVO?
    @State private var history: [FeynmanRecordVO] = []

    private var title: String {
        switch action {
        case "explain": return "AI 深入讲解"
        case "compare": return "AI 易混对比"
        default: return "费曼自测"
        }
    }

    var body: some View {
        NavigationView {
            ScrollView {
                VStack(alignment: .leading, spacing: AppSpacing.md) {
                    if action == "feynman" {
                        feynmanSection
                    } else {
                        explainSection
                    }
                }
                .padding(AppSpacing.lg)
            }
            .background(AppColor.pageBackground.ignoresSafeArea())
            .navigationTitle(title)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button("关闭") { dismiss() }
                        .foregroundColor(AppColor.primary)
                }
            }
        }
        .onAppear {
            if action == "feynman" {
                loadHistory()
            } else {
                loadResult()
            }
        }
    }

    // MARK: - 讲解 / 对比

    @ViewBuilder
    private var explainSection: some View {
        if loading {
            HStack(spacing: AppSpacing.sm) {
                ProgressView()
                Text("AI 正在生成，请稍候…")
                    .font(.system(size: 14))
                    .foregroundColor(AppColor.textSecondary)
            }
            .frame(maxWidth: .infinity, minHeight: 160)
        } else if !errorMessage.isEmpty {
            Text(errorMessage)
                .font(.system(size: 14))
                .foregroundColor(AppColor.textSecondary)
                .frame(maxWidth: .infinity, minHeight: 120)
        } else if !resultMarkdown.isEmpty {
            if cacheHit {
                Text("全站缓存命中")
                    .font(.system(size: 11, weight: .semibold))
                    .foregroundColor(AppColor.primary)
                    .padding(.horizontal, 10)
                    .padding(.vertical, 4)
                    .background(AppColor.primarySoft)
                    .cornerRadius(999)
            }
            MarkdownText(resultMarkdown, fontSize: 15)
        } else {
            Text("暂无内容")
                .font(.system(size: 14))
                .foregroundColor(AppColor.textSecondary)
                .frame(maxWidth: .infinity, minHeight: 120)
        }
    }

    // MARK: - 费曼自测

    @ViewBuilder
    private var feynmanSection: some View {
        VStack(alignment: .leading, spacing: AppSpacing.sm) {
            Text("用你自己的话复述这个知识点（10-1000 字）")
                .font(.system(size: 13, weight: .semibold))
                .foregroundColor(AppColor.textSecondary)
            TextEditor(text: $feynmanAnswer)
                .frame(minHeight: 120)
                .padding(8)
                .background(AppColor.cardBackground)
                .cornerRadius(12)
                .overlay(
                    RoundedRectangle(cornerRadius: 12)
                        .stroke(AppColor.divider, lineWidth: 1)
                )
            HStack {
                Spacer()
                Text("\(feynmanAnswer.count) / 1000")
                    .font(.system(size: 11))
                    .foregroundColor(AppColor.textSecondary)
            }
            Button(action: submitFeynman) {
                Text(loading ? "AI 批改中…" : "提交 AI 批改")
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundColor(.white)
                    .frame(maxWidth: .infinity)
                    .frame(height: 46)
                    .background(feynmanAnswer.trimmingCharacters(in: .whitespacesAndNewlines).count >= 10 ? AppColor.primary : AppColor.textSecondary.opacity(0.4))
                    .cornerRadius(14)
            }
            .disabled(loading || feynmanAnswer.trimmingCharacters(in: .whitespacesAndNewlines).count < 10)
        }

        if let result = feynmanResult {
            VStack(alignment: .leading, spacing: AppSpacing.sm) {
                Text("AI 批改结果")
                    .font(.system(size: 15, weight: .bold))
                    .foregroundColor(AppColor.textPrimary)
                scoreRow(title: "综合评分", value: result.score)
                scoreRow(title: "准确性", value: result.accuracyScore ?? result.score)
                scoreRow(title: "完整性", value: result.completenessScore ?? result.score)

                HStack {
                    Text("AI 建议掌握度：\(suggestedStatusText(result.suggestedStatus ?? 0))")
                        .font(.system(size: 13))
                        .foregroundColor(AppColor.textSecondary)
                    Spacer()
                    Button(action: {
                        onAdopt(result.suggestedStatus ?? 0)
                        dismiss()
                    }) {
                        Text("采纳并评定")
                            .font(.system(size: 13, weight: .semibold))
                            .foregroundColor(.white)
                            .padding(.horizontal, 14)
                            .padding(.vertical, 8)
                            .background(AppColor.primary)
                            .cornerRadius(999)
                    }
                }
                .padding(12)
                .background(AppColor.cardBackground)
                .cornerRadius(12)

                MarkdownText(result.feedbackMarkdown, fontSize: 14)
            }
            .padding(.top, AppSpacing.md)
        }

        if !history.isEmpty {
            VStack(alignment: .leading, spacing: AppSpacing.sm) {
                Text("历史自测记录")
                    .font(.system(size: 15, weight: .bold))
                    .foregroundColor(AppColor.textPrimary)
                ForEach(Array(history.enumerated()), id: \.offset) { _, item in
                    VStack(alignment: .leading, spacing: 4) {
                        Text("综合 \(item.score) 分 · 准确性 \(item.accuracyScore ?? item.score) · 完整性 \(item.completenessScore ?? item.score)")
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundColor(AppColor.primary)
                        Text(item.userAnswer)
                            .font(.system(size: 13))
                            .foregroundColor(AppColor.textSecondary)
                            .lineLimit(3)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(12)
                    .background(AppColor.cardBackground)
                    .cornerRadius(12)
                }
            }
            .padding(.top, AppSpacing.md)
        }
    }

    @ViewBuilder
    private func scoreRow(title: String, value: Int) -> some View {
        HStack(spacing: AppSpacing.sm) {
            Text(title)
                .font(.system(size: 13))
                .foregroundColor(AppColor.textSecondary)
                .frame(width: 60, alignment: .leading)
            GeometryReader { geo in
                ZStack(alignment: .leading) {
                    RoundedRectangle(cornerRadius: 4)
                        .fill(AppColor.divider.opacity(0.5))
                    RoundedRectangle(cornerRadius: 4)
                        .fill(AppColor.primary)
                        .frame(width: max(0, min(1, CGFloat(value) / 100.0)) * geo.size.width)
                }
            }
            .frame(height: 8)
            Text("\(value)")
                .font(.system(size: 13, weight: .bold))
                .foregroundColor(AppColor.textPrimary)
                .frame(width: 32, alignment: .trailing)
        }
    }

    private func suggestedStatusText(_ status: Int) -> String {
        switch status {
        case 2: return "掌握"
        case 1: return "模糊"
        default: return "不熟"
        }
    }

    // MARK: - Actions

    private func loadResult() {
        loading = true
        errorMessage = ""
        Task {
            do {
                let result: AiCompanionVO
                if action == "explain" {
                    result = try await AiCompanionApiService.shared.explain(cardId: cardId, token: token)
                } else {
                    result = try await AiCompanionApiService.shared.compare(cardId: cardId, token: token)
                }
                await MainActor.run {
                    self.loading = false
                    self.resultMarkdown = result.resultMarkdown
                    self.cacheHit = result.cacheHit ?? false
                }
            } catch {
                await MainActor.run {
                    self.loading = false
                    self.errorMessage = error.localizedDescription
                }
            }
        }
    }

    private func loadHistory() {
        Task {
            do {
                let records = try await AiCompanionApiService.shared.feynmanHistory(cardId: cardId, token: token)
                await MainActor.run {
                    self.history = records
                }
            } catch {
                await MainActor.run {
                    self.history = []
                }
            }
        }
    }

    private func submitFeynman() {
        let answer = feynmanAnswer.trimmingCharacters(in: .whitespacesAndNewlines)
        guard answer.count >= 10 else { return }
        loading = true
        Task {
            do {
                let result = try await AiCompanionApiService.shared.feynman(cardId: cardId, userAnswer: answer, token: token)
                await MainActor.run {
                    self.loading = false
                    self.feynmanResult = result
                    self.history.insert(result, at: 0)
                    self.feynmanAnswer = ""
                }
            } catch {
                await MainActor.run {
                    self.loading = false
                    self.errorMessage = error.localizedDescription
                }
            }
        }
    }
}
