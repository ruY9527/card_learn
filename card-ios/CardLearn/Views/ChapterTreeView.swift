import SwiftUI

/// v1.6 章节目录树：按科目展示层级章节、掌握度与到期数，支持直接发起快测
struct ChapterTreeView: View {
    @EnvironmentObject var appState: AppState
    @State private var subjects: [Subject] = []
    @State private var selectedSubjectId: Int?
    @State private var tree: [ChapterTreeVO] = []
    @State private var isLoading = false
    @State private var errorMessage: String?
    @State private var quizChapter: ChapterTreeVO?
    @State private var drillChapter: ChapterTreeVO?
    @State private var questionSummaryByChapter: [Int: ChapterQuestionSummaryVO] = [:]

    var body: some View {
        ScrollView {
            VStack(spacing: AppSpacing.md) {
                if !subjects.isEmpty {
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(subjects) { subject in
                                let active = selectedSubjectId == subject.subjectId
                                Button {
                                    selectedSubjectId = subject.subjectId
                                    Task { await loadTree(subjectId: subject.subjectId) }
                                } label: {
                                    Text(subject.subjectName)
                                        .font(.system(size: 12, weight: .medium))
                                        .foregroundColor(active ? .white : AppColor.textPrimary)
                                        .padding(.horizontal, 12)
                                        .padding(.vertical, 7)
                                        .background(active ? AppColor.primary : AppColor.cardBackground)
                                        .clipShape(Capsule())
                                }
                                .buttonStyle(.plain)
                            }
                        }
                        .padding(.horizontal, AppSpacing.lg)
                    }
                }

                if let error = errorMessage {
                    Text(error)
                        .font(.system(size: 13))
                        .foregroundColor(AppColor.error)
                        .padding(.horizontal, AppSpacing.lg)
                }

                if isLoading {
                    LoadingSection()
                } else if tree.isEmpty {
                    AppEmptyStateView(
                        icon: "list.bullet.indent",
                        title: "暂无章节目录",
                        subtitle: "切换科目或等待内容管理员配置章节"
                    )
                } else {
                    LazyVStack(spacing: 10) {
                        ForEach(tree, id: \.chapterId) { node in
                            chapterNodeCard(node, depth: 0)
                        }
                    }
                    .padding(.horizontal, AppSpacing.lg)
                }
            }
            .padding(.vertical, AppSpacing.md)
        }
        .background(AppColor.pageBackground)
        .navigationTitle("章节学习")
        .navigationBarTitleDisplayMode(.inline)
        .navigationDestination(item: $quizChapter) { chapter in
            QuizView(presetSubjectId: chapter.subjectId, presetChapterId: chapter.chapterId)
        }
        .navigationDestination(item: $drillChapter) { chapter in
            QuestionBankView(presetSubjectId: chapter.subjectId, presetChapterId: chapter.chapterId)
        }
        .task {
            await loadSubjects()
        }
    }

    private func chapterNodeCard(_ node: ChapterTreeVO, depth: Int) -> AnyView {
        AnyView(
            VStack(alignment: .leading, spacing: 8) {
                HStack {
                    VStack(alignment: .leading, spacing: 3) {
                        Text(node.chapterName)
                            .font(.system(size: depth == 0 ? 15 : 14, weight: depth == 0 ? .semibold : .medium))
                            .foregroundColor(AppColor.textPrimary)
                        Text("共 \(node.totalCards) 张 · 已掌握 \(node.masteredCards) · 待复习 \(node.dueCards)")
                            .font(.system(size: 11))
                            .foregroundColor(AppColor.textSecondary)
                    }
                    Spacer()
                    Text("\(Int(node.masteryRate))%")
                        .font(.system(size: 13, weight: .bold, design: .rounded))
                        .foregroundColor(AppColor.primary)
                }

                AppProgressBar(
                    progress: node.masteryRate > 1 ? node.masteryRate / 100.0 : node.masteryRate,
                    foregroundColor: AppColor.primary
                )

                HStack(spacing: 12) {
                    if let qs = questionSummaryByChapter[node.chapterId], (qs.totalCount ?? 0) > 0 {
                        Text("题库 \(qs.totalCount ?? 0) 题 · 真题 \(qs.realExamCount ?? 0) · 正确率 \(qs.accuracyRate ?? 0)%")
                            .font(.system(size: 11))
                            .foregroundColor(AppColor.info)
                    } else if let desc = node.description, !desc.isEmpty {
                        Text(desc)
                            .font(.system(size: 11))
                            .foregroundColor(AppColor.textSecondary)
                            .lineLimit(1)
                    }
                    Spacer()
                    Button("本章刷题") {
                        drillChapter = node
                    }
                    .font(.system(size: 12, weight: .semibold))
                    .foregroundColor(AppColor.success)

                    Button("章节快测") {
                        quizChapter = node
                    }
                    .font(.system(size: 12, weight: .semibold))
                    .foregroundColor(AppColor.primary)
                }

                if !node.children.isEmpty {
                    VStack(spacing: 8) {
                        ForEach(node.children, id: \.chapterId) { child in
                            chapterNodeCard(child, depth: depth + 1)
                        }
                    }
                    .padding(.leading, 12)
                }
            }
            .appCardStyle(radius: AppRadius.md, padding: AppSpacing.md)
        )
    }

    @MainActor
    private func loadSubjects() async {
        guard let majorId = appState.selectedMajorId else { return }
        do {
            subjects = try await CardApiService.shared.getSubjectList(majorId: majorId)
            if let first = subjects.first {
                selectedSubjectId = first.subjectId
                await loadTree(subjectId: first.subjectId)
            }
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    @MainActor
    private func loadTree(subjectId: Int) async {
        isLoading = true
        errorMessage = nil
        do {
            tree = try await DeepStudyApiService.shared.chapterTree(subjectId: subjectId, token: appState.token)
            if let summaries = try? await QuestionAndV7ApiService.shared.getChapterQuestionSummaries(subjectId: subjectId, token: appState.token) {
                var map: [Int: ChapterQuestionSummaryVO] = [:]
                for s in summaries {
                    map[s.chapterId] = s
                }
                questionSummaryByChapter = map
            } else {
                questionSummaryByChapter = [:]
            }
        } catch {
            errorMessage = error.localizedDescription
        }
        isLoading = false
    }
}

extension ChapterTreeVO: Identifiable, Hashable {
    var id: Int { chapterId }
    static func == (lhs: ChapterTreeVO, rhs: ChapterTreeVO) -> Bool { lhs.chapterId == rhs.chapterId }
    func hash(into hasher: inout Hasher) { hasher.combine(chapterId) }
}
