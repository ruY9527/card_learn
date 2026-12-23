package com.card.learn.android.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.card.learn.android.models.*
import com.card.learn.android.network.RetrofitClient
import com.card.learn.android.screens.exam.ExamScreen
import com.card.learn.android.screens.plaza.PlazaScreen
import com.card.learn.android.screens.roadmap.RoadmapScreen
import com.card.learn.android.ui.theme.AppColor
import com.card.learn.android.viewmodel.AppViewModel
import kotlinx.coroutines.launch
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    appViewModel: AppViewModel,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val api = RetrofitClient.apiService

    var majorList by remember { mutableStateOf<List<Major>>(emptyList()) }
    var subjectList by remember { mutableStateOf<List<Subject>>(emptyList()) }
    var recommendCards by remember { mutableStateOf<List<Card>>(emptyList()) }
    var sprintConfig by remember { mutableStateOf<SprintConfig?>(null) }
    var countdownDays by remember { mutableIntStateOf(0) }
    var countdownText by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var isLoadingSubjects by remember { mutableStateOf(false) }
    var initialized by remember { mutableStateOf(false) }
    var expandedMenu by remember { mutableStateOf(false) }

    // Navigation states
    var navigateToStudy by remember { mutableStateOf(false) }
    var selectedSubject by remember { mutableStateOf<Subject?>(null) }
    var navigateToCardDetail by remember { mutableStateOf(false) }
    var selectedCard by remember { mutableStateOf<Card?>(null) }
    var navigateToRoadmap by remember { mutableStateOf(false) }
    var navigateToExam by remember { mutableStateOf(false) }
    var navigateToPlaza by remember { mutableStateOf(false) }

    fun calculateDefaultCountdown() {
        val now = Calendar.getInstance()
        val examDate = Calendar.getInstance().apply {
            set(Calendar.MONTH, Calendar.DECEMBER)
            set(Calendar.DAY_OF_MONTH, 21)
            if (before(now)) add(Calendar.YEAR, 1)
        }
        val diff = ((examDate.timeInMillis - now.timeInMillis) / 86400000).toInt()
        countdownDays = maxOf(diff, 0)
        countdownText = getCountdownText(countdownDays)
    }

    fun getCountdownText(days: Int): String = when {
        days > 365 -> "备战考研"
        days > 100 -> "冲刺阶段"
        days > 30 -> "考前冲刺"
        days > 7 -> "最后冲刺"
        days > 0 -> "考前一周"
        else -> "考试进行中"
    }

    suspend fun fetchSubjects(majorId: Int) {
        isLoadingSubjects = true
        try {
            subjectList = api.getSubjectList(majorId).data ?: emptyList()
        } catch (_: Exception) {
            subjectList = emptyList()
        }
        isLoadingSubjects = false
    }

    suspend fun fetchRecommendCards(majorId: Int) {
        try {
            recommendCards = api.getRecommendCards(majorId).data ?: emptyList()
        } catch (_: Exception) {
            recommendCards = emptyList()
        }
    }

    suspend fun loadSprintConfig() {
        try {
            val config = api.getSprintConfig().data
            sprintConfig = config
            if (config != null && config.enabled && config.isExpired != true) {
                countdownDays = config.daysRemaining ?: 0
                countdownText = getCountdownText(countdownDays)
            } else {
                calculateDefaultCountdown()
            }
        } catch (_: Exception) {
            calculateDefaultCountdown()
        }
    }

    LaunchedEffect(Unit) {
        if (!initialized) {
            isLoading = true
            initialized = true

            loadSprintConfig()

            try {
                majorList = api.getMajorList().data ?: emptyList()

                val savedMajorId = appViewModel.selectedMajorId
                if (savedMajorId != null && majorList.any { it.majorId == savedMajorId }) {
                    fetchSubjects(savedMajorId)
                    fetchRecommendCards(savedMajorId)
                } else {
                    majorList.firstOrNull()?.let { first ->
                        appViewModel.saveSelectedMajor(first.majorId, first.majorName)
                        fetchSubjects(first.majorId)
                        fetchRecommendCards(first.majorId)
                    }
                }
            } catch (_: Exception) {
                majorList = emptyList()
            }

            isLoading = false
        }
    }

    if (navigateToRoadmap) {
        RoadmapScreen(appViewModel = appViewModel, onBack = { navigateToRoadmap = false })
        return
    }

    if (navigateToExam) {
        ExamScreen(appViewModel = appViewModel, onBack = { navigateToExam = false })
        return
    }

    if (navigateToPlaza) {
        PlazaScreen(appViewModel = appViewModel, onBack = { navigateToPlaza = false })
        return
    }

    if (navigateToStudy && selectedSubject != null) {
        StudyScreenWrapper(
            subjectId = selectedSubject!!.subjectId,
            subjectName = selectedSubject!!.subjectName,
            appViewModel = appViewModel,
            onBack = { navigateToStudy = false }
        )
        return
    }

    if (navigateToCardDetail && selectedCard != null) {
        CardDetailScreenWrapper(
            cardList = listOf(selectedCard!!),
            currentIndex = 0,
            subjectId = selectedCard!!.subjectId,
            subjectName = selectedCard!!.subjectName ?: "知识点卡片",
            appViewModel = appViewModel,
            onBack = { navigateToCardDetail = false }
        )
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        // Countdown bar
        sprintConfig?.let { config ->
            if (countdownDays > 0 || config.enabled) {
                item {
                    CountdownBar(
                        days = countdownDays,
                        text = countdownText,
                        examName = config.examName ?: "距离考研还有"
                    )
                }
            }
        }

        // Major selection
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(
                    text = "专业分类",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = AppColor.TextPrimary,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                ExposedDropdownMenuBox(
                    expanded = expandedMenu,
                    onExpandedChange = { expandedMenu = it }
                ) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = majorList.find { it.majorId == appViewModel.selectedMajorId }?.majorName
                                    ?: majorList.firstOrNull()?.majorName
                                    ?: "请选择专业",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                                color = AppColor.TextPrimary
                            )
                            Icon(
                                Icons.Default.ArrowDropDown,
                                contentDescription = null,
                                tint = AppColor.TextSecondary
                            )
                        }
                    }

                    ExposedDropdownMenu(
                        expanded = expandedMenu,
                        onDismissRequest = { expandedMenu = false }
                    ) {
                        majorList.forEach { major ->
                            DropdownMenuItem(
                                text = { Text(major.majorName) },
                                onClick = {
                                    appViewModel.saveSelectedMajor(major.majorId, major.majorName)
                                    subjectList = emptyList()
                                    recommendCards = emptyList()
                                    expandedMenu = false
                                    scope.launch {
                                        fetchSubjects(major.majorId)
                                        fetchRecommendCards(major.majorId)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        // Subject grid
        if (appViewModel.selectedMajorId != null) {
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "科目列表",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = AppColor.TextPrimary
                        )
                        if (isLoadingSubjects) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                        }
                    }
                }
            }

            if (isLoadingSubjects) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "加载科目中...",
                            fontSize = 14.sp,
                            color = AppColor.TextSecondary
                        )
                    }
                }
            } else if (subjectList.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "该专业暂无科目数据",
                            fontSize = 14.sp,
                            color = AppColor.TextSecondary
                        )
                    }
                }
            } else {
                item {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(((subjectList.size / 4 + 1) * 80).dp)
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(subjectList) { subject ->
                            SubjectItem(subject = subject) {
                                selectedSubject = subject
                                navigateToStudy = true
                            }
                        }
                    }
                }
            }
        }

        // v2.7 备考工具入口
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(
                    text = "备考工具",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = AppColor.TextPrimary,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                    Column {
                        HomeToolRow("备考路线图", "今日任务与周里程碑") { navigateToRoadmap = true }
                        HorizontalDivider(modifier = Modifier.padding(start = 16.dp))
                        HomeToolRow("真题模考", "限时答题与诊断报告") { navigateToExam = true }
                        HorizontalDivider(modifier = Modifier.padding(start = 16.dp))
                        HomeToolRow("卡组广场", "共享卡组与研友自习室") { navigateToPlaza = true }
                    }
                }
            }
        }

        // Recommended cards
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(
                    text = "今日推荐",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = AppColor.TextPrimary,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                if (recommendCards.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "暂无推荐卡片",
                            fontSize = 14.sp,
                            color = AppColor.TextSecondary
                        )
                    }
                } else {
                    recommendCards.forEach { card ->
                        RecommendCardItem(card = card) {
                            selectedCard = card
                            navigateToCardDetail = true
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun CountdownBar(days: Int, text: String, examName: String) {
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
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = text,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
                Text(
                    text = examName,
                    fontSize = 13.sp,
                    color = Color.White.copy(alpha = 0.7f)
                )
            }

            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "$days",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = "天",
                    fontSize = 14.sp,
                    color = Color.White.copy(alpha = 0.8f),
                    modifier = Modifier.padding(start = 4.dp, bottom = 2.dp)
                )
            }
        }
    }
}

@Composable
fun SubjectItem(subject: Subject, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(AppColor.Info),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = subject.subjectName.firstOrNull()?.toString() ?: "",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = subject.subjectName,
            fontSize = 12.sp,
            color = AppColor.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun RecommendCardItem(card: Card, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            card.subjectName?.let {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = AppColor.BlueLight
                ) {
                    Text(
                        text = it,
                        fontSize = 11.sp,
                        color = AppColor.Info,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = card.frontContent,
                fontSize = 14.sp,
                color = AppColor.TextPrimary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "难度: ${card.difficultyLevel ?: 1}级",
                    fontSize = 12.sp,
                    color = AppColor.TextSecondary
                )
                Text(
                    text = "点击查看答案",
                    fontSize = 12.sp,
                    color = AppColor.Info
                )
            }
        }
    }
}

@Composable
private fun HomeToolRow(title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = AppColor.TextPrimary)
            Text(subtitle, fontSize = 12.sp, color = AppColor.TextSecondary)
        }
        Text(">", fontSize = 16.sp, color = AppColor.DisabledText)
    }
}
