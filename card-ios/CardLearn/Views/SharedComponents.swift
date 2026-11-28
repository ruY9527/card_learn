import SwiftUI

// MARK: - 原有通用组件（签名保持兼容，视觉升级）

// 加载更多按钮
struct LoadMoreButton: View {
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 6) {
                Image(systemName: "arrow.down.circle")
                Text("加载更多")
            }
            .font(.system(size: 14, weight: .medium))
            .foregroundColor(AppColor.primary)
            .padding(.horizontal, 20)
            .padding(.vertical, 10)
            .background(AppColor.primarySoft)
            .clipShape(Capsule())
        }
        .buttonStyle(.plain)
        .padding(.vertical, 12)
    }
}

// 已加载全部提示
struct AllLoadedText: View {
    let total: Int

    var body: some View {
        HStack(spacing: 6) {
            Image(systemName: "checkmark.seal")
            Text("已加载全部 \(total) 张卡片")
        }
        .font(.system(size: 13))
        .foregroundColor(AppColor.textSecondary)
        .padding(.vertical, 16)
    }
}

// 加载状态
struct LoadingSection: View {
    var body: some View {
        VStack(spacing: 12) {
            ProgressView()
                .progressViewStyle(CircularProgressViewStyle(tint: AppColor.primary))

            Text("加载中...")
                .font(.system(size: 14))
                .foregroundColor(AppColor.textSecondary)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 50)
    }
}

// MARK: - 统一卡片容器

private struct AppCardStyleModifier: ViewModifier {
    let radius: CGFloat
    let padding: CGFloat

    func body(content: Content) -> some View {
        content
            .padding(padding)
            .background(AppColor.cardBackground)
            .clipShape(RoundedRectangle(cornerRadius: radius, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: radius, style: .continuous)
                    .strokeBorder(AppColor.border.opacity(0.5), lineWidth: 0.5)
            )
            .shadow(color: Color.black.opacity(0.04), radius: 8, x: 0, y: 3)
    }
}

extension View {
    func appCardStyle(radius: CGFloat = AppRadius.lg, padding: CGFloat = AppSpacing.lg) -> some View {
        modifier(AppCardStyleModifier(radius: radius, padding: padding))
    }
}

// MARK: - 分组标题

struct AppSectionHeader: View {
    let title: String
    var subtitle: String? = nil
    var trailing: AnyView? = nil

    var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: 8) {
            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.system(size: 17, weight: .semibold))
                    .foregroundColor(AppColor.textPrimary)
                if let subtitle = subtitle {
                    Text(subtitle)
                        .font(.system(size: 12))
                        .foregroundColor(AppColor.textSecondary)
                }
            }
            Spacer(minLength: 4)
            if let trailing = trailing {
                trailing
            }
        }
        .padding(.horizontal, AppSpacing.lg)
    }
}

// MARK: - iOS Inset Grouped 风格菜单行

struct AppMenuRow: View {
    let icon: String
    var iconColor: Color = AppColor.primary
    let title: String
    var subtitle: String? = nil
    var titleColor: Color? = nil
    var trailing: AnyView? = nil
    var showChevron: Bool = true
    let action: () -> Void

    var body: some View {
        HStack(spacing: 12) {
            ZStack {
                RoundedRectangle(cornerRadius: AppRadius.sm, style: .continuous)
                    .fill(iconColor.opacity(0.14))
                Image(systemName: icon)
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundColor(iconColor)
            }
            .frame(width: 32, height: 32)

            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.system(size: 15, weight: .medium))
                    .foregroundColor(titleColor ?? AppColor.textPrimary)
                if let subtitle = subtitle {
                    Text(subtitle)
                        .font(.system(size: 12))
                        .foregroundColor(AppColor.textSecondary)
                }
            }

            Spacer(minLength: 4)

            if let trailing = trailing {
                trailing
            }
            if showChevron {
                Image(systemName: "chevron.right")
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundColor(AppColor.disabledText)
            }
        }
        .padding(.vertical, 13)
        .padding(.horizontal, 14)
        .contentShape(Rectangle())
        .onTapGesture(perform: action)
    }
}

