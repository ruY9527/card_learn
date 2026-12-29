package com.card.learn.android.screens.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.card.learn.android.models.*
import com.card.learn.android.network.RetrofitClient
import com.card.learn.android.network.V3WeakTagVO
import com.card.learn.android.ui.theme.AppColor
import com.card.learn.android.viewmodel.AppViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
    appViewModel: AppViewModel,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val api = RetrofitClient.apiService
    val v2Api = RetrofitClient.v2ApiService

    var stats by remember { mutableStateOf<LearningStatsResponse?>(null) }
    var subjectProgress by remember { mutableStateOf<List<SubjectProgressResponse>>(emptyList()) }
    var weakTags by remember { mutableStateOf<List<V3WeakTagVO>>(emptyList()) }
    var stageNames by remember { mutableStateOf<List<String>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var selectedMajorId by remember { mutableStateOf<Int?>(null) }

    suspend fun loadData() {
        if (!appViewModel.isLoggedIn) return
        val userId = appViewModel.userInfo?.userId ?: return
        isLoading = true
        try {
            stats = api.getLearningStats(userId).data
            subjectProgress = api.getSubjectProgress(userId).data ?: emptyList()
            weakTags = try {
                v2Api.weakTags(limit = 8, token = appViewModel.authToken).data ?: emptyList()
            } catch (_: Exception) { emptyList() }
            stageNames = try {
                v2Api.learningStages().data.orEmpty().mapNotNull { it["stageName"] as? String }
            } catch (_: Exception) { emptyList() }
        } catch (_: Exception) {}
        isLoading = false
    }

    LaunchedEffect(Unit) {
        loadData()
    }

    val majors = subjectProgress
        .filter { it.majorId != null }
        .groupBy { it.majorId }
        .map { (id, subjects) ->
            id!! to (subjects.first().majorName ?: "未知专业")
        }

    val filteredSubjects = if (selectedMajorId != null) {
        subjectProgress.filter { it.majorId == selectedMajorId }
    } else {
        subjectProgress
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("学习统计") },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        }
    ) { paddingValues ->
        if (isLoading && stats == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(
                modifier = modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Streak card
                item {
                    Card(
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
                                Text(
                                    "学习连续记录",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    StreakItem(
                                        value = stats?.currentStreak ?: 0,
                                        label = "当前连续",
                                        icon = Icons.Default.LocalFireDepartment,
                                        color = Color.White
                                    )
                                    VerticalDivider(modifier = Modifier.height(40.dp), color = Color.White.copy(alpha = 0.3f))
                                    StreakItem(
                                        value = stats?.longestStreak ?: 0,
                                        label = "最长连续",
                                        icon = Icons.Default.EmojiEvents,
                                        color = Color.White
                                    )
                                    VerticalDivider(modifier = Modifier.height(40.dp), color = Color.White.copy(alpha = 0.3f))
                                    StreakItem(
                                        value = stats?.totalStudyDays ?: 0,
                                        label = "累计天数",
                                        icon = Icons.Default.CalendarMonth,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                // Today card
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        TodayItem(
                            count = stats?.learnedToday ?: 0,
                            label = "今日学习",
                            color = AppColor.Info,
                            modifier = Modifier.weight(1f)
                        )
                        TodayItem(
                            count = stats?.masteredToday ?: 0,
                            label = "今日掌握",
                            color = AppColor.Success,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Report entry
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                // v5.5: 给出明确交互提示，避免点击无反馈
                                .clickable {
                                    android.widget.Toast.makeText(
                                        context,
                                        "完整学习报告请前往 Web 端或小程序查看",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                }
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Description,
                                contentDescription = null,
                                tint = AppColor.Primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "学习报告",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AppColor.TextPrimary
                                )
                                Text(
                                    "查看周报和月报，了解学习趋势",
                                    fontSize = 12.sp,
                                    color = AppColor.TextSecondary
                                )
                            }
                            Icon(
                                Icons.Default.ChevronRight,
                                contentDescription = null,
                                tint = Color.Gray
                            )
                        }
                    }
                }

                // Subject progress
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "科目进度",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AppColor.TextPrimary
                        )

                        // Major filter
                        var expanded by remember { mutableStateOf(false) }
                        ExposedDropdownMenuBox(
                            expanded = expanded,
                            onExpandedChange = { expanded = it }
                        ) {
                            Surface(
                                modifier = Modifier.menuAnchor(),
                                shape = RoundedCornerShape(8.dp),
                                color = AppColor.Primary.copy(alpha = 0.1f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (selectedMajorId != null) {
                                            majors.find { it.first == selectedMajorId }?.second ?: "全部专业"
                                        } else "全部专业",
                                        fontSize = 13.sp,
                                        color = AppColor.Primary
                                    )
                                    Icon(
                                        Icons.Default.ArrowDropDown,
                                        contentDescription = null,
                                        tint = AppColor.Primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            ExposedDropdownMenu(
                                expanded = expanded,
                                onDismissRequest = { expanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("全部专业") },
                                    onClick = { selectedMajorId = null; expanded = false }
                                )
                                majors.forEach { (id, name) ->
                                    DropdownMenuItem(
                                        text = { Text(name) },
                                        onClick = { selectedMajorId = id; expanded = false }
                                    )
                                }
                            }
                        }
                    }
                }

                if (stageNames.isNotEmpty()) {
                    item {
                        Text(
                            "支持学段：" + stageNames.joinToString(" · "),
                            fontSize = 12.sp,
                            color = AppColor.TextSecondary
                        )
                    }
                }

                if (weakTags.isNotEmpty()) {
                    item {
                        Text(
                            "薄弱标签榜",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AppColor.TextPrimary
                        )
                    }
                    items(weakTags) { tag ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(tag.tagName ?: "未命名标签", fontSize = 14.sp, color = AppColor.TextPrimary)
                                Text(
                                    "薄弱 ${tag.weakCards ?: 0}/${tag.totalCards ?: 0} · ${String.format("%.0f%%", tag.masteryRatePercent ?: 0.0)}",
                                    fontSize = 12.sp,
                                    color = AppColor.TextSecondary
                                )
                            }
                        }
                    }
                }

                if (filteredSubjects.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("暂无学习数据", fontSize = 14.sp, color = AppColor.TextSecondary)
                        }
                    }
                } else {
                    items(filteredSubjects) { subject ->
                        SubjectProgressCard(subject = subject)
                    }
                }
            }
        }
    }
}

