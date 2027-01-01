import SwiftUI

/// v6.9 多模型 AI 圆桌讨论室与 Arena 擂台对比
struct AiDiscussionView: View {
    @EnvironmentObject var appState: AppState
    @State private var mode: Int = 0 // 0 roundtable, 1 arena

    // 圆桌讨论
    @State private var scripts: [[String: Any]] = []
    @State private var selectedScriptCode = ""
    @State private var topic = ""
    @State private var sessions: [[String: Any]] = []
    @State private var activeDiscussionId: Int?
    @State private var messages: [[String: Any]] = []
    @State private var interjectText = ""
    @State private var isWorking = false
    @State private var statusMessage: String?

    // 多模型擂台
    @State private var models: [[String: Any]] = []
    @State private var arenaPrompt = ""
    @State private var arenaResultText = ""

    var body: some View {
        VStack(spacing: 0) {
            Picker("模式", selection: $mode) {
                Text("圆桌讨论室").tag(0)
                Text("多模型擂台").tag(1)
            }
            .pickerStyle(.segmented)
            .padding(.horizontal, AppSpacing.lg)
            .padding(.vertical, AppSpacing.sm)

            ScrollView {
                VStack(spacing: AppSpacing.md) {
                    if let msg = statusMessage {
                        Text(msg)
                            .font(.system(size: 13))
                            .foregroundColor(AppColor.primary)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .padding(AppSpacing.md)
                            .background(AppColor.primarySoft)
                            .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))
                            .padding(.horizontal, AppSpacing.lg)
                    }

                    if mode == 0 {
                        roundtableSection
                    } else {
                        arenaSection
                    }
                }
                .padding(.vertical, AppSpacing.md)
            }
        }
        .background(AppColor.pageBackground)
        .navigationTitle("AI 圆桌与擂台")
        .navigationBarTitleDisplayMode(.inline)
        .task {
            await loadMeta()
        }
    }

    private var roundtableSection: some View {
        VStack(alignment: .leading, spacing: AppSpacing.md) {
            // 发起讨论
            VStack(alignment: .leading, spacing: 10) {
                Text("发起多模型圆桌讨论")
                    .font(.system(size: 15, weight: .semibold))
                if !scripts.isEmpty {
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(Array(scripts.enumerated()), id: \.offset) { _, script in
                                let code = (script["scriptCode"] as? String) ?? ""
                                let name = (script["scriptName"] as? String) ?? code
                                let active = selectedScriptCode == code
                                Button(name) {
                                    selectedScriptCode = code
                                }
                                .font(.system(size: 12, weight: .medium))
                                .foregroundColor(active ? .white : AppColor.textPrimary)
                                .padding(.horizontal, 10)
                                .padding(.vertical, 6)
                                .background(active ? AppColor.primary : AppColor.subtleBackground)
                                .clipShape(Capsule())
                            }
                        }
                    }
                }
                TextField("输入要辩论或剖析的考点议题...", text: $topic)
                    .font(.system(size: 14))
                    .padding(10)
                    .background(AppColor.subtleBackground)
                    .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))
                Button {
                    Task { await createSession() }
                } label: {
                    Text(isWorking ? "处理中..." : "创建讨论室")
                        .font(.system(size: 14, weight: .semibold))
                        .foregroundColor(.white)
                        .frame(maxWidth: .infinity)
                        .frame(height: 40)
                        .background(AppColor.primary)
                        .clipShape(RoundedRectangle(cornerRadius: AppRadius.md, style: .continuous))
                }
                .buttonStyle(.plain)
                .disabled(isWorking)
            }
            .appCardStyle()
            .padding(.horizontal, AppSpacing.lg)

            // 会话列表
            if !sessions.isEmpty {
                AppSectionHeader(title: "历史讨论室", subtitle: "\(sessions.count) 个")
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(Array(sessions.enumerated()), id: \.offset) { _, s in
                            let id = (s["discussionId"] as? Int) ?? 0
                            let title = (s["topic"] as? String) ?? "讨论 #\(id)"
                            let active = activeDiscussionId == id
                            Button(title) {
                                activeDiscussionId = id
                                Task { await loadMessages(discussionId: id) }
                            }
                            .font(.system(size: 12, weight: .medium))
                            .lineLimit(1)
                            .foregroundColor(active ? .white : AppColor.textPrimary)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 7)
                            .background(active ? AppColor.primary : AppColor.cardBackground)
                            .clipShape(Capsule())
                        }
                    }
                    .padding(.horizontal, AppSpacing.lg)
                }
            }

            // 当前讨论消息流与控制
            if let did = activeDiscussionId {
                VStack(alignment: .leading, spacing: 10) {
                    HStack(spacing: 8) {
                        Button("推进下一轮") {
                            Task { await advanceTurn(discussionId: did) }
                        }
                        .buttonStyle(CompactActionButtonStyle(tint: AppColor.primary))
                        .disabled(isWorking)

                        Button("生成共识总结") {
                            Task { await summarize(discussionId: did) }
                        }
                        .buttonStyle(CompactActionButtonStyle(tint: AppColor.success))
                        .disabled(isWorking)

                        Button("转卡片") {
                            Task { await toCards(discussionId: did) }
                        }
                        .buttonStyle(CompactActionButtonStyle(tint: AppColor.info))
                        .disabled(isWorking)

                        Button("删除") {
                            Task { await removeSession(discussionId: did) }
                        }
                        .buttonStyle(CompactActionButtonStyle(tint: AppColor.error))
                        .disabled(isWorking)
                    }

                    ForEach(Array(messages.enumerated()), id: \.offset) { _, msg in
                        VStack(alignment: .leading, spacing: 4) {
                            Text((msg["speakerName"] as? String) ?? (msg["role"] as? String) ?? "AI")
                                .font(.system(size: 11, weight: .bold))
                                .foregroundColor(AppColor.primary)
                            Text(((msg["content"] as? String) ?? "").replacingOccurrences(of: "\\n", with: "\n"))
                                .font(.system(size: 13))
                                .foregroundColor(AppColor.textPrimary)
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(10)
                        .background(AppColor.subtleBackground)
                        .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))
                    }

                    HStack(spacing: 8) {
                        TextField("插话提问或纠正方向...", text: $interjectText)
                            .font(.system(size: 13))
                            .padding(10)
                            .background(AppColor.subtleBackground)
                            .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))
                        Button("发送") {
                            Task { await interject(discussionId: did) }
                        }
                        .font(.system(size: 13, weight: .semibold))
                        .foregroundColor(AppColor.primary)
                        .disabled(interjectText.trimmingCharacters(in: .whitespaces).isEmpty || isWorking)
                    }
                }
                .appCardStyle()
                .padding(.horizontal, AppSpacing.lg)
            }
        }
    }

    private var arenaSection: some View {
        VStack(alignment: .leading, spacing: AppSpacing.md) {
            VStack(alignment: .leading, spacing: 10) {
                Text("多模型擂台对比")
                    .font(.system(size: 15, weight: .semibold))
                Text("当前可用模型数：\(models.count)")
                    .font(.system(size: 12))
                    .foregroundColor(AppColor.textSecondary)

                TextField("输入要对比的问题（如：比较 B 树与 B+ 树）...", text: $arenaPrompt)
                    .font(.system(size: 14))
                    .padding(10)
                    .background(AppColor.subtleBackground)
                    .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))

                Button {
                    Task { await runArena() }
                } label: {
                    Text(isWorking ? "对比中..." : "开始并排对比")
                        .font(.system(size: 14, weight: .semibold))
                        .foregroundColor(.white)
                        .frame(maxWidth: .infinity)
                        .frame(height: 42)
                        .background(AppColor.primary)
                        .clipShape(RoundedRectangle(cornerRadius: AppRadius.md, style: .continuous))
                }
                .buttonStyle(.plain)
                .disabled(isWorking || arenaPrompt.trimmingCharacters(in: .whitespaces).isEmpty)

                if !arenaResultText.isEmpty {
                    Text(arenaResultText)
                        .font(.system(size: 12, design: .monospaced))
                        .foregroundColor(AppColor.textPrimary)
                        .padding(10)
                        .background(AppColor.subtleBackground)
                        .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))
                }
            }
            .appCardStyle()
            .padding(.horizontal, AppSpacing.lg)
        }
    }

    @MainActor
    private func loadMeta() async {
        let token = appState.token
        models = (try? await QuestionAndV7ApiService.shared.listAvailableAiModels(token: token)) ?? []
        scripts = (try? await QuestionAndV7ApiService.shared.listDiscussionScripts(token: token)) ?? []
        if selectedScriptCode.isEmpty, let first = scripts.first?["scriptCode"] as? String {
            selectedScriptCode = first
        }
        sessions = (try? await QuestionAndV7ApiService.shared.listDiscussionSessions(token: token)) ?? []
        if activeDiscussionId == nil, let firstId = sessions.first?["discussionId"] as? Int {
            activeDiscussionId = firstId
            await loadMessages(discussionId: firstId)
        }
    }

    @MainActor
    private func loadMessages(discussionId: Int) async {
        messages = (try? await QuestionAndV7ApiService.shared.listDiscussionMessages(discussionId: discussionId, token: appState.token)) ?? []
    }

    @MainActor
    private func createSession() async {
        let t = topic.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !t.isEmpty else { return }
        isWorking = true
        statusMessage = nil
        do {
            let res = try await QuestionAndV7ApiService.shared.createDiscussionSession(
                topic: t,
                scriptCode: selectedScriptCode.isEmpty ? nil : selectedScriptCode,
                token: appState.token
            )
            if let did = res["discussionId"] as? Int {
                activeDiscussionId = did
                sessions.insert(res, at: 0)
                messages = []
                topic = ""
                statusMessage = "讨论室已创建"
            }
        } catch {
            statusMessage = error.localizedDescription
        }
        isWorking = false
    }

    @MainActor
    private func advanceTurn(discussionId: Int) async {
        isWorking = true
        do {
            _ = try await QuestionAndV7ApiService.shared.advanceDiscussionTurn(discussionId: discussionId, token: appState.token)
            await loadMessages(discussionId: discussionId)
        } catch {
            statusMessage = error.localizedDescription
        }
        isWorking = false
    }

    @MainActor
    private func interject(discussionId: Int) async {
        let content = interjectText.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !content.isEmpty else { return }
        isWorking = true
        do {
            _ = try await QuestionAndV7ApiService.shared.interjectDiscussion(discussionId: discussionId, content: content, token: appState.token)
            interjectText = ""
            await loadMessages(discussionId: discussionId)
        } catch {
            statusMessage = error.localizedDescription
        }
        isWorking = false
    }

    @MainActor
    private func summarize(discussionId: Int) async {
        isWorking = true
        do {
            _ = try await QuestionAndV7ApiService.shared.summarizeDiscussion(discussionId: discussionId, token: appState.token)
            await loadMessages(discussionId: discussionId)
            statusMessage = "共识总结已生成"
        } catch {
            statusMessage = error.localizedDescription
        }
        isWorking = false
    }

    @MainActor
    private func toCards(discussionId: Int) async {
        isWorking = true
        do {
            _ = try await QuestionAndV7ApiService.shared.convertDiscussionToCards(discussionId: discussionId, token: appState.token)
            statusMessage = "已将讨论结论转为知识卡片草稿"
        } catch {
            statusMessage = error.localizedDescription
        }
        isWorking = false
    }

    @MainActor
    private func removeSession(discussionId: Int) async {
        isWorking = true
        do {
            try await QuestionAndV7ApiService.shared.deleteDiscussionSession(discussionId: discussionId, token: appState.token)
            sessions.removeAll { ($0["discussionId"] as? Int) == discussionId }
            activeDiscussionId = (sessions.first?["discussionId"] as? Int)
            messages = []
            if let nextId = activeDiscussionId {
                await loadMessages(discussionId: nextId)
            }
            statusMessage = "讨论会话已删除"
        } catch {
            statusMessage = error.localizedDescription
        }
        isWorking = false
    }

    @MainActor
    private func runArena() async {
        let keys = models.prefix(2).compactMap { $0["modelKey"] as? String }
        guard !keys.isEmpty else {
            statusMessage = "当前暂无可用 AI 模型"
            return
        }
        isWorking = true
        do {
            let res = try await QuestionAndV7ApiService.shared.compareArenaModels(
                prompt: arenaPrompt,
                modelKeys: keys,
                token: appState.token
            )
            if let data = try? JSONSerialization.data(withJSONObject: res, options: .prettyPrinted),
               let text = String(data: data, encoding: .utf8) {
                arenaResultText = text
            } else {
                arenaResultText = "\(res)"
            }
        } catch {
            statusMessage = error.localizedDescription
        }
        isWorking = false
    }
}
