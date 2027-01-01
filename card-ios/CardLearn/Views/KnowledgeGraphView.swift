import SwiftUI

/// v2.0 知识图谱：科目知识点节点与关联边浏览 / 推荐边 / 重建语义向量
struct KnowledgeGraphView: View {
    @EnvironmentObject var appState: AppState
    @State private var subjects: [Subject] = []
    @State private var selectedSubjectId: Int?
    @State private var graph: V2KnowledgeGraphVO?
    @State private var isLoading = false
    @State private var message: String?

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
                                    Task { await loadGraph(subjectId: subject.subjectId) }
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

                if let graph = graph {
                    HStack(spacing: AppSpacing.md) {
                        graphStat("知识节点", "\(graph.nodes.count)")
                        graphStat("关联边", "\(graph.edges.count)")
                    }
                    .appCardStyle()
                    .padding(.horizontal, AppSpacing.lg)

                    Button {
                        Task { await rebuildEmbeddings() }
                    } label: {
                        Label("重建当前科目语义向量", systemImage: "arrow.clockwise.circle")
                            .frame(maxWidth: .infinity)
                    }
                    .buttonStyle(CompactActionButtonStyle(tint: AppColor.primary))
                    .padding(.horizontal, AppSpacing.lg)

                    if !graph.nodes.isEmpty {
                        AppSectionHeader(title: "核心节点", subtitle: "\(graph.nodes.count) 个")
                        LazyVStack(spacing: 8) {
                            ForEach(Array(graph.nodes.enumerated()), id: \.offset) { _, node in
                                HStack {
                                    VStack(alignment: .leading, spacing: 3) {
                                        Text(node.title ?? "节点 #\(node.cardId ?? 0)")
                                            .font(.system(size: 14, weight: .medium))
                                            .foregroundColor(AppColor.textPrimary)
                                            .lineLimit(2)
                                        Text("难度 \(node.difficultyLevel ?? 1) · 深度 \(node.depth ?? 0)")
                                            .font(.system(size: 11))
                                            .foregroundColor(AppColor.textSecondary)
                                    }
                                    Spacer()
                                    masteryBadge(node.masteryStatus)
                                }
                                .appCardStyle(radius: AppRadius.md, padding: AppSpacing.md)
                            }
                        }
                        .padding(.horizontal, AppSpacing.lg)
                    }

                    if !graph.edges.isEmpty {
                        AppSectionHeader(title: "知识关联边", subtitle: "\(graph.edges.count) 条")
                        LazyVStack(spacing: 8) {
                            ForEach(Array(graph.edges.prefix(40).enumerated()), id: \.offset) { _, edge in
                                VStack(alignment: .leading, spacing: 4) {
                                    HStack {
                                        Text("#\(edge.sourceCardId ?? 0) → #\(edge.targetCardId ?? 0)")
                                            .font(.system(size: 12, weight: .semibold, design: .monospaced))
                                        Spacer()
                                        Text(edge.edgeType ?? "RELATED")
                                            .font(.system(size: 10, weight: .bold))
                                            .foregroundColor(AppColor.info)
                                            .padding(.horizontal, 6)
                                            .padding(.vertical, 2)
                                            .background(AppColor.infoLight)
                                            .clipShape(Capsule())
                                    }
                                    if let reason = edge.reason, !reason.isEmpty {
                                        Text(reason)
                                            .font(.system(size: 11))
                                            .foregroundColor(AppColor.textSecondary)
                                    }
                                }
                                .appCardStyle(radius: AppRadius.md, padding: AppSpacing.md)
                            }
                        }
                        .padding(.horizontal, AppSpacing.lg)
                    }
                } else if isLoading {
                    LoadingSection()
                } else {
                    AppEmptyStateView(icon: "point.3.connected.trianglepath.dotted", title: "暂无知识图谱数据")
                }
            }
            .padding(.vertical, AppSpacing.md)
        }
        .background(AppColor.pageBackground)
        .navigationTitle("知识图谱")
        .navigationBarTitleDisplayMode(.inline)
        .task {
            await loadSubjects()
        }
    }

    private func graphStat(_ title: String, _ value: String) -> some View {
        VStack(spacing: 3) {
            Text(value)
                .font(.system(size: 22, weight: .bold, design: .rounded))
                .foregroundColor(AppColor.primary)
            Text(title)
                .font(.system(size: 11))
                .foregroundColor(AppColor.textSecondary)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 8)
        .background(AppColor.subtleBackground)
        .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))
    }

    private func masteryBadge(_ status: Int?) -> some View {
        let (text, color): (String, Color) = {
            switch status {
            case 2: return ("已掌握", AppColor.success)
            case 1: return ("模糊", AppColor.warning)
            default: return ("未学", AppColor.textSecondary)
            }
        }()
        return Text(text)
            .font(.system(size: 10, weight: .semibold))
            .foregroundColor(color)
            .padding(.horizontal, 8)
            .padding(.vertical, 3)
            .background(color.opacity(0.12))
            .clipShape(Capsule())
    }

    @MainActor
    private func loadSubjects() async {
        guard let majorId = appState.selectedMajorId else { return }
        do {
            subjects = try await CardApiService.shared.getSubjectList(majorId: majorId)
            if let first = subjects.first {
                selectedSubjectId = first.subjectId
                await loadGraph(subjectId: first.subjectId)
            }
        } catch {
            message = error.localizedDescription
        }
    }

    @MainActor
    private func loadGraph(subjectId: Int) async {
        isLoading = true
        message = nil
        do {
            graph = try await V2ApiService.shared.graphSubject(subjectId: subjectId, maxNodes: 50, token: appState.token)
        } catch {
            message = error.localizedDescription
        }
        isLoading = false
    }

    @MainActor
    private func rebuildEmbeddings() async {
        guard let subjectId = selectedSubjectId else { return }
        do {
            _ = try await V2ApiService.shared.graphRebuildEmbeddings(subjectId: subjectId, token: appState.token)
            message = "语义向量重建任务已触发"
            await loadGraph(subjectId: subjectId)
        } catch {
            message = error.localizedDescription
        }
    }
}