@Composable
fun StreakItem(value: Int, label: String, icon: ImageVector, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "$value",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = color
        )
        Text(
            text = label,
            fontSize = 11.sp,
            color = color.copy(alpha = 0.8f)
        )
    }
}

@Composable
fun TodayItem(count: Int, label: String, color: Color, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                Icons.Default.MenuBook,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(20.dp)
            )
            Column {
                Text(
                    text = "$count",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = AppColor.TextPrimary
                )
                Text(
                    text = label,
                    fontSize = 12.sp,
                    color = AppColor.TextSecondary
                )
            }
        }
    }
}

@Composable
fun SubjectProgressCard(subject: SubjectProgressResponse) {
    val masteryColor = when {
        subject.masteryRate >= 80 -> AppColor.Success
        subject.masteryRate >= 50 -> AppColor.Info
        subject.masteryRate >= 20 -> AppColor.Warning
        else -> AppColor.Error
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = subject.subjectName,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = AppColor.TextPrimary
                )
                Text(
                    text = String.format("%.1f%%", subject.masteryRate),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = masteryColor
                )
            }

            LinearProgressIndicator(
                progress = { (subject.masteryRate / 100).toFloat() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp),
                color = masteryColor,
                trackColor = AppColor.BackgroundLight
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "已学 ${subject.learnedCount}/${subject.totalCards}",
                    fontSize = 12.sp,
                    color = AppColor.TextSecondary
                )
                Text(
                    "掌握 ${subject.masteredCount}",
                    fontSize = 12.sp,
                    color = AppColor.TextSecondary
                )
            }
        }
    }
}
