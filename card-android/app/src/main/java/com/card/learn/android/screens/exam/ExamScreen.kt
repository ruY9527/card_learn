package com.card.learn.android.screens.exam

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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.card.learn.android.network.RetrofitClient
import com.card.learn.android.network.V2ExamReportVO
import com.card.learn.android.network.V2ExamStartVO
import com.card.learn.android.network.V2ExamPaperVO
import com.card.learn.android.ui.theme.AppColor
import com.card.learn.android.viewmodel.AppViewModel
import kotlinx.coroutines.launch

/**
 * v2.7 真题模考：试卷列表 / 答题 / 诊断报告 / 错题一键转闪卡
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamScreen(
    appViewModel: AppViewModel,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val api = RetrofitClient.v2ApiService
    val token = appViewModel.authToken

    var papers by remember { mutableStateOf<List<V2ExamPaperVO>>(emptyList()) }
    var session by remember { mutableStateOf<V2ExamStartVO?>(null) }
    var report by remember { mutableStateOf<V2ExamReportVO?>(null) }
    var answers by remember { mutableStateOf<Map<Long, String>>(emptyMap()) }
    var isLoading by remember { mutableStateOf(true) }
    var message by remember { mutableStateOf<String?>(null) }

    suspend fun loadPapers() {
        isLoading = true
        try {
            papers = api.examPapers(null, token).data.orEmpty()
        } catch (e: Exception) {
            message = e.message
        }
        isLoading = false
    }

    LaunchedEffect(Unit) { loadPapers() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (report != null) "诊断报告" else if (session != null) "真题答题" else "真题模考") },
                navigationIcon = {
                    IconButton(onClick = {
                        if (session != null || report != null) {
                            session = null
                            report = null
                            answers = emptyMap()
                        } else {
                            onBack()
                        }
                    }) {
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
                item { Text(msg, fontSize = 13.sp, color = AppColor.Error) }
            }

            if (report != null) {
                val r = report!!
                item {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(listOf(AppColor.Primary, AppColor.PrimaryGradientEnd)),
                                    RoundedCornerShape(14.dp)
                                )
                                .padding(20.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("诊断报告", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                Text("得分 ${r.obtainedScore ?: 0} / ${r.totalScore ?: 0}",
                                    fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                Text("答对 ${r.correctCount} 题 · 答错 ${r.wrongCount} 题 · 待评简答 ${r.pendingEssayCount} 题",
                                    fontSize = 12.sp, color = Color.White.copy(alpha = 0.85f))
                            }
                        }
                    }
                }
                items(r.typeAccuracies, key = { it.questionType ?: "" }) { acc ->
                    Card(shape = RoundedCornerShape(10.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(acc.questionType ?: "", fontSize = 13.sp, color = AppColor.TextPrimary)
                            Spacer(modifier = Modifier.weight(1f))
                            Text("${acc.correct}/${acc.total} · ${String.format("%.1f%%", acc.accuracyPercent)}",
                                fontSize = 12.sp, color = AppColor.TextSecondary)
                        }
                    }
                }
                item {
                    Button(
                        onClick = {
                            scope.launch {
                                try {
                                    api.examConvertWrongToCards(r.attemptId, mapOf("syncToScheduler" to true), token)
                                    message = "错题已转存并回流复习调度"
                                } catch (e: Exception) {
                                    message = e.message
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColor.Success)
                    ) { Text("错题一键转闪卡回流") }
                }
                item {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                try {
                                    api.createDeckFromExamAttempt(r.attemptId, token)
                                    message = "已打包为专项卡组，可在卡组列表中开刷"
                                } catch (e: Exception) {
                                    message = e.message
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("错题打包为专项卡组") }
                }
            } else if (session != null) {
                val s = session!!
                items(s.questions, key = { it.questionId }) { q ->
                    Card(shape = RoundedCornerShape(10.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("${q.questionNo ?: 0}. [${q.questionType ?: ""}] ${q.stem ?: ""}",
                                fontSize = 14.sp, color = AppColor.TextPrimary)
                            OutlinedTextField(
                                value = answers[q.questionId] ?: "",
                                onValueChange = { value ->
                                    answers = answers + (q.questionId to value)
                                    scope.launch {
                                        try {
                                            api.examSaveAnswer(s.attemptId, mapOf("questionId" to q.questionId, "userAnswer" to value), token)
                                        } catch (_: Exception) {}
                                    }
                                },
                                placeholder = { Text("输入答案（如 A 或 AC）") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                        }
                    }
                }
                item {
                    Button(
                        onClick = {
                            scope.launch {
                                isLoading = true
                                try {
                                    report = api.examSubmit(s.attemptId, token).data
                                    session = null
                                } catch (e: Exception) {
                                    message = e.message
                                }
                                isLoading = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColor.Primary)
                    ) { Text("交卷判分") }
                }
            } else {
                item {
                    Text("已发布试卷", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = AppColor.TextPrimary)
                }
                if (papers.isEmpty() && !isLoading) {
                    item { Text("暂无已发布真题试卷", fontSize = 14.sp, color = AppColor.TextSecondary) }
                }
                items(papers, key = { it.paperId }) { paper ->
                    Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(paper.title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = AppColor.TextPrimary)
                            Text("时长 ${paper.durationMinutes ?: 0} 分钟 · 共 ${paper.questionCount ?: 0} 题 · 满分 ${paper.totalScore ?: 0}",
                                fontSize = 12.sp, color = AppColor.TextSecondary)
                            paper.bestScore?.let {
                                Text("历史最高 $it · 已考 ${paper.attemptCount ?: 0} 次",
                                    fontSize = 11.sp, color = AppColor.Success)
                            }
                            Button(
                                onClick = {
                                    scope.launch {
                                        isLoading = true
                                        try {
                                            session = api.examStart(mapOf("paperId" to paper.paperId), token).data
                                            answers = emptyMap()
                                            report = null
                                        } catch (e: Exception) {
                                            message = e.message
                                        }
                                        isLoading = false
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = AppColor.Primary)
                            ) { Text("开始模考") }
                        }
                    }
                }
                item {
                    DeckQuickToolsSection(token = token)
                }
            }
        }
    }
}
