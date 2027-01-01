import SwiftUI

/// v2.7 卡组广场与研友自习室：公开卡组订阅/评分 + 自习室加入/打卡/周榜
struct PlazaView: View {
    @EnvironmentObject var appState: AppState
    @State private var tab: Int = 0
    @State private var decks: [V2PlazaDeckVO] = []
    @State private var subscriptions: [V2PlazaDeckVO] = []
    @State private var groups: [V2StudyGroupVO] = []
    @State private var ranking: V2GroupRankingVO?
    @State private var presence: V3GroupPresenceVO?
    @State private var isLoading = false
    @State private var message: String?

    var body: some View {
        VStack(spacing: 0) {
            Picker("", selection: $tab) {
                Text("共享卡组广场").tag(0)
                Text("研友自习室").tag(1)
            }
            .pickerStyle(.segmented)
            .padding(.horizontal, AppSpacing.lg)
            .padding(.vertical, AppSpacing.sm)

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

                    if tab == 0 {
                        deckSection
                    } else {
                        groupSection
                    }
                }
                .padding(.vertical, AppSpacing.md)
            }
            .background(AppColor.pageBackground)
        }
        .background(AppColor.pageBackground)
        .navigationTitle("卡组广场")
        .navigationBarTitleDisplayMode(.inline)
        .overlay {
            if isLoading { LoadingSection() }
        }
        .task {
            await loadAll()
        }
    }

    // MARK: - 共享卡组广场

    private var deckSection: some View {
        VStack(alignment: .leading, spacing: AppSpacing.sm) {
            if decks.isEmpty && !isLoading {
                AppEmptyStateView(icon: "square.stack.3d.up", title: "暂无公开卡组")
            } else {
                ForEach(decks, id: \.deckId) { deck in
                    VStack(alignment: .leading, spacing: 8) {
                        HStack {
                            Text(deck.deckName ?? "")
                                .font(.system(size: 15, weight: .semibold))
                                .foregroundColor(AppColor.textPrimary)
                            Spacer()
                            if deck.hasUpdate == true {
                                Text("有更新")
                                    .font(.system(size: 10, weight: .semibold))
                                    .foregroundColor(AppColor.warning)
                                    .padding(.horizontal, 8)
                                    .padding(.vertical, 3)
                                    .background(AppColor.warningLight)
                                    .clipShape(Capsule())
                            }
                        }
                        Text(deck.description ?? "")
                            .font(.system(size: 12))
                            .foregroundColor(AppColor.textSecondary)
                            .lineLimit(2)
                        Text("订阅 \(deck.subscriberCount ?? 0) · 评分 \(formatDouble(deck.ratingAvg)) · 克隆 \(deck.cloneCount ?? 0)")
                            .font(.system(size: 11))
                            .foregroundColor(AppColor.textSecondary)

                        HStack(spacing: AppSpacing.sm) {
                            Button {
                                Task { await toggleSubscribe(deckId: deck.deckId) }
                            } label: {
                                Text(deck.subscribed == true ? "已订阅（点击取消）" : "订阅卡组")
                                    .font(.system(size: 12, weight: .semibold))
                                    .foregroundColor(.white)
                                    .frame(maxWidth: .infinity)
                                    .frame(height: 34)
                                    .background(deck.subscribed == true ? AppColor.success : AppColor.primary)
                                    .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))
                            }
                            .buttonStyle(.plain)

                            Button {
                                Task { await rateDeck(deckId: deck.deckId) }
                            } label: {
                                Text("评分 5")
                                    .font(.system(size: 12, weight: .semibold))
                                    .foregroundColor(AppColor.primary)
                                    .frame(width: 68, height: 34)
                                    .background(AppColor.primarySoft)
                                    .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))
                            }
                            .buttonStyle(.plain)

                            if deck.subscribed == true && deck.hasUpdate == true {
                                Button {
                                    Task { await syncDeck(deckId: deck.deckId) }
                                } label: {
                                    Text("同步")
                                        .font(.system(size: 12, weight: .semibold))
                                        .foregroundColor(AppColor.warning)
                                        .frame(width: 56, height: 34)
                                        .background(AppColor.warningLight)
                                        .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }
                    .appCardStyle(radius: AppRadius.lg, padding: AppSpacing.md)
                    .padding(.horizontal, AppSpacing.lg)
                }
            }
        }
    }

    // MARK: - 研友自习室

    private var groupSection: some View {
        VStack(alignment: .leading, spacing: AppSpacing.sm) {
            if groups.isEmpty && !isLoading {
                AppEmptyStateView(icon: "person.3", title: "暂无公开自习室")
            } else {
                ForEach(groups, id: \.groupId) { group in
                    VStack(alignment: .leading, spacing: 8) {
                        HStack {
                            Text(group.groupName ?? "")
                                .font(.system(size: 15, weight: .semibold))
                                .foregroundColor(AppColor.textPrimary)
                            Spacer()
                            Text("\(group.memberCount ?? 0)/\(group.maxMembers ?? 0) 人")
                                .font(.system(size: 11))
                                .foregroundColor(AppColor.textSecondary)
                        }
                        Text(group.description ?? "")
                            .font(.system(size: 12))
                            .foregroundColor(AppColor.textSecondary)
                            .lineLimit(2)
                        Text("邀请码 \(group.inviteCode ?? "") · 每日目标 \(group.dailyTargetCards ?? 0) 张")
                            .font(.system(size: 11))
                            .foregroundColor(AppColor.textSecondary)

                        HStack(spacing: AppSpacing.sm) {
                            if group.joined == true {
                                Button {
                                    Task { await checkin(groupId: group.groupId) }
                                } label: {
                                    Text("今日打卡")
                                        .font(.system(size: 12, weight: .semibold))
                                        .foregroundColor(.white)
                                        .frame(maxWidth: .infinity)
                                        .frame(height: 34)
                                        .background(AppColor.success)
                                        .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))
                                }
                                .buttonStyle(.plain)

                                Button {
                                    Task { await loadRanking(groupId: group.groupId) }
                                } label: {
                                    Text("周榜")
                                        .font(.system(size: 12, weight: .semibold))
                                        .foregroundColor(AppColor.primary)
                                        .frame(width: 58, height: 34)
                                        .background(AppColor.primarySoft)
                                        .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))
                                }
                                .buttonStyle(.plain)

                                Button {
                                    Task { await loadPresence(groupId: group.groupId) }
                                } label: {
                                    Text("在线")
                                        .font(.system(size: 12, weight: .semibold))
                                        .foregroundColor(AppColor.info)
                                        .frame(width: 58, height: 34)
                                        .background(AppColor.infoLight)
                                        .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))
                                }
                                .buttonStyle(.plain)

                                Button {
                                    Task { await leaveGroup(groupId: group.groupId) }
                                } label: {
                                    Text("退出")
                                        .font(.system(size: 12, weight: .semibold))
                                        .foregroundColor(AppColor.error)
                                        .frame(width: 52, height: 34)
                                        .background(AppColor.errorLight)
                                        .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))
                                }
                                .buttonStyle(.plain)
                            } else {
                                Button {
                                    Task { await joinGroup(groupId: group.groupId) }
                                } label: {
                                    Text("加入小组")
                                        .font(.system(size: 12, weight: .semibold))
                                        .foregroundColor(.white)
                                        .frame(maxWidth: .infinity)
                                        .frame(height: 34)
                                        .background(AppColor.primary)
                                        .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))
                                }
                                .buttonStyle(.plain)
                            }
                        }

                        if let ranking = ranking, ranking.groupId == group.groupId {
                            VStack(alignment: .leading, spacing: 6) {
                                Text("近 7 天打卡榜 · 今日已打卡 \(ranking.todayCheckinCount ?? 0) 人")
                                    .font(.system(size: 11, weight: .semibold))
                                    .foregroundColor(AppColor.textPrimary)
                                ForEach(ranking.rankings.prefix(5), id: \.rank) { item in
                                    HStack {
                                        Text("#\(item.rank ?? 0) 用户 \(item.userId ?? 0)")
                                            .font(.system(size: 11))
                                            .foregroundColor(AppColor.textSecondary)
                                        Spacer()
                                        Text("打卡 \(item.checkinDays ?? 0) 天 · \(item.totalCards ?? 0) 张")
                                            .font(.system(size: 11))
                                            .foregroundColor(AppColor.textSecondary)
                                    }
                                }
                            }
                            .padding(.top, 6)
                        }

                        if let presence = presence, presence.groupId == group.groupId, let members = presence.members, !members.isEmpty {
                            VStack(alignment: .leading, spacing: 6) {
                                Text("正在专注 · \(presence.focusingCount ?? members.count) 人")
                                    .font(.system(size: 11, weight: .semibold))
                                    .foregroundColor(AppColor.info)
                                ForEach(Array(members.prefix(5).enumerated()), id: \.offset) { _, m in
                                    HStack {
                                        Text(m.nickname ?? "研友 #\(m.userId ?? 0)")
                                            .font(.system(size: 11))
                                        Spacer()
                                        Text("余 \(m.remainingMinutes ?? 0) 分钟 · 加油 \(m.cheerCount ?? 0)")
                                            .font(.system(size: 10))
                                            .foregroundColor(AppColor.textSecondary)
                                        if let uid = m.userId {
                                            Button("加油") {
                                                Task { await cheer(groupId: group.groupId, targetUserId: uid) }
                                            }
                                            .font(.system(size: 10, weight: .semibold))
                                            .foregroundColor(AppColor.warning)
                                        }
                                    }
                                }
                            }
                            .padding(.top, 6)
                        }
                    }
                    .appCardStyle(radius: AppRadius.lg, padding: AppSpacing.md)
                    .padding(.horizontal, AppSpacing.lg)
                }
            }
        }
    }

    private func formatDouble(_ value: Double?) -> String {
        guard let value = value else { return "0.0" }
        return String(format: "%.1f", value)
    }

    @MainActor
    private func loadAll() async {
        isLoading = true
        message = nil
        let token = appState.token
        async let decksTask = V2ApiService.shared.plazaDecks(token: token)
        async let groupsTask = V2ApiService.shared.groupList(token: token)
        do {
            decks = try await decksTask
            groups = try await groupsTask
        } catch {
            message = error.localizedDescription
        }
        isLoading = false
    }

    @MainActor
    private func toggleSubscribe(deckId: Int) async {
        do {
            _ = try await V2ApiService.shared.plazaToggleSubscribe(deckId: deckId, token: appState.token)
            decks = try await V2ApiService.shared.plazaDecks(token: appState.token)
        } catch {
            message = error.localizedDescription
        }
    }

    @MainActor
    private func rateDeck(deckId: Int) async {
        do {
            _ = try await V2ApiService.shared.plazaRateDeck(deckId: deckId, rating: 5, token: appState.token)
            decks = try await V2ApiService.shared.plazaDecks(token: appState.token)
            message = "评分成功"
        } catch {
            message = error.localizedDescription
        }
    }

    @MainActor
    private func joinGroup(groupId: Int) async {
        do {
            _ = try await V2ApiService.shared.groupJoin(groupId: groupId, token: appState.token)
            groups = try await V2ApiService.shared.groupList(token: appState.token)
            message = "已加入自习室"
        } catch {
            message = error.localizedDescription
        }
    }

    @MainActor
    private func leaveGroup(groupId: Int) async {
        do {
            try await V2ApiService.shared.groupLeave(groupId: groupId, token: appState.token)
            groups = try await V2ApiService.shared.groupList(token: appState.token)
            message = "已退出自习室"
        } catch {
            message = error.localizedDescription
        }
    }

    @MainActor
    private func checkin(groupId: Int) async {
        do {
            _ = try await V2ApiService.shared.groupCheckin(
                groupId: groupId,
                studiedCards: 20,
                note: "已完成今日打卡",
                token: appState.token
            )
            message = "今日打卡成功"
        } catch {
            message = error.localizedDescription
        }
    }

    @MainActor
    private func syncDeck(deckId: Int) async {
        do {
            _ = try await V2ApiService.shared.plazaSyncDeck(deckId: deckId, token: appState.token)
            decks = try await V2ApiService.shared.plazaDecks(token: appState.token)
            message = "已同步最新卡组内容"
        } catch {
            message = error.localizedDescription
        }
    }

    @MainActor
    private func loadPresence(groupId: Int) async {
        do {
            presence = try await V2ApiService.shared.groupPresence(groupId: groupId, token: appState.token)
        } catch {
            message = error.localizedDescription
        }
    }

    @MainActor
    private func cheer(groupId: Int, targetUserId: Int) async {
        do {
            let res = try await V2ApiService.shared.groupCheer(groupId: groupId, targetUserId: targetUserId, token: appState.token)
            message = res.message ?? "已送出加油！"
            await loadPresence(groupId: groupId)
        } catch {
            message = error.localizedDescription
        }
    }

    @MainActor
    private func loadRanking(groupId: Int) async {
        do {
            ranking = try await V2ApiService.shared.groupRanking(groupId: groupId, token: appState.token)
        } catch {
            message = error.localizedDescription
        }
    }
}
