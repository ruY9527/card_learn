import SwiftUI
import AVFoundation

/// v2.2 语音听背随身听：拉取待复习播放队列 / 本地 TTS 朗读正反面 / 倍速切换
struct AudioPlaylistView: View {
    @EnvironmentObject var appState: AppState
    @State private var playlist: [V2AudioPlaylistItemVO] = []
    @State private var currentIndex = 0
    @State private var isPlaying = false
    @State private var showBack = false
    @State private var speechRate: Float = 0.5
    @State private var isLoading = false
    @State private var errorMessage: String?

    private let synthesizer = AVSpeechSynthesizer()

    var body: some View {
        ScrollView {
            VStack(spacing: AppSpacing.md) {
                if let error = errorMessage {
                    Text(error)
                        .font(.system(size: 13))
                        .foregroundColor(AppColor.error)
                        .padding(.horizontal, AppSpacing.lg)
                }

                if isLoading && playlist.isEmpty {
                    LoadingSection()
                } else if playlist.isEmpty {
                    AppEmptyStateView(
                        icon: "headphones",
                        title: "播放队列为空",
                        subtitle: "当前没有可朗读的待复习卡片"
                    )
                } else {
                    let current = playlist[min(currentIndex, playlist.count - 1)]

                    // 播放器主卡片
                    VStack(spacing: 14) {
                        Text("第 \(currentIndex + 1) / \(playlist.count) 首")
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundColor(AppColor.primary)

                        Text((current.frontSpeech ?? "").replacingOccurrences(of: "\\n", with: "\n"))
                            .font(.system(size: 17, weight: .semibold))
                            .foregroundColor(AppColor.textPrimary)
                            .multilineTextAlignment(.center)

                        if showBack {
                            Divider()
                            Text((current.backSpeech ?? "").replacingOccurrences(of: "\\n", with: "\n"))
                                .font(.system(size: 14))
                                .foregroundColor(AppColor.textMedium)
                                .multilineTextAlignment(.center)
                        }

                        Button(showBack ? "隐藏答案" : "显示答案") {
                            showBack.toggle()
                        }
                        .font(.system(size: 12, weight: .medium))
                        .foregroundColor(AppColor.primary)

                        // 倍速滑杆
                        HStack {
                            Text("语速").font(.system(size: 12)).foregroundColor(AppColor.textSecondary)
                            Slider(value: $speechRate, in: 0.35...0.65, step: 0.05)
                            Text(String(format: "%.1fx", speechRate * 2)).font(.system(size: 12, design: .monospaced))
                        }

                        HStack(spacing: 24) {
                            Button {
                                prevTrack()
                            } label: {
                                Image(systemName: "backward.fill").font(.system(size: 24))
                            }
                            .disabled(currentIndex == 0)

                            Button {
                                togglePlay(current)
                            } label: {
                                Image(systemName: isPlaying ? "stop.circle.fill" : "play.circle.fill")
                                    .font(.system(size: 52))
                                    .foregroundColor(AppColor.primary)
                            }

                            Button {
                                nextTrack()
                            } label: {
                                Image(systemName: "forward.fill").font(.system(size: 24))
                            }
                            .disabled(currentIndex + 1 >= playlist.count)
                        }
                    }
                    .appCardStyle()
                    .padding(.horizontal, AppSpacing.lg)

                    // 队列列表
                    AppSectionHeader(title: "播放队列", subtitle: "\(playlist.count) 张")
                    LazyVStack(spacing: 8) {
                        ForEach(Array(playlist.enumerated()), id: \.offset) { idx, item in
                            Button {
                                stopSpeaking()
                                currentIndex = idx
                                showBack = false
                                speak(item)
                            } label: {
                                HStack {
                                    Text("\(idx + 1).")
                                        .font(.system(size: 12, weight: .bold))
                                        .foregroundColor(idx == currentIndex ? AppColor.primary : AppColor.textSecondary)
                                        .frame(width: 24)
                                    Text((item.frontSpeech ?? "").replacingOccurrences(of: "\\n", with: "\n"))
                                        .font(.system(size: 13))
                                        .foregroundColor(AppColor.textPrimary)
                                        .lineLimit(1)
                                    Spacer()
                                    if idx == currentIndex && isPlaying {
                                        Image(systemName: "waveform")
                                            .foregroundColor(AppColor.primary)
                                    }
                                }
                                .appCardStyle(radius: AppRadius.md, padding: AppSpacing.md)
                            }
                            .buttonStyle(.plain)
                        }
                    }
                    .padding(.horizontal, AppSpacing.lg)
                }
            }
            .padding(.vertical, AppSpacing.md)
        }
        .background(AppColor.pageBackground)
        .navigationTitle("语音听背")
        .navigationBarTitleDisplayMode(.inline)
        .onDisappear {
            stopSpeaking()
        }
        .task {
            await loadPlaylist()
        }
    }

    private func togglePlay(_ item: V2AudioPlaylistItemVO) {
        if isPlaying {
            stopSpeaking()
        } else {
            speak(item)
        }
    }

    private func speak(_ item: V2AudioPlaylistItemVO) {
        stopSpeaking()
        let text = "问题：\(item.frontSpeech ?? "")。答案：\(item.backSpeech ?? "")"
        let utterance = AVSpeechUtterance(string: text)
        utterance.voice = AVSpeechSynthesisVoice(language: "zh-CN")
        utterance.rate = speechRate
        synthesizer.speak(utterance)
        isPlaying = true
    }

    private func stopSpeaking() {
        if synthesizer.isSpeaking {
            synthesizer.stopSpeaking(at: .immediate)
        }
        isPlaying = false
    }

    private func prevTrack() {
        guard currentIndex > 0 else { return }
        currentIndex -= 1
        showBack = false
        speak(playlist[currentIndex])
    }

    private func nextTrack() {
        guard currentIndex + 1 < playlist.count else { return }
        currentIndex += 1
        showBack = false
        speak(playlist[currentIndex])
    }

    @MainActor
    private func loadPlaylist() async {
        isLoading = true
        errorMessage = nil
        do {
            playlist = try await V2ApiService.shared.audioPlaylist(limit: 30, token: appState.token)
        } catch {
            errorMessage = error.localizedDescription
        }
        isLoading = false
    }
}
