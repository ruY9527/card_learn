package com.card.learn.android.screens

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import com.card.learn.android.screens.home.HomeScreen
import com.card.learn.android.screens.profile.ProfileScreen
import com.card.learn.android.screens.review.ReviewScreen
import com.card.learn.android.screens.stats.StatsScreen
import com.card.learn.android.viewmodel.AppViewModel

enum class BottomNavItem(val route: String, val title: String, val icon: ImageVector) {
    Home("home", "首页", Icons.Default.Home),
    Review("review", "复习", Icons.Default.Refresh),
    Stats("stats", "统计", Icons.Default.BarChart),
    Profile("profile", "我的", Icons.Default.Person)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(appViewModel: AppViewModel = viewModel()) {
    var selectedTab by remember { mutableStateOf(BottomNavItem.Home) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                BottomNavItem.entries.forEach { item ->
                    NavigationBarItem(
                        icon = { Icon(item.icon, contentDescription = item.title) },
                        label = { Text(item.title) },
                        selected = selectedTab == item,
                        onClick = { selectedTab = item }
                    )
                }
            }
        }
    ) { paddingValues ->
        when (selectedTab) {
            BottomNavItem.Home -> HomeScreen(
                appViewModel = appViewModel,
                modifier = Modifier.padding(paddingValues)
            )
            BottomNavItem.Review -> ReviewScreen(
                appViewModel = appViewModel,
                modifier = Modifier.padding(paddingValues)
            )
            BottomNavItem.Stats -> StatsScreen(
                appViewModel = appViewModel,
                modifier = Modifier.padding(paddingValues)
            )
            BottomNavItem.Profile -> ProfileScreen(
                appViewModel = appViewModel,
                modifier = Modifier.padding(paddingValues)
            )
        }
    }
}
