import SwiftUI
import Combine

/// v2.9 番茄专注计时器：开始 / 暂停 / 结算 / 放弃 / 今日专注统计与经验奖励
struct FocusTimerView: View {
    @EnvironmentObject var appState: AppState
    @State private var plannedMinutes: Int = 25
    @State private var remainingSeconds: Int = 25 * 60
    @State private var isRunning = false
    @State private var activeSession: V2FocusSessionVO?
    @State private var summary: V2FocusSummaryVO?
    @State private var completedCards: Int = 0
    @State private var message: String?

    private let timer = Timer.publish(every: 1, on: .main, in: .common).autoconnect()

    var body: some View {
        ScrollView {
            VStack(spacing: AppSpacing.lg) {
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

                // 计时器主盘
                VStack(spacing: 16) {
                    if activeSession == nil {
                        Picker("专注时长", selection: $plannedMinutes) {
                            Text("15 分钟").tag(15)
                            Text("25 分钟").tag(25)
                            Text("45 分钟").tag(45)
                        }
                        .pickerStyle(.segmented)
                        .onChange(of: plannedMinutes) { newVal in
                            remainingSeconds = newVal * 60
                        }
                    }

                    Text(timeString(remainingSeconds))
                        .font(.system(size: 56, weight: .bold, design: .rounded))
                        .monospacedDigit()
                        .foregroundColor(AppColor.primary)
                        .padding(.vertical, 20)

                    if activeSession != nil {
                        Stepper("本轮完成卡片：\(completedCards) 张", value: $completedCards, in: 0...200)
                            .font(.system(size: 14))
                    }

                    HStack(spacing: 12) {
                        if activeSession == nil {
                            Button {
                                Task { await startFocus() }
                            } label: {
                                Text("开始专注")
                                    .font(.system(size: 15, weight: .semibold))
                                    .foregroundColor(.white)
                                    .frame(maxWidth: .infinity)
                                    .frame(height: 46)
                                    .background(AppColor.primary)
                                    .clipShape(RoundedRectangle(cornerRadius: AppRadius.md, style: .continuous))
                            }
                            .buttonStyle(.plain)
                        } else {
                            Button {
                                isRunning.toggle()
                            } label: {
                                Text(isRunning ? "暂停" : "继续")
                                    .font(.system(size: 15, weight: .semibold))
                                    .foregroundColor(AppColor.primary)
                                    .frame(maxWidth: .infinity)
                                    .frame(height: 46)
                                    .background(AppColor.primarySoft)
                                    .clipShape(RoundedRectangle(cornerRadius: AppRadius.md, style: .continuous))
                            }
                            .buttonStyle(.plain)

                            Button {
                                Task { await finishFocus(aborted: false) }
                            } label: {
                                Text("提前结算")
                                    .font(.system(size: 15, weight: .semibold))
                                    .foregroundColor(.white)
                                    .frame(maxWidth: .infinity)
                                    .frame(height: 46)
                                    .background(AppColor.success)
                                    .clipShape(RoundedRectangle(cornerRadius: AppRadius.md, style: .continuous))
                            }
                            .buttonStyle(.plain)
                        }
                    }

                    if activeSession != nil {
                        Button("放弃本轮") {
                            Task { await finishFocus(aborted: true) }
                        }
                        .font(.system(size: 13))
                        .foregroundColor(AppColor.error)
                    }
                }
                .appCardStyle()
                .padding(.horizontal, AppSpacing.lg)

                // 今日与累计统计
                VStack(alignment: .leading, spacing: 12) {
                    Text("专注统计")
                        .font(.system(size: 16, weight: .semibold))
                        .foregroundColor(AppColor.textPrimary)

                    HStack(spacing: AppSpacing.md) {
                        focusStat(title: "今日分钟", value: "\(summary?.todayMinutes ?? 0)")
                        focusStat(title: "累计轮次", value: "\(summary?.completedSessions ?? 0)")
                        focusStat(title: "今日经验", value: "+\(summary?.awardedExpToday ?? 0)")
                    }
                }
                .appCardStyle()
                .padding(.horizontal, AppSpacing.lg)
            }
            .padding(.vertical, AppSpacing.md)
        }
        .background(AppColor.pageBackground)
        .navigationTitle("番茄专注")
        .navigationBarTitleDisplayMode(.inline)
        .onReceive(timer) { _ in
            guard isRunning, activeSession != nil else { return }
            if remainingSeconds > 0 {
                remainingSeconds -= 1
            } else {
                isRunning = false
                Task { await finishFocus(aborted: false) }
            }
        }
        .task {
            await loadSummary()
        }
    }

    private func focusStat(title: String, value: String) -> some View {
        VStack(spacing: 4) {
            Text(value)
                .font(.system(size: 20, weight: .bold, design: .rounded))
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

    private func timeString(_ totalSeconds: Int) -> String {
        let m = totalSeconds / 60
        let s = totalSeconds % 60
        return String(format: "%02d:%02d", m, s)
    }

    @MainActor
    private func loadSummary() async {
        do {
            summary = try await V2ApiService.shared.focusSummary(token: appState.token)
        } catch {
            // 统计加载失败不阻断计时
        }
    }

    @MainActor
    private func startFocus() async {
        message = nil
        do {
            let session = try await V2ApiService.shared.focusStart(
                mode: "POMODORO",
                plannedMinutes: plannedMinutes,
                token: appState.token
            )
            activeSession = session
            remainingSeconds = plannedMinutes * 60
            completedCards = 0
            isRunning = true
        } catch {
            message = error.localizedDescription
        }
    }

    @MainActor
    private func finishFocus(aborted: Bool) async {
        guard let sessionId = activeSession?.sessionId else { return }
        let elapsedMin = max(1, (plannedMinutes * 60 - remainingSeconds + 59) / 60)
        isRunning = false
        do {
            let result = try await V2ApiService.shared.focusFinish(
                sessionId: sessionId,
                actualMinutes: elapsedMin,
                completedCards: completedCards,
                aborted: aborted,
                token: appState.token
            )
            activeSession = nil
            remainingSeconds = plannedMinutes * 60
            message = aborted ? "已结束本轮专注" : "专注完成！获得经验 +\(result.expAwarded ?? 0)"
            await loadSummary()
        } catch {
            message = error.localizedDescription
        }
    }
}
