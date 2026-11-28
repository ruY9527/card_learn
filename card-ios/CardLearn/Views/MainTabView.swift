import SwiftUI

struct MainTabView: View {
    @EnvironmentObject var appState: AppState
    @State private var selectedTab: Tab = .home
    @State private var showCardFromNotification = false
    @State private var notificationCardId: Int?

    enum Tab: Int {
        case home
        case review
        case stats
        case profile
    }

    var body: some View {
        TabView(selection: $selectedTab) {
            HomeView()
                .tabItem {
                    Label("首页", systemImage: "house.fill")
                }
                .tag(Tab.home)

            ReviewListView()
                .tabItem {
                    Label("复习", systemImage: "clock.arrow.circlepath")
                }
                .tag(Tab.review)

            StatsView()
                .tabItem {
                    Label("统计", systemImage: "chart.bar.fill")
                }
                .tag(Tab.stats)

            ProfileView()
                .tabItem {
                    Label("我的", systemImage: "person.fill")
                }
                .tag(Tab.profile)
        }
        .tint(AppColor.primary)
        .background(AppColor.pageBackground)
        .onChange(of: appState.pendingNavigationCardId) { cardId in
            if let cardId = cardId {
                notificationCardId = cardId
                showCardFromNotification = true
                appState.pendingNavigationCardId = nil
            }
        }
        .sheet(isPresented: $showCardFromNotification) {
            if let cardId = notificationCardId {
                NotificationCardNavigationView(cardId: cardId)
            }
        }
    }
}

/// 通知点击后的卡片导航中间层：真实拉取卡片并进入详情
struct NotificationCardNavigationView: View {
    let cardId: Int
    @EnvironmentObject var appState: AppState
    @Environment(\.dismiss) private var dismiss

    @State private var card: Card?
    @State private var isLoading = true
    @State private var errorMessage: String?

    private let apiService = CardApiService.shared

    var body: some View {
        NavigationStack {
            Group {
                if isLoading {
                    LoadingSection()
                } else if let card = card {
                    CardDetailView(
                        cardList: [card],
                        currentIndex: 0,
                        subjectId: card.subjectId,
                        subjectName: card.subjectName ?? "复习卡片"
                    )
                } else {
                    AppEmptyStateView(
                        icon: "exclamationmark.triangle.fill",
                        iconColor: AppColor.warning,
                        title: errorMessage ?? "卡片加载失败",
                        subtitle: "请稍后重试",
                        actionTitle: "重试"
                    ) {
                        Task { await loadCard() }
                    }
                }
            }
            .background(AppColor.pageBackground)
            .navigationTitle("复习卡片")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .navigationBarLeading) {
                    Button("关闭") { dismiss() }
                }
            }
        }
        .task {
            await loadCard()
        }
    }

    private func loadCard() async {
        isLoading = true
        errorMessage = nil
        // 游客不传 userId=0：未登录时按 nil 处理，避免被当作真实用户查询
        let appUserId = appState.userInfo?.userId
        do {
            let fetched = try await apiService.getCardById(cardId: cardId, appUserId: appUserId)
            await MainActor.run {
                self.card = fetched
                self.isLoading = false
            }
        } catch {
            await MainActor.run {
                self.errorMessage = error.localizedDescription
                self.isLoading = false
            }
        }
    }
}

// MARK: - 兼容保留：历史自定义 TabBar 组件（MainTabView 已改用原生 TabView，
// 但保留符号定义，避免其他文件潜在引用导致编译失败）

struct CustomTabBar: View {
    @Binding var selectedTab: MainTabView.Tab

    var body: some View {
        HStack(spacing: 0) {
            TabBarItem(icon: "house.fill", title: "首页", isSelected: selectedTab == .home) {
                selectedTab = .home
            }
            TabBarItem(icon: "clock.arrow.circlepath", title: "复习", isSelected: selectedTab == .review) {
                selectedTab = .review
            }
            TabBarItem(icon: "chart.bar.fill", title: "统计", isSelected: selectedTab == .stats) {
                selectedTab = .stats
            }
            TabBarItem(icon: "person.fill", title: "我的", isSelected: selectedTab == .profile) {
                selectedTab = .profile
            }
        }
        .frame(height: 60)
        .background(AppColor.cardBackground)
        .cornerRadius(20, corners: [.topLeft, .topRight])
        .shadow(color: Color.black.opacity(0.05), radius: 5, x: 0, y: -2)
    }
}

struct TabBarItem: View {
    let icon: String
    let title: String
    let isSelected: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            VStack(spacing: 6) {
                Image(systemName: icon)
                    .font(.system(size: 24))
                    .foregroundColor(isSelected ? AppColor.primary : AppColor.inactive)

                Text(title)
                    .font(.system(size: 12))
                    .foregroundColor(isSelected ? AppColor.primary : AppColor.inactive)
            }
            .frame(maxWidth: .infinity)
        }
    }
}

// View extension for corner radius —— 兼容符号，勿删
extension View {
    func cornerRadius(_ radius: CGFloat, corners: UIRectCorner) -> some View {
        clipShape(RoundedCorner(radius: radius, corners: corners))
    }
}

struct RoundedCorner: Shape {
    var radius: CGFloat = .infinity
    var corners: UIRectCorner = .allCorners

    func path(in rect: CGRect) -> Path {
        var path = Path()

        let p1 = CGPoint(x: rect.minX, y: rect.minY + radius)
        let p2 = CGPoint(x: rect.minX + radius, y: rect.minY)
        let p3 = CGPoint(x: rect.maxX - radius, y: rect.minY)
        let p4 = CGPoint(x: rect.maxX, y: rect.minY + radius)
        let p5 = CGPoint(x: rect.maxX, y: rect.maxY - radius)
        let p6 = CGPoint(x: rect.maxX - radius, y: rect.maxY)
        let p7 = CGPoint(x: rect.minX + radius, y: rect.maxY)
        let p8 = CGPoint(x: rect.minX, y: rect.maxY - radius)

        if corners.contains(.topLeft) {
            path.move(to: p1)
            path.addArc(tangent1End: CGPoint(x: rect.minX, y: rect.minY), tangent2End: p2, radius: radius)
        } else {
            path.move(to: CGPoint(x: rect.minX, y: rect.minY))
        }

        if corners.contains(.topRight) {
            path.addLine(to: p3)
            path.addArc(tangent1End: CGPoint(x: rect.maxX, y: rect.minY), tangent2End: p4, radius: radius)
        } else {
            path.addLine(to: CGPoint(x: rect.maxX, y: rect.minY))
        }

        if corners.contains(.bottomRight) {
            path.addLine(to: p5)
            path.addArc(tangent1End: CGPoint(x: rect.maxX, y: rect.maxY), tangent2End: p6, radius: radius)
        } else {
            path.addLine(to: CGPoint(x: rect.maxX, y: rect.maxY))
        }

        if corners.contains(.bottomLeft) {
            path.addLine(to: p7)
            path.addArc(tangent1End: CGPoint(x: rect.minX, y: rect.maxY), tangent2End: p8, radius: radius)
        } else {
            path.addLine(to: CGPoint(x: rect.minX, y: rect.maxY))
        }

        path.closeSubpath()

        return path
    }
}