// MARK: - 科目视觉主题

enum SubjectVisualTheme {
    static func theme(for subjectName: String) -> (icon: String, color: Color) {
        if subjectName.contains("数据结构") {
            return ("point.3.connected.trianglepath.dotted", Color(hex: "4F63F0"))
        }
        if subjectName.contains("组成原理") || subjectName.contains("体系结构") {
            return ("cpu.fill", Color(hex: "7C3AED"))
        }
        if subjectName.contains("操作系统") {
            return ("gearshape.2.fill", Color(hex: "0EA5E9"))
        }
        if subjectName.contains("网络") {
            return ("network", Color(hex: "10B981"))
        }
        if subjectName.contains("政治") || subjectName.contains("马原") || subjectName.contains("毛中特") {
            return ("flag.fill", Color(hex: "EF4444"))
        }
        if subjectName.contains("英语") {
            return ("textformat.abc", Color(hex: "F59E0B"))
        }
        if subjectName.contains("数学") || subjectName.contains("高数")
            || subjectName.contains("线代") || subjectName.contains("概率") {
            return ("function", Color(hex: "EC4899"))
        }

        let palette: [Color] = [
            Color(hex: "4F63F0"), Color(hex: "7C3AED"), Color(hex: "0EA5E9"),
            Color(hex: "10B981"), Color(hex: "F59E0B"), Color(hex: "EC4899")
        ]
        let seed = subjectName.unicodeScalars.reduce(0) { $0 + Int($1.value) }
        return ("book.closed.fill", palette[abs(seed) % palette.count])
    }
}

// MARK: - 统一进度条

struct AppProgressBar: View {
    let progress: Double
    var height: CGFloat = 6
    var foregroundColor: Color = AppColor.primary
    var trackColor: Color = AppColor.subtleBackground

    private var clamped: Double {
        min(max(progress, 0), 1)
    }

    var body: some View {
        GeometryReader { geometry in
            Capsule()
                .fill(trackColor)
                .overlay(alignment: .leading) {
                    Capsule()
                        .fill(foregroundColor)
                        .frame(width: max(0, geometry.size.width * CGFloat(clamped)))
                }
        }
        .frame(height: height)
        .animation(.easeInOut(duration: 0.25), value: progress)
    }
}

// MARK: - 统一空状态

struct AppEmptyStateView: View {
    let icon: String
    var iconColor: Color = AppColor.primary
    let title: String
    var subtitle: String? = nil
    var actionTitle: String? = nil
    var action: (() -> Void)? = nil

    var body: some View {
        VStack(spacing: 14) {
            ZStack {
                Circle()
                    .fill(iconColor.opacity(0.12))
                Image(systemName: icon)
                    .font(.system(size: 28, weight: .semibold))
                    .foregroundColor(iconColor)
            }
            .frame(width: 64, height: 64)

            VStack(spacing: 6) {
                Text(title)
                    .font(.system(size: 16, weight: .semibold))
                    .foregroundColor(AppColor.textPrimary)
                if let subtitle = subtitle {
                    Text(subtitle)
                        .font(.system(size: 13))
                        .foregroundColor(AppColor.textSecondary)
                        .multilineTextAlignment(.center)
                }
            }

            if let actionTitle = actionTitle, let action = action {
                Button(action: action) {
                    Text(actionTitle)
                        .font(.system(size: 14, weight: .semibold))
                        .foregroundColor(.white)
                        .padding(.horizontal, 22)
                        .padding(.vertical, 10)
                        .background(AppColor.primary)
                        .clipShape(Capsule())
                }
                .buttonStyle(.plain)
            }
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 48)
        .padding(.horizontal, 32)
    }
}

// MARK: - 统一 3D 翻转卡片

struct UnifiedFlashcardView: View {
    let frontContent: String
    let backContent: String
    var tags: [String] = []
    var starCount: Int = 3
    @Binding var isFlipped: Bool
    var onComment: (() -> Void)? = nil
    var onReport: (() -> Void)? = nil
    var onFlip: (() -> Void)? = nil

    @State private var dragOffset: CGFloat = 0

