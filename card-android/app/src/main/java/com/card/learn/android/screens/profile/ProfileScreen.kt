package com.card.learn.android.screens.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import com.card.learn.android.screens.auth.LoginDialog
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.card.learn.android.models.*
import com.card.learn.android.network.RetrofitClient
import com.card.learn.android.ui.theme.AppColor
import com.card.learn.android.viewmodel.AppViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    appViewModel: AppViewModel,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val api = RetrofitClient.apiService

    var showLoginDialog by remember { mutableStateOf(false) }
    var showDeleteAlert by remember { mutableStateOf(false) }
    var deletePassword by remember { mutableStateOf("") }
    var sprintConfig by remember { mutableStateOf<SprintConfig?>(null) }

    LaunchedEffect(Unit) {
        try {
            sprintConfig = api.getSprintConfig().data
        } catch (_: Exception) {}
    }

    if (showLoginDialog) {
        LoginDialog(
            onDismiss = { showLoginDialog = false },
            onLoginSuccess = { user, token ->
                appViewModel.login(user, token)
                showLoginDialog = false
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("我的") },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(bottom = 80.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Sprint card
            sprintConfig?.let { config ->
                if (config.enabled && config.isExpired != true) {
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(AppColor.Primary, AppColor.PrimaryGradientEnd)
                                        )
                                    )
                                    .padding(20.dp)
                            ) {
                                Column {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            config.examName ?: "",
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                        Text(
                                            "考试日期：${config.examDate ?: ""}",
                                            fontSize = 12.sp,
                                            color = Color.White.copy(alpha = 0.7f)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(verticalAlignment = Alignment.Bottom) {
                                        Text(
                                            "${config.daysRemaining ?: 0}",
                                            fontSize = 48.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                        Text(
                                            "天",
                                            fontSize = 14.sp,
                                            color = Color.White.copy(alpha = 0.8f),
                                            modifier = Modifier.padding(start = 8.dp, bottom = 8.dp)
                                        )
                                    }
                                    Text(
                                        "坚持复习，冲刺成功！",
                                        fontSize = 14.sp,
                                        color = Color.White.copy(alpha = 0.9f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // User card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clickable {
                            if (!appViewModel.isLoggedIn) showLoginDialog = true
                        },
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(60.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        if (appViewModel.isLoggedIn) listOf(AppColor.Primary, AppColor.PrimaryGradientEnd)
                                        else listOf(AppColor.Divider, AppColor.Divider)
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (appViewModel.isLoggedIn) {
                                    appViewModel.userInfo?.nickname?.firstOrNull()?.toString() ?: "U"
                                } else "游",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                        Column {
                            Text(
                                text = if (appViewModel.isLoggedIn) appViewModel.userInfo?.nickname ?: "" else "游客模式",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = AppColor.TextPrimary
                            )
                            Text(
                                text = if (appViewModel.isLoggedIn) "已登录" else "点击登录保存学习进度",
                                fontSize = 12.sp,
                                color = AppColor.TextSecondary
                            )
                        }
                    }
                }
            }

            // Settings section
            item {
                SectionHeader("设置")
            }
            item {
                SettingsCard(appViewModel)
            }

            // Knowledge contribution
            item {
                SectionHeader("知识贡献")
            }
            item {
                ContributionSection(isLoggedIn = appViewModel.isLoggedIn) {
                    if (!appViewModel.isLoggedIn) showLoginDialog = true
                }
            }

            // Incentive center
            item {
                SectionHeader("学习激励")
            }
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clickable { /* TODO: Navigate to incentive center */ },
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.EmojiEvents,
                            contentDescription = null,
                            tint = Color(0xFFFFD700),
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            "激励中心",
                            fontSize = 14.sp,
                            color = AppColor.TextPrimary
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        Icon(
                            Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = AppColor.DisabledText
                        )
                    }
                }
            }

            // Feedback section
            item {
                SectionHeader("帮助与反馈")
            }
            item {
                FeedbackSection(isLoggedIn = appViewModel.isLoggedIn) {
                    if (!appViewModel.isLoggedIn) showLoginDialog = true
                }
            }

            // Account management
            if (appViewModel.isLoggedIn) {
                item {
                    SectionHeader("账号管理")
                }
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White)
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { appViewModel.logout() }
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Logout,
                                    contentDescription = null,
                                    tint = AppColor.TextSecondary,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    "退出登录",
                                    fontSize = 15.sp,
                                    color = AppColor.TextPrimary
                                )
                                Spacer(modifier = Modifier.weight(1f))
                                Icon(
                                    Icons.Default.ChevronRight,
                                    contentDescription = null,
                                    tint = AppColor.DisabledText
                                )
                            }

                            HorizontalDivider(modifier = Modifier.padding(horizontal = 14.dp))

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showDeleteAlert = true }
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.PersonRemove,
                                    contentDescription = null,
                                    tint = Color.Red,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    "注销账号",
                                    fontSize = 15.sp,
                                    color = Color.Red
                                )
                                Spacer(modifier = Modifier.weight(1f))
                                Icon(
                                    Icons.Default.ChevronRight,
                                    contentDescription = null,
                                    tint = AppColor.DisabledText
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeleteAlert) {
        AlertDialog(
            onDismissRequest = { showDeleteAlert = false; deletePassword = "" },
            title = { Text("注销账号") },
            text = {
                Column {
                    Text("请输入密码以确认注销，注销后账号将无法恢复")
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = deletePassword,
                        onValueChange = { deletePassword = it },
                        label = { Text("请输入密码") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            try {
                                api.deleteAccount(
                                    body = mapOf("password" to deletePassword),
                                    token = appViewModel.authToken
                                )
                                appViewModel.logout()
                            } catch (_: Exception) {}
                            showDeleteAlert = false
                            deletePassword = ""
                        }
                    }
                ) {
                    Text("确认注销", color = Color.Red)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAlert = false; deletePassword = "" }) {
                    Text("取消")
                }
            }
        )
    }
}

