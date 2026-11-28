import SwiftUI

extension Color {
    init(hex: String) {
        let hex = hex.trimmingCharacters(in: CharacterSet.alphanumerics.inverted)
        var int: UInt64 = 0
        Scanner(string: hex).scanHexInt64(&int)
        let a, r, g, b: UInt64
        switch hex.count {
        case 3:
            (a, r, g, b) = (255, (int >> 8) * 17, (int >> 4 & 0xF) * 17, (int & 0xF) * 17)
        case 6:
            (a, r, g, b) = (255, int >> 16, int >> 8 & 0xFF, int & 0xFF)
        case 8:
            (a, r, g, b) = (int >> 24, int >> 16 & 0xFF, int >> 8 & 0xFF, int & 0xFF)
        default:
            (a, r, g, b) = (1, 1, 1, 0)
        }
        self.init(
            .sRGB,
            red: Double(r) / 255,
            green: Double(g) / 255,
            blue: Double(b) / 255,
            opacity: Double(a) / 255
        )
    }

    /// 浅色/深色模式自适应颜色。使用 UIColor 动态提供者，iOS 13+ 可用，兼容 iOS 16 目标。
    static func dynamic(light: Color, dark: Color) -> Color {
        Color(uiColor: UIColor { traitCollection in
            traitCollection.userInterfaceStyle == .dark ? UIColor(dark) : UIColor(light)
        })
    }
}

enum AppColor {
    // MARK: - 品牌主色（浅/深自适应）

    static let primary = Color.dynamic(light: Color(hex: "4F63F0"), dark: Color(hex: "6B7CFF"))
    static let primaryGradientEnd = Color.dynamic(light: Color(hex: "7456E8"), dark: Color(hex: "8C70FF"))
    static let primarySoft = Color.dynamic(
        light: Color(hex: "EEF1FF"),
        dark: Color(hex: "4F63F0").opacity(0.2)
    )

    // MARK: - 背景 / 分隔（系统语义色，自动适配深浅模式）

    static let pageBackground = Color(uiColor: .systemGroupedBackground)
    static let cardBackground = Color(uiColor: .secondarySystemGroupedBackground)
    static let subtleBackground = Color(uiColor: .tertiarySystemFill)
    static let divider = Color(uiColor: .separator)
    static let border = Color(uiColor: .opaqueSeparator)

    // MARK: - 文字（系统语义色，自动适配深浅模式）

    static let textPrimary = Color(uiColor: .label)
    static let textMedium = Color(uiColor: .secondaryLabel)
    static let textSecondary = Color(uiColor: .tertiaryLabel)
    static let disabledText = Color(uiColor: .quaternaryLabel)

    // MARK: - 语义色（浅/深自适应）

    static let success = Color.dynamic(light: Color(hex: "22A861"), dark: Color(hex: "34C77B"))
    static let warning = Color.dynamic(light: Color(hex: "F59E0B"), dark: Color(hex: "FBBF24"))
    static let error = Color.dynamic(light: Color(hex: "EF4444"), dark: Color(hex: "F87171"))
    static let info = Color.dynamic(light: Color(hex: "3B82F6"), dark: Color(hex: "60A5FA"))

    static let successLight = Color.dynamic(
        light: Color(hex: "22A861").opacity(0.12),
        dark: Color(hex: "34C77B").opacity(0.18)
    )
    static let warningLight = Color.dynamic(
        light: Color(hex: "F59E0B").opacity(0.12),
        dark: Color(hex: "FBBF24").opacity(0.18)
    )
    static let errorLight = Color.dynamic(
        light: Color(hex: "EF4444").opacity(0.12),
        dark: Color(hex: "F87171").opacity(0.18)
    )
    static let infoLight = Color.dynamic(
        light: Color(hex: "3B82F6").opacity(0.12),
        dark: Color(hex: "60A5FA").opacity(0.18)
    )

    // MARK: - 品牌强调色

    static let gold = Color(hex: "F5B400")
    static let accentGreen = Color(hex: "22A861")
    static let accentGreenEnd = Color(hex: "14B8A6")

    // MARK: - 向后兼容别名（保留全部旧符号，映射到新语义，跨文件零破坏）

    static let backgroundLight = subtleBackground
    static let backgroundGray = pageBackground
    static let neutralGray = textSecondary
    static let inactive = textSecondary

    static let danger = error
    static let dangerLight = errorLight
    static let orange = warning
    static let orangeLight = warningLight
    static let amber = warning
    static let amberLight = warningLight
    static let green = success
    static let greenLight = successLight
    static let blueLight = infoLight
}

/// 统一间距刻度。
enum AppSpacing {
    static let xs: CGFloat = 4
    static let sm: CGFloat = 8
    static let md: CGFloat = 12
    static let lg: CGFloat = 16
    static let xl: CGFloat = 20
    static let xxl: CGFloat = 24
}

/// 统一圆角刻度。
enum AppRadius {
    static let sm: CGFloat = 8
    static let md: CGFloat = 12
    static let lg: CGFloat = 16
    static let xl: CGFloat = 20
}

enum AppKey {
    static let token = "token"
    static let userInfo = "userInfo"
    static let stats = "stats"
    static let selectedMajorId = "selected_major_id"
    static let selectedMajorName = "selected_major_name"
    static let notification = "notification"
    static let sound = "sound"
    static let environment = "environment"
    static let reminderEnabled = "reminder_enabled"
    static let reminderHour = "reminder_hour"
    static let reminderMinute = "reminder_minute"
}

enum AppPageSize {
    static let cards = 20
    static let feedback = 10
    static let myCards = 10
    static let comments = 10
}