    private func flip() {
        withAnimation(.spring(response: 0.42, dampingFraction: 0.78)) {
            isFlipped.toggle()
        }
        onFlip?()
    }

    var body: some View {
        ZStack(alignment: .top) {
            // 正面
            cardFace(isBack: false)
                .opacity(isFlipped ? 0 : 1)
                .rotation3DEffect(
                    .degrees(isFlipped ? 180 : 0),
                    axis: (x: 0, y: 1, z: 0),
                    perspective: 0.5
                )

            // 背面
            cardFace(isBack: true)
                .opacity(isFlipped ? 1 : 0)
                .rotation3DEffect(
                    .degrees(isFlipped ? 0 : -180),
                    axis: (x: 0, y: 1, z: 0),
                    perspective: 0.5
                )
        }
        .frame(minHeight: 340, maxHeight: .infinity)
        .rotationEffect(.degrees(Double(dragOffset / 28)))
        .gesture(
            DragGesture(minimumDistance: 24, coordinateSpace: .local)
                .onChanged { value in
                    if abs(value.translation.width) > abs(value.translation.height) * 1.4 {
                        dragOffset = value.translation.width
                    }
                }
                .onEnded { _ in
                    withAnimation(.spring(response: 0.3, dampingFraction: 0.7)) {
                        dragOffset = 0
                    }
                }
        )
        .onTapGesture(perform: flip)
    }

    @ViewBuilder
    private func cardFace(isBack: Bool) -> some View {
        VStack(spacing: 0) {
            Rectangle()
                .fill(isBack ? AppColor.success : AppColor.primary)
                .frame(height: 4)

            VStack(spacing: 12) {
                // 顶栏：徽章 + 星级
                HStack {
                    HStack(spacing: 5) {
                        Image(systemName: isBack ? "lightbulb.fill" : "questionmark.circle.fill")
                        Text(isBack ? "参考答案" : "问题")
                    }
                    .font(.system(size: 12, weight: .semibold))
                    .foregroundColor(isBack ? AppColor.success : AppColor.primary)
                    .padding(.horizontal, 10)
                    .padding(.vertical, 5)
                    .background((isBack ? AppColor.success : AppColor.primary).opacity(0.12))
                    .clipShape(Capsule())

                    Spacer()

                    HStack(spacing: 2) {
                        ForEach(0..<5, id: \.self) { index in
                            Image(systemName: "star.fill")
                                .font(.system(size: 11))
                                .foregroundColor(index < starCount ? AppColor.gold : AppColor.divider)
                        }
                    }
                }

                // 内容区
                ScrollView {
                    MarkdownText(isBack ? backContent : frontContent, fontSize: 16.5)
                        .padding(.horizontal, AppSpacing.lg)
                        .padding(.vertical, AppSpacing.sm)
                        .frame(maxWidth: .infinity, alignment: .leading)
                }
                .frame(maxHeight: .infinity)

                // 底栏
                if isBack {
                    HStack {
                        Button(action: flip) {
                            HStack(spacing: 5) {
                                Image(systemName: "arrow.uturn.left")
                                Text("翻转回问题")
                            }
                            .font(.system(size: 12, weight: .medium))
                            .foregroundColor(AppColor.textSecondary)
                        }
                        .buttonStyle(.plain)

                        Spacer()

                        if let onComment = onComment {
                            Button(action: onComment) {
                                HStack(spacing: 5) {
                                    Image(systemName: "bubble.left")
                                    Text("评论")
                                }
                                .font(.system(size: 12, weight: .medium))
                                .foregroundColor(AppColor.primary)
                                .padding(.horizontal, 10)
                                .padding(.vertical, 6)
                                .background(AppColor.subtleBackground)
                                .clipShape(Capsule())
                            }
                            .buttonStyle(.plain)
                        }
                        if let onReport = onReport {
                            Button(action: onReport) {
                                Image(systemName: "exclamationmark.bubble")
                                    .font(.system(size: 14))
                                    .foregroundColor(AppColor.textSecondary)
                                    .padding(.horizontal, 8)
                                    .padding(.vertical, 6)
                                    .background(AppColor.subtleBackground)
                                    .clipShape(Capsule())
                            }
                            .buttonStyle(.plain)
                        }
                    }
                    .padding(.horizontal, AppSpacing.lg)
                    .padding(.bottom, AppSpacing.md)
                } else {
                    HStack(spacing: 6) {
                        Image(systemName: "hand.tap")
                        Text("点击翻转查看答案")
                    }
                    .font(.system(size: 12))
                    .foregroundColor(AppColor.textSecondary)
                    .padding(.bottom, AppSpacing.md)
                }

                // 标签行
                if !tags.isEmpty && !isBack {
                   ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 6) {
                            ForEach(tags, id: \.self) { tag in
                                Text(tag)
                                    .font(.system(size: 11))
                                    .foregroundColor(AppColor.textSecondary)
                                    .padding(.horizontal, 9)
                                    .padding(.vertical, 4)
                                    .background(AppColor.subtleBackground)
                                    .clipShape(Capsule())
                            }
                        }
                        .padding(.horizontal, AppSpacing.lg)
                    }
                    .padding(.bottom, AppSpacing.sm)
                }
            }
        }
        .background(AppColor.cardBackground)
        .clipShape(RoundedRectangle(cornerRadius: AppRadius.xl, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: AppRadius.xl, style: .continuous)
                .strokeBorder(AppColor.border.opacity(0.5), lineWidth: 0.5)
        )
        .shadow(color: Color.black.opacity(0.08), radius: 16, x: 0, y: 8)
    }
}

