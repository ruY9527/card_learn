import SwiftUI

/// v1.9 + v5.3 FSRS 算法设置 / 一键迁移 / 参数校准 / 智能复习负荷重排
struct SmartReviewAndFsrsView: View {
    @EnvironmentObject var appState: AppState
    @State private var algorithm: String = "FSRS"
    @State private var desiredRetention: Double = 0.9
    @State private var settings: V2FsrsSettingsVO?
    @State private var calibrateResult: V2FsrsCalibrateResultVO?
    @State private var profileText: String?
    @State private var spreadDays: Int = 5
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

                // 算法参数设置
                VStack(alignment: .leading, spacing: 14) {
                    Text("记忆调度引擎")
                        .font(.system(size: 16, weight: .semibold))

                    Picker("算法", selection: $algorithm) {
                        Text("FSRS-4.5").tag("FSRS")
                        Text("SM-2").tag("SM2")
                    }
                    .pickerStyle(.segmented)

                    VStack(alignment: .leading, spacing: 4) {
                        HStack {
                            Text("目标保留率")
                            Spacer()
                            Text("\(Int(desiredRetention * 100))%")
                                .font(.system(size: 14, weight: .bold, design: .rounded))
                                .foregroundColor(AppColor.primary)
                        }
                        Slider(value: $desiredRetention, in: 0.75...0.97, step: 0.01)
                    }

                    if let s = settings {
                        Text("已迁移卡片：\(s.migratedCardCount ?? 0) / \(s.totalProgressCount ?? 0)")
                            .font(.system(size: 12))
                            .foregroundColor(AppColor.textSecondary)
                    }

                    Button {
                        Task { await saveSettings() }
                    } label: {
                        Text("保存设置")
                            .font(.system(size: 14, weight: .semibold))
                            .foregroundColor(.white)
                            .frame(maxWidth: .infinity)
                            .frame(height: 42)
                            .background(AppColor.primary)
                            .clipShape(RoundedRectangle(cornerRadius: AppRadius.md, style: .continuous))
                    }
                    .buttonStyle(.plain)

                    HStack(spacing: 10) {
                        Button {
                            Task { await migrateFsrs() }
                        } label: {
                            Label("迁移至 FSRS", systemImage: "arrow.left.arrow.right")
                                .frame(maxWidth: .infinity)
                        }
                        .buttonStyle(CompactActionButtonStyle(tint: AppColor.info))

                        Button {
                            Task { await calibrateFsrs() }
                        } label: {
                            Label("个性化校准", systemImage: "slider.horizontal.3")
                                .frame(maxWidth: .infinity)
                        }
                        .buttonStyle(CompactActionButtonStyle(tint: AppColor.success))
                    }

                    if let c = calibrateResult {
                        Text(c.message ?? (c.calibrated ? "校准成功（样本 \(c.sampleCount ?? 0) 条）" : "样本不足（需 \(c.minRequiredSamples ?? 0) 条）"))
                            .font(.system(size: 12))
                            .foregroundColor(c.calibrated ? AppColor.success : AppColor.warning)
                    }
                }
                .appCardStyle()
                .padding(.horizontal, AppSpacing.lg)

                // 智能复习负荷重排
                VStack(alignment: .leading, spacing: 12) {
                    Text("智能复习均衡排期")
                        .font(.system(size: 16, weight: .semibold))
                    Stepper("平摊至未来 \(spreadDays) 天", value: $spreadDays, in: 2...14)
                        .font(.system(size: 14))
                    Button {
                        Task { await rebalanceQueue() }
                    } label: {
                        Label("一键平滑积压复习", systemImage: "waveform.path.ecg")
                            .font(.system(size: 14, weight: .semibold))
                            .foregroundColor(.white)
                            .frame(maxWidth: .infinity)
                            .frame(height: 42)
                            .background(AppColor.warning)
                            .clipShape(RoundedRectangle(cornerRadius: AppRadius.md, style: .continuous))
                    }
                    .buttonStyle(.plain)

                    if let profile = profileText {
                        Text(profile)
                            .font(.system(size: 11, design: .monospaced))
                            .foregroundColor(AppColor.textSecondary)
                    }
                }
                .appCardStyle()
                .padding(.horizontal, AppSpacing.lg)
            }
            .padding(.vertical, AppSpacing.md)
        }
        .background(AppColor.pageBackground)
        .navigationTitle("FSRS 与智能排期")
        .navigationBarTitleDisplayMode(.inline)
        .overlay {
            if isLoading && settings == nil { LoadingSection() }
        }
        .task {
            await loadAll()
        }
    }

    @MainActor
    private func loadAll() async {
        isLoading = true
        do {
            let s = try await V2ApiService.shared.fsrsSettings(token: appState.token)
            settings = s
            algorithm = s.schedulerAlgorithm ?? "FSRS"
            if let r = s.desiredRetention {
                desiredRetention = r > 1 ? r / 100.0 : r
            }
            if let profile = try? await V2ApiService.shared.smartReviewProfile(token: appState.token),
               let data = try? JSONSerialization.data(withJSONObject: profile, options: .prettyPrinted),
               let text = String(data: data, encoding: .utf8) {
                profileText = text
            }
        } catch {
            message = error.localizedDescription
        }
        isLoading = false
    }

    @MainActor
    private func saveSettings() async {
        do {
            settings = try await V2ApiService.shared.fsrsUpdateSettings(
                schedulerAlgorithm: algorithm,
                desiredRetention: desiredRetention,
                token: appState.token
            )
            message = "记忆算法设置已保存"
        } catch {
            message = error.localizedDescription
        }
    }

    @MainActor
    private func migrateFsrs() async {
        do {
            let res = try await V2ApiService.shared.fsrsMigrate(
                schedulerAlgorithm: "FSRS",
                desiredRetention: desiredRetention,
                token: appState.token
            )
            message = "已迁移 \(res.migratedCount ?? 0) 条学习记录至 FSRS"
            await loadAll()
        } catch {
            message = error.localizedDescription
        }
    }

    @MainActor
    private func calibrateFsrs() async {
        do {
            calibrateResult = try await V2ApiService.shared.fsrsCalibrate(token: appState.token)
        } catch {
            message = error.localizedDescription
        }
    }

    @MainActor
    private func rebalanceQueue() async {
        do {
            _ = try await V2ApiService.shared.smartReviewRebalance(spreadDays: spreadDays, token: appState.token)
            message = "已将积压复习平滑分摊至未来 \(spreadDays) 天"
        } catch {
            message = error.localizedDescription
        }
    }
}
