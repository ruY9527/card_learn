import SwiftUI

/// v3.0 多轮 AI 私教工作台：会话管理 / RAG 引用来源 / 多轮追问 / 今日额度提示
struct TutorChatView: View {
    var presetCardId: Int? = nil
    var presetSubjectId: Int? = nil

    @EnvironmentObject var appState: AppState
    @State private var sessions: [V3TutorSessionVO] = []
    @State private var activeSession: V3TutorSessionVO?
    @State private var messages: [V3TutorMessageVO] = []
    @State private var inputText = ""
    @State private var remainingToday: Int?
    @State private var isLoading = false
    @State private var isSending = false
    @State private var errorMessage: String?

    var body: some View {
        Group {
            if let session = activeSession {
                chatView(session)
            } else {
                sessionListView
            }
        }
        .background(AppColor.pageBackground)
        .navigationTitle(activeSession?.title ?? "AI 私教")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .navigationBarTrailing) {
                if activeSession != nil {
                    Button("会话") {
                        activeSession = nil
                        messages = []
                        Task { await loadSessions() }
                    }
                } else {
                    Button {
                        Task { await createSession() }
                    } label: {
                        Image(systemName: "square.and.pencil")
                    }
                }
            }
        }
        .task {
            await loadSessions()
        }
    }

    private var sessionListView: some View {
        ScrollView {
            VStack(spacing: AppSpacing.md) {
                if let error = errorMessage {
                    Text(error)
                        .font(.system(size: 13))
                        .foregroundColor(AppColor.error)
                        .padding(.horizontal, AppSpacing.lg)
                }

                Button {
                    Task { await createSession() }
                } label: {
                    HStack(spacing: 6) {
                        Image(systemName: "sparkles")
                        Text("开启新的 AI 私教对话")
                    }
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundColor(.white)
                    .frame(maxWidth: .infinity)
                    .frame(height: 44)
                    .background(AppColor.primary)
                    .clipShape(RoundedRectangle(cornerRadius: AppRadius.md, style: .continuous))
                }
                .buttonStyle(.plain)
                .padding(.horizontal, AppSpacing.lg)

                if isLoading && sessions.isEmpty {
                    LoadingSection()
                } else if sessions.isEmpty {
                    AppEmptyStateView(
                        icon: "bubble.left.and.text.bubble.right",
                        title: "暂无私教对话",
                        subtitle: "针对考点随时追问，AI 会结合知识图谱为你解答"
                    )
                } else {
                    LazyVStack(spacing: 10) {
                        ForEach(sessions, id: \.sessionId) { session in
                            HStack {
                                Button {
                                    Task { await openSession(session) }
                                } label: {
                                    VStack(alignment: .leading, spacing: 4) {
                                        Text(session.title ?? "未命名会话")
                                            .font(.system(size: 15, weight: .semibold))
                                            .foregroundColor(AppColor.textPrimary)
                                            .lineLimit(1)
                                        Text("\(session.messageCount ?? 0) 条消息 · \(session.mode ?? "TUTOR")")
                                            .font(.system(size: 11))
                                            .foregroundColor(AppColor.textSecondary)
                                    }
                                    .frame(maxWidth: .infinity, alignment: .leading)
                                }
                                .buttonStyle(.plain)

                                if let sid = session.sessionId {
                                    Button {
                                        Task { await deleteSession(sessionId: sid) }
                                    } label: {
                                        Image(systemName: "trash")
                                            .font(.system(size: 14))
                                            .foregroundColor(AppColor.error)
                                    }
                                    .buttonStyle(.plain)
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
    }

    private func chatView(_ session: V3TutorSessionVO) -> some View {
        VStack(spacing: 0) {
            HStack {
                if let remaining = remainingToday {
                    Text("今日剩余追问额度：\(remaining) 次")
                        .font(.system(size: 11))
                        .foregroundColor(AppColor.textSecondary)
                }
                Spacer()
                if let sid = session.sessionId {
                    Button("总结对话") {
                        Task { await summarizeSession(sessionId: sid) }
                    }
                    .font(.system(size: 11, weight: .semibold))
                    .foregroundColor(AppColor.primary)
                }
            }
            .padding(.horizontal, AppSpacing.lg)
            .padding(.vertical, 6)

            ScrollView {
                LazyVStack(spacing: 12) {
                    ForEach(Array(messages.enumerated()), id: \.offset) { _, msg in
                        messageBubble(msg)
                    }
                }
                .padding(AppSpacing.lg)
            }

            if let error = errorMessage {
                Text(error)
                    .font(.system(size: 12))
                    .foregroundColor(AppColor.error)
                    .padding(.horizontal, AppSpacing.lg)
            }

            HStack(spacing: 8) {
                TextField("继续追问考点、易混点或解题思路...", text: $inputText)
                    .font(.system(size: 14))
                    .padding(.horizontal, 12)
                    .padding(.vertical, 10)
                    .background(AppColor.cardBackground)
                    .clipShape(RoundedRectangle(cornerRadius: AppRadius.md, style: .continuous))

                Button {
                    Task { await sendMessage(session: session) }
                } label: {
                    Image(systemName: isSending ? "hourglass" : "paperplane.fill")
                        .font(.system(size: 16, weight: .semibold))
                        .foregroundColor(.white)
                        .frame(width: 40, height: 40)
                        .background(inputText.trimmingCharacters(in: .whitespaces).isEmpty || isSending ? AppColor.disabledText : AppColor.primary)
                        .clipShape(Circle())
                }
                .disabled(inputText.trimmingCharacters(in: .whitespaces).isEmpty || isSending)
            }
            .padding(AppSpacing.md)
            .background(AppColor.subtleBackground)
        }
    }

    private func messageBubble(_ msg: V3TutorMessageVO) -> some View {
        let isUser = (msg.role ?? "").lowercased() == "user"
        return HStack {
            if isUser { Spacer(minLength: 40) }
            VStack(alignment: isUser ? .trailing : .leading, spacing: 6) {
                Text((msg.content ?? "").replacingOccurrences(of: "\\n", with: "\n"))
                    .font(.system(size: 14))
                    .foregroundColor(isUser ? .white : AppColor.textPrimary)
                    .padding(12)
                    .background(isUser ? AppColor.primary : AppColor.cardBackground)
                    .clipShape(RoundedRectangle(cornerRadius: AppRadius.md, style: .continuous))

                if let sources = msg.ragSources, !sources.isEmpty {
                    VStack(alignment: .leading, spacing: 2) {
                        Text("关联卡片引用：")
                            .font(.system(size: 10, weight: .semibold))
                            .foregroundColor(AppColor.textSecondary)
                        ForEach(Array(sources.enumerated()), id: \.offset) { _, src in
                            Text("· \(src.frontTitle ?? "卡片 #\(src.cardId ?? 0)")")
                                .font(.system(size: 10))
                                .foregroundColor(AppColor.primary)
                        }
                    }
                    .padding(.horizontal, 4)
                }
            }
            if !isUser { Spacer(minLength: 40) }
        }
    }

    @MainActor
    private func loadSessions() async {
        isLoading = true
        errorMessage = nil
        do {
            sessions = try await V2ApiService.shared.tutorSessions(token: appState.token)
        } catch {
            errorMessage = error.localizedDescription
        }
        isLoading = false
    }

    @MainActor
    private func createSession() async {
        isLoading = true
        errorMessage = nil
        do {
            let created = try await V2ApiService.shared.tutorCreateSession(
                cardId: presetCardId,
                subjectId: presetSubjectId,
                title: presetCardId != nil ? "卡片深度答疑" : "备考答疑对话",
                mode: "TUTOR",
                token: appState.token
            )
            activeSession = created
            messages = []
        } catch {
            errorMessage = error.localizedDescription
        }
        isLoading = false
    }

    @MainActor
    private func openSession(_ session: V3TutorSessionVO) async {
        guard let sid = session.sessionId else { return }
        activeSession = session
        isLoading = true
        errorMessage = nil
        do {
            messages = try await V2ApiService.shared.tutorMessages(sessionId: sid, token: appState.token)
        } catch {
            errorMessage = error.localizedDescription
        }
        isLoading = false
    }

    @MainActor
    private func sendMessage(session: V3TutorSessionVO) async {
        guard let sid = session.sessionId else { return }
        let content = inputText.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !content.isEmpty else { return }
        isSending = true
        errorMessage = nil
        inputText = ""
        do {
            let reply = try await V2ApiService.shared.tutorSendMessage(sessionId: sid, content: content, token: appState.token)
            if let userMsg = reply.userMessage { messages.append(userMsg) }
            if let assistantMsg = reply.assistantMessage { messages.append(assistantMsg) }
            remainingToday = reply.remainingToday
        } catch {
            errorMessage = error.localizedDescription
        }
        isSending = false
    }

    @MainActor
    private func deleteSession(sessionId: Int) async {
        do {
            try await V2ApiService.shared.tutorDeleteSession(sessionId: sessionId, token: appState.token)
            sessions.removeAll { $0.sessionId == sessionId }
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    @MainActor
    private func summarizeSession(sessionId: Int) async {
        do {
            let res = try await V2ApiService.shared.tutorSummarizeSession(sessionId: sessionId, token: appState.token)
            if let summary = res["summary"] as? String, !summary.isEmpty {
                errorMessage = "对话总结：\(summary)"
            } else {
                errorMessage = "对话总结已生成"
            }
        } catch {
            errorMessage = error.localizedDescription
        }
    }
}
