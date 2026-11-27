package com.card.learn.android.screens.review

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.card.learn.android.models.*
import com.card.learn.android.network.DateUtils
import com.card.learn.android.network.RetrofitClient
import com.card.learn.android.ui.theme.AppColor
import com.card.learn.android.viewmodel.AppViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewScreen(
    appViewModel: AppViewModel,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val api = RetrofitClient.apiService

    var reviewPlans by remember { mutableStateOf<List<ReviewPlanResponse>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var selectedCard by remember { mutableStateOf<ReviewPlanResponse?>(null) }

    suspend fun loadReviewPlan() {
        if (!appViewModel.isLoggedIn) return
        val userId = appViewModel.userInfo?.userId ?: return
        isLoading = true
        try {
            reviewPlans = api.getReviewPlan(userId).data ?: emptyList()
        } catch (_: Exception) {}
        isLoading = false
    }

    LaunchedEffect(Unit) {
        loadReviewPlan()
    }

    // Show review card detail
    if (selectedCard != null) {
        ReviewCardDetailScreen(
            card = selectedCard!!,
            userId = appViewModel.userInfo?.userId,
            onDismiss = {
                selectedCard = null
                // 返回列表时重新拉取复习计划，反映刚提交的复习结果。
                scope.launch { loadReviewPlan() }
            }
        )
        return
    }

    val todayDate = DateUtils.todayDateString()
    val todayCount = reviewPlans.count { it.scheduledDate == todayDate }
    val groupedPlans = reviewPlans.groupBy { it.scheduledDate }

    fun formatDate(dateStr: String): String {
        val today = todayDate
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, 1)
        val tomorrow = SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(cal.time)

        return when (dateStr) {
            today -> "今天"
            tomorrow -> "明天"
            else -> {
                val parts = dateStr.split("-")
                if (parts.size == 3) "${parts[1]}月${parts[2]}日"
                else dateStr
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("复习计划") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.White
                )
            )
        }
    ) { paddingValues ->
        if (isLoading && reviewPlans.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else if (reviewPlans.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(50.dp),
                        tint = AppColor.Success
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        "暂无待复习卡片",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        color = AppColor.TextPrimary
                    )
                    Text(
                        "今日卡片都已复习完毕，继续保持！",
                        fontSize = 14.sp,
                        color = AppColor.TextSecondary
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Overview card
                item {
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp, horizontal = 20.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    "${reviewPlans.size}",
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AppColor.Primary
                                )
                                Text(
                                    "待复习",
                                    fontSize = 12.sp,
                                    color = AppColor.TextSecondary
                                )
                            }
                            VerticalDivider(modifier = Modifier.height(40.dp))
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    "$todayCount",
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AppColor.Warning
                                )
                                Text(
                                    "今日",
                                    fontSize = 12.sp,
                                    color = AppColor.TextSecondary
                                )
                            }
                        }
                    }
                }

                // Grouped by date
                groupedPlans.keys.sorted().forEach { date ->
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = formatDate(date),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = AppColor.TextMedium
                            )
                            Text(
                                text = "${groupedPlans[date]?.size ?: 0}张",
                                fontSize = 12.sp,
                                color = AppColor.TextSecondary
                            )
                        }
                    }

                    items(groupedPlans[date] ?: emptyList()) { plan ->
                        ReviewPlanCard(plan = plan) {
                            selectedCard = plan
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ReviewPlanCard(plan: ReviewPlanResponse, onTap: () -> Unit) {
    val difficultyColor = when (plan.difficultyLevel) {
        1 -> AppColor.Success
        2 -> AppColor.Info
        3 -> AppColor.Warning
        4 -> AppColor.Error
        else -> AppColor.NeutralGray
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onTap),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(50.dp)
                    .background(difficultyColor, RoundedCornerShape(3.dp))
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = plan.frontContent,
                    fontSize = 15.sp,
                    color = AppColor.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    plan.subjectName?.let {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = AppColor.InfoLight
                        ) {
                            Text(
                                text = it,
                                fontSize = 11.sp,
                                color = AppColor.Info,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    plan.studyCount?.let { count ->
                        if (count > 0) {
                            Text(
                                text = "学习${count}次",
                                fontSize = 11.sp,
                                color = AppColor.AccentGreen
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ReviewCardDetailScreen(
    card: ReviewPlanResponse,
    userId: Int?,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val api = RetrofitClient.apiService

    var isFlipped by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var submitted by remember { mutableStateOf(false) }
    var showError by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }

    fun submitReview(status: Int) {
        if (isSubmitting || userId == null) return
        isSubmitting = true
        scope.launch {
            try {
                api.submitSimpleReview(
                    SimpleReviewRequest(
                        cardId = card.cardId,
                        userId = userId,
                        status = status,
                        source = "android"
                    )
                )
                submitted = true
                isSubmitting = false
            } catch (e: Exception) {
                errorMessage = e.message ?: "提交失败"
                showError = true
                isSubmitting = false
            }
        }
    }

    // 不再嵌套 Scaffold，避免双重 padding；用可滚动容器防止长内容遮挡操作按钮。
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text("关闭", color = AppColor.Primary)
                }
                Spacer(modifier = Modifier.weight(1f))
                Text("复习卡片", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = AppColor.TextPrimary)
                Spacer(modifier = Modifier.weight(1f))
                Spacer(modifier = Modifier.width(48.dp))
            }

            if (userId == null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "游客模式：复习记录不会被保存，登录后可同步进度。",
                    fontSize = 13.sp,
                    color = AppColor.Warning
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Front content
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "问题",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = AppColor.TextSecondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = card.frontContent,
                        fontSize = 18.sp,
                        color = AppColor.TextPrimary
                    )
                }
            }

            // Back content (flip)
            if (isFlipped) {
                Spacer(modifier = Modifier.height(16.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = AppColor.InfoLight),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = "答案",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = AppColor.TextSecondary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = card.backContent ?: "暂无答案",
                            fontSize = 16.sp,
                            color = AppColor.TextPrimary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Flip button
            if (!isFlipped) {
                Button(
                    onClick = { isFlipped = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppColor.Primary)
                ) {
                    Text("查看答案", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                }
            }

            // Review buttons
            if (isFlipped && !submitted) {
                Text(
                    text = "掌握程度",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = AppColor.TextSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ReviewStatusButton("不熟", AppColor.Danger, Modifier.weight(1f)) { submitReview(0) }
                    ReviewStatusButton("模糊", AppColor.Orange, Modifier.weight(1f)) { submitReview(1) }
                    ReviewStatusButton("掌握", AppColor.Green, Modifier.weight(1f)) { submitReview(2) }
                }
            }

            // Success
            if (submitted) {
                Spacer(modifier = Modifier.height(16.dp))
                Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(40.dp),
                    tint = AppColor.Success
                )
                Text(
                    "复习记录已保存",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = AppColor.TextPrimary
                )
            }
    }

    if (showError) {
        AlertDialog(
            onDismissRequest = { showError = false },
            title = { Text("提交失败") },
            text = { Text(errorMessage) },
            confirmButton = {
                TextButton(onClick = { showError = false }) { Text("确定") }
            }
        )
    }
}

@Composable
fun ReviewStatusButton(title: String, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color)
    ) {
        Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}
