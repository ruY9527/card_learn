package com.card.learn.android.screens.roadmap

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.card.learn.android.network.RetrofitClient
import com.card.learn.android.network.V2RoadmapDetailVO
import com.card.learn.android.network.V2RoadmapTodayVO
import com.card.learn.android.ui.theme.AppColor
import com.card.learn.android.viewmodel.AppViewModel
import kotlinx.coroutines.launch

/**
 * v2.7 自适应备考路线图：今日任务 / 周里程碑 / 一键动态重排
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoadmapScreen(
    appViewModel: AppViewModel,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val api = RetrofitClient.v2ApiService
    val token = appViewModel.authToken

    var today by remember { mutableStateOf<V2RoadmapTodayVO?>(null) }
    var active by remember { mutableStateOf<V2RoadmapDetailVO?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var isReplanning by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    suspend fun loadAll() {
        isLoading = true
        try {
            today = api.roadmapToday(token).data
            active = api.roadmapActive(token).data
        } catch (e: Exception) {
            message = e.message
        }
        isLoading = false
    }

    LaunchedEffect(Unit) { loadAll() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("备考路线图") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(AppColor.BackgroundLight),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            message?.let { msg ->
                item {
                    Text(text = msg, fontSize = 13.sp, color = AppColor.Error)
                }
            }

            item {
                Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("今日备考清单", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = AppColor.TextPrimary)
                            Spacer(modifier = Modifier.weight(1f))
                            today?.daysToExam?.let { days ->
                                if (days > 0) {
                                    Text("距考试 $days 天", fontSize = 12.sp, color = AppColor.Primary)
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RoadmapMetric("待新学", today?.dailyNewTarget ?: 0, Modifier.weight(1f))
                            RoadmapMetric("到期复习", today?.todayDueReviewCount ?: 0, Modifier.weight(1f))
                            RoadmapMetric("当前周", today?.currentWeekIndex ?: 0, Modifier.weight(1f))
                        }
                        today?.roadmapTitle?.takeIf { it.isNotEmpty() }?.let {
                            Text(it, fontSize = 13.sp, color = AppColor.TextSecondary)
                        }
                        today?.paceStatus?.takeIf { it.isNotEmpty() }?.let {
                            Text("推进状态：$it", fontSize = 12.sp, color = AppColor.TextMedium)
                        }
                        Button(
                            onClick = {
                                scope.launch {
                                    isReplanning = true
                                    try {
                                        active = api.roadmapReplan(null, token).data
                                        today = api.roadmapToday(token).data
                                    } catch (e: Exception) {
                                        message = e.message
                                    }
                                    isReplanning = false
                                }
                            },
                            enabled = !isReplanning,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = AppColor.Primary)
                        ) {
                            Text(if (isReplanning) "重排中..." else "一键动态重排")
                        }
                    }
                }
            }

            today?.newCards?.takeIf { it.isNotEmpty() }?.let { newCards ->
                item {
                    Text("今日新学（${newCards.size} 张）", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = AppColor.TextPrimary)
                }
                items(newCards, key = { it.cardId }) { item ->
                    Card(shape = RoundedCornerShape(10.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(item.subjectName ?: "科目", fontSize = 11.sp, color = AppColor.Primary)
                            Text(item.frontContent ?: "", fontSize = 14.sp, color = AppColor.TextPrimary, maxLines = 2)
                        }
                    }
                }
            }

            item {
                Text("周里程碑", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = AppColor.TextPrimary)
            }
            val milestones = active?.milestones.orEmpty()
            if (milestones.isEmpty() && !isLoading) {
                item {
                    Text("尚未生成备考路线图，点击上方一键动态重排", fontSize = 13.sp, color = AppColor.TextSecondary)
                }
            }
            items(milestones, key = { it.milestoneId ?: it.weekIndex ?: 0 }) { item ->
                Card(shape = RoundedCornerShape(10.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row {
                            Text("第 ${item.weekIndex ?: 0} 周 · ${item.chapterName ?: item.subjectName ?: "复习任务"}",
                                fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = AppColor.TextPrimary)
                            Spacer(modifier = Modifier.weight(1f))
                            Text(item.status ?: "", fontSize = 11.sp, color = AppColor.TextSecondary)
                        }
                        val target = item.targetCards ?: 0
                        val progress = if (target > 0) (item.completedCards ?: 0).toFloat() / target else 0f
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth(),
                            color = AppColor.Primary,
                            trackColor = AppColor.PrimarySoft
                        )
                        Text("已完成 ${item.completedCards ?: 0} / $target 张", fontSize = 11.sp, color = AppColor.TextSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun RoadmapMetric(title: String, value: Int, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(AppColor.BackgroundLight, RoundedCornerShape(8.dp))
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("$value", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = AppColor.Primary)
        Text(title, fontSize = 11.sp, color = AppColor.TextSecondary)
    }
}
