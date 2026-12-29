package com.card.learn.android.screens.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Comment
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.card.learn.android.models.*
import com.card.learn.android.network.RetrofitClient
import com.card.learn.android.ui.theme.AppColor
import com.card.learn.android.viewmodel.AppViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun CardDetailScreenWrapper(
    cardList: List<Card>,
    currentIndex: Int,
    subjectId: Int,
    subjectName: String,
    appViewModel: AppViewModel,
    onBack: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val api = RetrofitClient.apiService

    var currentCardIndex by remember { mutableIntStateOf(currentIndex) }
    var isFlipped by remember { mutableStateOf(false) }
    var commentCount by remember { mutableIntStateOf(0) }
    var showError by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }
    var dragOffset by remember { mutableFloatStateOf(0f) }

    val currentCard = cardList.getOrNull(currentCardIndex)
    val totalCount = cardList.size
    val progress = if (totalCount > 0) (currentCardIndex + 1) * 100 / totalCount else 0

    fun goToPrev() {
        if (currentCardIndex > 0) {
            currentCardIndex--
            isFlipped = false
        } else {
            onBack()
        }
    }

    fun goToNext() {
        if (currentCardIndex < totalCount - 1) {
            currentCardIndex++
            isFlipped = false
        } else {
            onBack()
        }
    }

    fun handleStatus(status: Int) {
        val card = currentCard ?: return
        scope.launch {
            try {
                val userId = appViewModel.userInfo?.userId ?: 0
                val result = api.submitSimpleReview(
                    SimpleReviewRequest(
                        cardId = card.cardId,
                        userId = userId,
                        status = status,
                        source = "android"
                    )
                ).data

                val prevStatus = card.status ?: 0
                appViewModel.updateLocalStats(prevStatus, status)

                delay(1000)
                goToNext()
            } catch (e: Exception) {
                errorMessage = e.message ?: "提交失败"
                showError = true
            }
        }
    }

    fun fetchCommentCount(cardId: Int) {
        scope.launch {
            try {
                val stats = api.getCommentStats(cardId).data
                commentCount = stats?.totalComments ?: 0
            } catch (_: Exception) {}
        }
    }

    LaunchedEffect(currentCardIndex) {
        currentCard?.let { fetchCommentCount(it.cardId) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColor.BackgroundLight)
    ) {
        // Top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { goToPrev() }) {
                Icon(Icons.Default.ArrowBack, "上一张", tint = AppColor.Primary)
            }
            Text(
                text = subjectName,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = AppColor.TextPrimary
            )
            IconButton(onClick = { goToNext() }) {
                Icon(Icons.Default.ArrowForward, "下一张", tint = AppColor.Primary)
            }
        }

        // Progress dots
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(minOf(totalCount, 10)) { index ->
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(
                            if (index <= currentCardIndex) AppColor.Primary
                            else AppColor.Divider
                        )
                )
                if (index < minOf(totalCount, 10) - 1) {
                    Spacer(modifier = Modifier.width(4.dp))
                }
            }
            if (totalCount > 10) {
                Text("...", fontSize = 12.sp, color = AppColor.TextSecondary)
            }
        }

        // Progress text
        Text(
            text = "${currentCardIndex + 1} / $totalCount",
            fontSize = 14.sp,
            color = AppColor.TextSecondary,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            textAlign = TextAlign.Center
        )

        // Card area
        if (currentCard != null) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (dragOffset > 80) goToPrev()
                                else if (dragOffset < -80) goToNext()
                                dragOffset = 0f
                            },
                            onHorizontalDrag = { _, dragAmount ->
                                dragOffset += dragAmount
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                FlipCard(
                    frontContent = currentCard.frontContent,
                    backContent = currentCard.backContent,
                    difficulty = currentCard.difficultyLevel ?: 1,
                    isFlipped = isFlipped,
                    commentCount = commentCount,
                    onTap = { isFlipped = !isFlipped },
                    // v5.5: 给出明确交互提示，避免点击无反馈
                    onCommentTap = {
                        android.widget.Toast.makeText(
                            context,
                            "卡片评论面板请前往 Web 端或小程序查看",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    },
                    onFeedbackTap = {
                        android.widget.Toast.makeText(
                            context,
                            "问题反馈请前往 Web 端或小程序提交",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    }
                )
            }

            // Status buttons (when flipped)
            if (isFlipped) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    StatusButton("✗", "不熟", AppColor.Error, AppColor.ErrorLight) { handleStatus(0) }
                    StatusButton("~", "模糊", AppColor.Warning, AppColor.WarningLight) { handleStatus(1) }
                    StatusButton("✓", "掌握", AppColor.Success, AppColor.SuccessLight) { handleStatus(2) }
                }
            }

            // Bottom progress
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White)
                    .padding(16.dp)
            ) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = AppColor.Primary,
                    trackColor = AppColor.Divider
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "$progress%",
                        fontSize = 12.sp,
                        color = AppColor.Primary
                    )
                    Text(
                        text = "剩余 ${totalCount - currentCardIndex - 1} 张",
                        fontSize = 12.sp,
                        color = AppColor.TextSecondary
                    )
                }
            }
        }
    }

    if (showError) {
        AlertDialog(
            onDismissRequest = { showError = false },
            title = { Text("提交失败") },
            text = { Text(errorMessage) },
            confirmButton = {
                TextButton(onClick = { showError = false }) {
                    Text("确定")
                }
            }
        )
    }
}