// MARK: - 掌握度操作栏

struct MasteryRatingBar: View {
    let isFlipped: Bool
    let onShowAnswer: () -> Void
    let onRate: (Int) -> Void

    private struct RatingOption {
        let status: Int
        let title: String
        let icon: String
        let color: Color
        let background: Color
    }

    private let options: [RatingOption] = [
        RatingOption(status: 0, title: "不熟", icon: "xmark.circle.fill",
                     color: AppColor.error, background: AppColor.errorLight),
        RatingOption(status: 1, title: "模糊", icon: "exclamationmark.circle.fill",
                     color: AppColor.warning, background: AppColor.warningLight),
        RatingOption(status: 2, title: "掌握", icon: "checkmark.circle.fill",
                     color: AppColor.success, background: AppColor.successLight)
    ]

    var body: some View {
        VStack(spacing: AppSpacing.md) {
            if !isFlipped {
                Button(action: onShowAnswer) {
                    HStack(spacing: 8) {
                        Image(systemName: "eye.fill")
                        Text("查看答案")
                    }
                    .font(.system(size: 16, weight: .semibold))
                    .foregroundColor(.white)
                    .frame(maxWidth: .infinity)
                    .frame(height: 50)
                    .background(
                        LinearGradient(
                            colors: [AppColor.primary, AppColor.primaryGradientEnd],
                            startPoint: .leading,
                            endPoint: .trailing
                        )
                    )
                    .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                    .shadow(color: AppColor.primary.opacity(0.25), radius: 10, x: 0, y: 5)
                }
                .buttonStyle(.plain)
            } else {
                HStack(spacing: 10) {
                    ForEach(options, id: \.status) { option in
                        Button {
                            UIImpactFeedbackGenerator(style: .medium).impactOccurred()
                            onRate(option.status)
                        } label: {
                            VStack(spacing: 5) {
                                Image(systemName: option.icon)
                                    .font(.system(size: 20, weight: .semibold))
                                Text(option.title)
                                    .font(.system(size: 13, weight: .bold))
                            }
                            .foregroundColor(option.color)
                            .frame(maxWidth: .infinity)
                            .frame(height: 68)
                            .background(option.background)
                            .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                            .overlay(
                                RoundedRectangle(cornerRadius: 14, style: .continuous)
                                    .strokeBorder(option.color.opacity(0.35), lineWidth: 1)
                            )
                        }
                        .buttonStyle(.plain)
                    }
                }
                .transition(.move(edge: .bottom).combined(with: .opacity))
            }
        }
        .animation(.easeInOut(duration: 0.22), value: isFlipped)
    }
}
