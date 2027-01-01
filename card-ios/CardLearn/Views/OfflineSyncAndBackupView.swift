import SwiftUI

/// v1.8 + v5.3 离线增量同步与学习数据备份/恢复
struct OfflineSyncAndBackupView: View {
    @EnvironmentObject var appState: AppState
    @State private var syncStatus: OfflineSyncStatusVO?
    @State private var latestPackInfo: String?
    @State private var backupJson: String = ""
    @State private var restoreJson: String = ""
    @State private var showExportSheet = false
    @State private var showRestoreSheet = false
    @State private var isLoading = false
    @State private var message: String?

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

                // 离线同步状态
                VStack(alignment: .leading, spacing: 12) {
                    Text("离线增量同步")
                        .font(.system(size: 16, weight: .semibold))
                    if let status = syncStatus {
                        Text("最近同步：\(status.lastSyncedAt ?? "从未同步")")
                            .font(.system(size: 13))
                            .foregroundColor(AppColor.textMedium)
                        Text("已同步卡片：\(status.totalSyncedCount) 张 · 科目数：\(status.subjects.count)")
                            .font(.system(size: 12))
                            .foregroundColor(AppColor.textSecondary)
                    } else if isLoading {
                        ProgressView()
                    }

                    if let info = latestPackInfo {
                        Text(info)
                            .font(.system(size: 12))
                            .foregroundColor(AppColor.success)
                    }

                    Button {
                        Task { await pullOfflinePack() }
                    } label: {
                        Label("拉取最新离线学习包", systemImage: "arrow.down.circle.fill")
                            .font(.system(size: 14, weight: .semibold))
                            .foregroundColor(.white)
                            .frame(maxWidth: .infinity)
                            .frame(height: 42)
                            .background(AppColor.primary)
                            .clipShape(RoundedRectangle(cornerRadius: AppRadius.md, style: .continuous))
                    }
                    .buttonStyle(.plain)
                }
                .appCardStyle()
                .padding(.horizontal, AppSpacing.lg)

                // 学习记忆备份与恢复
                VStack(alignment: .leading, spacing: 12) {
                    Text("记忆数据备份与恢复")
                        .font(.system(size: 16, weight: .semibold))
                    Text("导出你在 FSRS/SM2 下的全部复习进度、卡组和偏好，支持跨账号或灾难恢复。")
                        .font(.system(size: 12))
                        .foregroundColor(AppColor.textSecondary)

                    HStack(spacing: 10) {
                        Button {
                            Task { await exportBackup() }
                        } label: {
                            Label("导出备份", systemImage: "square.and.arrow.up")
                                .frame(maxWidth: .infinity)
                        }
                        .buttonStyle(CompactActionButtonStyle(tint: AppColor.success))

                        Button {
                            restoreJson = ""
                            showRestoreSheet = true
                        } label: {
                            Label("导入恢复", systemImage: "square.and.arrow.down")
                                .frame(maxWidth: .infinity)
                        }
                        .buttonStyle(CompactActionButtonStyle(tint: AppColor.warning))
                    }
                }
                .appCardStyle()
                .padding(.horizontal, AppSpacing.lg)
            }
            .padding(.vertical, AppSpacing.md)
        }
        .background(AppColor.pageBackground)
        .navigationTitle("离线同步与备份")
        .navigationBarTitleDisplayMode(.inline)
        .sheet(isPresented: $showExportSheet) {
            NavigationStack {
                ScrollView {
                    Text(backupJson)
                        .font(.system(size: 11, design: .monospaced))
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(AppSpacing.lg)
                }
                .navigationTitle("备份 JSON")
                .navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    ToolbarItem(placement: .navigationBarLeading) {
                        Button("复制") {
                            UIPasteboard.general.string = backupJson
                            message = "备份 JSON 已复制"
                        }
                    }
                    ToolbarItem(placement: .navigationBarTrailing) {
                        Button("关闭") { showExportSheet = false }
                    }
                }
            }
        }
        .sheet(isPresented: $showRestoreSheet) {
            NavigationStack {
                VStack(spacing: AppSpacing.md) {
                    TextEditor(text: $restoreJson)
                        .font(.system(size: 12, design: .monospaced))
                        .padding(8)
                        .background(AppColor.cardBackground)
                        .clipShape(RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous))
                        .frame(minHeight: 220)

                    Button {
                        Task { await restoreBackup() }
                    } label: {
                        Text("确认恢复")
                            .font(.system(size: 15, weight: .semibold))
                            .foregroundColor(.white)
                            .frame(maxWidth: .infinity)
                            .frame(height: 44)
                            .background(AppColor.primary)
                            .clipShape(RoundedRectangle(cornerRadius: AppRadius.md, style: .continuous))
                    }
                    .buttonStyle(.plain)
                    Spacer()
                }
                .padding(AppSpacing.lg)
                .navigationTitle("导入恢复备份")
                .navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    ToolbarItem(placement: .navigationBarTrailing) {
                        Button("关闭") { showRestoreSheet = false }
                    }
                }
            }
        }
        .task {
            await loadStatus()
        }
    }

    @MainActor
    private func loadStatus() async {
        isLoading = true
        do {
            syncStatus = try await OfflineSyncService.shared.getStatus(token: appState.token)
        } catch {
            message = error.localizedDescription
        }
        isLoading = false
    }

    @MainActor
    private func pullOfflinePack() async {
        isLoading = true
        message = nil
        do {
            let pack = try await OfflineSyncService.shared.pullPack(token: appState.token)
            latestPackInfo = "已拉取：\(pack.cards.count) 张卡片、\(pack.chapters.count) 个章节、\(pack.progressList.count) 条进度"
            await loadStatus()
        } catch {
            message = error.localizedDescription
        }
        isLoading = false
    }

    @MainActor
    private func exportBackup() async {
        do {
            let res = try await V2ApiService.shared.exportMemoryBackup(token: appState.token)
            if let data = try? JSONSerialization.data(withJSONObject: res, options: .prettyPrinted),
               let text = String(data: data, encoding: .utf8) {
                backupJson = text
            } else {
                backupJson = "\(res)"
            }
            showExportSheet = true
        } catch {
            message = error.localizedDescription
        }
    }

    @MainActor
    private func restoreBackup() async {
        guard let data = restoreJson.data(using: .utf8),
              let payload = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            message = "JSON 格式无效，请检查后重试"
            return
        }
        do {
            _ = try await V2ApiService.shared.restoreMemoryBackup(payload: payload, token: appState.token)
            showRestoreSheet = false
            message = "备份已成功恢复"
        } catch {
            message = error.localizedDescription
        }
    }
}