@Composable
fun SectionHeader(title: String) {
    Text(
        text = title,
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        color = AppColor.TextPrimary,
        modifier = Modifier.padding(horizontal = 16.dp)
    )
}

@Composable
fun SettingsCard(appViewModel: AppViewModel) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("学习提醒", fontSize = 14.sp, color = AppColor.TextPrimary)
                Switch(checked = false, onCheckedChange = { /* TODO */ })
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("音效", fontSize = 14.sp, color = AppColor.TextPrimary)
                Switch(checked = false, onCheckedChange = { /* TODO */ })
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("环境", fontSize = 14.sp, color = AppColor.TextSecondary)
                Text(
                    com.card.learn.android.config.EnvConfig.environmentName,
                    fontSize = 12.sp,
                    color = AppColor.TextSecondary
                )
            }
        }
    }
}

@Composable
fun ContributionSection(isLoggedIn: Boolean, onNeedLogin: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNeedLogin() }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("✏️", fontSize = 20.sp)
                Spacer(modifier = Modifier.width(12.dp))
                Text("添加卡片", fontSize = 14.sp, color = AppColor.TextPrimary)
                Spacer(modifier = Modifier.weight(1f))
                Text("贡献知识", fontSize = 12.sp, color = AppColor.AccentGreen)
            }

            if (isLoggedIn) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { /* TODO */ }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("📚", fontSize = 20.sp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("我的卡片", fontSize = 14.sp, color = AppColor.TextPrimary)
                    Spacer(modifier = Modifier.weight(1f))
                    Text("→", fontSize = 14.sp, color = AppColor.Primary)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { /* TODO */ }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Notes, null, tint = AppColor.Primary, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("我的笔记", fontSize = 14.sp, color = AppColor.TextPrimary)
                    Spacer(modifier = Modifier.weight(1f))
                    Text("→", fontSize = 14.sp, color = AppColor.Primary)
                }
            }
        }
    }
}

@Composable
fun FeedbackSection(isLoggedIn: Boolean, onNeedLogin: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNeedLogin() }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("📝", fontSize = 20.sp)
                Spacer(modifier = Modifier.width(12.dp))
                Text("提交反馈", fontSize = 14.sp, color = AppColor.TextPrimary)
                Spacer(modifier = Modifier.weight(1f))
                Text("→", fontSize = 14.sp, color = AppColor.Primary)
            }

            if (isLoggedIn) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { /* TODO */ }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("📋", fontSize = 20.sp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("我的反馈记录", fontSize = 14.sp, color = AppColor.TextPrimary)
                    Spacer(modifier = Modifier.weight(1f))
                    Text("→", fontSize = 14.sp, color = AppColor.Primary)
                }
            }
        }
    }
}