@Composable
fun FlipCard(
    frontContent: String,
    backContent: String,
    difficulty: Int,
    isFlipped: Boolean,
    commentCount: Int,
    onTap: () -> Unit,
    onCommentTap: () -> Unit,
    onFeedbackTap: () -> Unit
) {
    val rotation by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = tween(500),
        label = "flip"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clickable(onClick = onTap),
        contentAlignment = Alignment.Center
    ) {
        // Front
        Card(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    rotationY = rotation
                    cameraDistance = 12f * density
                    alpha = if (rotation <= 90f) 1f else 0f
                },
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = AppColor.Info
                    ) {
                        Text(
                            "问题",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Row {
                        repeat(5) { i ->
                            Text(
                                "★",
                                fontSize = 11.sp,
                                color = if (i < difficulty) AppColor.Gold else AppColor.Divider
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = frontContent,
                        fontSize = 16.sp,
                        color = AppColor.TextPrimary,
                        lineHeight = 24.sp
                    )
                }
                Text(
                    text = "点击翻转查看答案",
                    fontSize = 11.sp,
                    color = AppColor.Info.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
            }
        }

        // Back
        Card(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    rotationY = rotation - 180f
                    cameraDistance = 12f * density
                    alpha = if (rotation > 90f) 1f else 0f
                },
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = AppColor.Success
                    ) {
                        Text(
                            "答案",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Row {
                        repeat(5) { i ->
                            Text(
                                "★",
                                fontSize = 11.sp,
                                color = if (i < difficulty) AppColor.Gold else AppColor.Divider
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = backContent,
                        fontSize = 16.sp,
                        color = AppColor.TextPrimary,
                        lineHeight = 24.sp
                    )
                }

                // Action bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Spacer(modifier = Modifier.width(60.dp))
                    BadgedBox(
                        badge = {
                            if (commentCount > 0) {
                                Badge {
                                    Text(if (commentCount > 99) "99+" else "$commentCount")
                                }
                            }
                        }
                    ) {
                        TextButton(onClick = onCommentTap) {
                            Icon(Icons.Default.Comment, null, tint = AppColor.Primary, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("评论", fontSize = 13.sp, color = AppColor.Primary)
                        }
                    }
                    TextButton(onClick = onFeedbackTap) {
                        Icon(Icons.Default.Warning, null, tint = AppColor.TextSecondary, modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("纠错", fontSize = 12.sp, color = AppColor.TextSecondary)
                    }
                }
            }
        }
    }
}

@Composable
fun StatusButton(icon: String, label: String, color: Color, bgColor: Color, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(CircleShape)
                .background(bgColor),
            contentAlignment = Alignment.Center
        ) {
            Text(icon, fontSize = 20.sp, color = color)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(label, fontSize = 14.sp, color = color)
    }
}
