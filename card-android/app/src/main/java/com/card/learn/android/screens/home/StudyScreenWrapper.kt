package com.card.learn.android.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.card.learn.android.models.*
import com.card.learn.android.network.RetrofitClient
import com.card.learn.android.ui.theme.AppColor
import com.card.learn.android.viewmodel.AppViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyScreenWrapper(
    subjectId: Int,
    subjectName: String,
    appViewModel: AppViewModel,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val api = RetrofitClient.apiService

    var cardList by remember { mutableStateOf<List<Card>>(emptyList()) }
    var cardListTotal by remember { mutableIntStateOf(0) }
    var learnedCount by remember { mutableIntStateOf(0) }
    var masteredCount by remember { mutableIntStateOf(0) }
    var reviewCount by remember { mutableIntStateOf(0) }
    var totalCount by remember { mutableIntStateOf(0) }
    var currentTab by remember { mutableStateOf("all") }
    var pageNum by remember { mutableIntStateOf(1) }
    var hasMore by remember { mutableStateOf(true) }
    var isLoading by remember { mutableStateOf(false) }
    var searchKeyword by remember { mutableStateOf("") }

    // Navigation
    var navigateToCardDetail by remember { mutableStateOf(false) }
    var selectedCardIndex by remember { mutableIntStateOf(0) }
    var navigateToProgressCards by remember { mutableStateOf(false) }
    var progressCardsType by remember { mutableStateOf("learned") }

    fun fetchCards() {
        if (isLoading) return
        scope.launch {
            isLoading = true
            try {
                val userId = appViewModel.userInfo?.userId
                val pageData = api.getCardPage(
                    subjectId = subjectId,
                    frontContent = searchKeyword.ifEmpty { null },
                    userId = userId,
                    status = currentTab,
                    pageNum = pageNum,
                    pageSize = 20
                ).data

                val cards = pageData?.records ?: emptyList()
                val total = pageData?.total ?: 0

                if (pageNum == 1) {
                    cardList = cards
                } else {
                    cardList = cardList + cards
                }

                cardListTotal = total
                hasMore = cardList.size < total
            } catch (_: Exception) {
                if (pageNum == 1) cardList = emptyList()
            }
            isLoading = false
        }
    }

    fun fetchStats() {
        scope.launch {
            try {
                val userId = appViewModel.userInfo?.userId
                val stats = api.getSubjectStats(subjectId, userId).data
                learnedCount = stats?.learned ?: 0
                masteredCount = stats?.mastered ?: 0
                reviewCount = stats?.review ?: 0
                totalCount = stats?.total ?: 0
            } catch (_: Exception) {}
        }
    }

    LaunchedEffect(Unit) {
        pageNum = 1
        cardList = emptyList()
        hasMore = true
        fetchCards()
        fetchStats()
    }

    if (navigateToCardDetail && cardList.isNotEmpty()) {
        CardDetailScreenWrapper(
            cardList = cardList,
            currentIndex = selectedCardIndex,
            subjectId = subjectId,
            subjectName = subjectName,
            appViewModel = appViewModel,
            onBack = { navigateToCardDetail = false }
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(subjectName) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "返回")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = AppColor.Primary,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                )
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(AppColor.BackgroundLight),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            // Header stats
            item {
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
                            text = subjectName,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color.White.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            StatBox(learnedCount, "已学习", Color.White)
                            StatBox(masteredCount, "已掌握", AppColor.AccentGreen)
                            StatBox(reviewCount, "待复习", AppColor.Gold)
                            StatBox(totalCount, "总卡片", Color.White.copy(alpha = 0.8f))
                        }
                    }
                }
            }

            // Search
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = searchKeyword,
                        onValueChange = { searchKeyword = it },
                        placeholder = { Text("搜索卡片内容", fontSize = 15.sp) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )
                    FilledIconButton(
                        onClick = {
                            pageNum = 1
                            fetchCards()
                        },
                        modifier = Modifier.size(44.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = AppColor.Primary
                        )
                    ) {
                        Icon(Icons.Default.Search, contentDescription = "搜索", tint = Color.White)
                    }
                }
            }

            // Quick start button
            if (cardList.isNotEmpty()) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .clickable {
                                val firstUnlearned = cardList.indexOfFirst { (it.status ?: 0) == 0 }
                                selectedCardIndex = if (firstUnlearned >= 0) firstUnlearned else 0
                                navigateToCardDetail = true
                            },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(AppColor.AccentGreen, AppColor.AccentGreenEnd)
                                    )
                                )
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("📖", fontSize = 24.sp)
                                Text(
                                    text = "开始学习",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                                Text(
                                    text = "左右滑动切换卡片",
                                    fontSize = 12.sp,
                                    color = Color.White.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                }
            }

            // Filter tabs
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FilterChip(
                        selected = currentTab == "all",
                        onClick = { currentTab = "all"; pageNum = 1; fetchCards() },
                        label = { Text("全部($cardListTotal)") }
                    )
                    FilterChip(
                        selected = currentTab == "learned",
                        onClick = { currentTab = "learned"; pageNum = 1; fetchCards() },
                        label = { Text("已学($learnedCount)") }
                    )
                    FilterChip(
                        selected = currentTab == "unlearned",
                        onClick = { currentTab = "unlearned"; pageNum = 1; fetchCards() },
                        label = { Text("未学(${totalCount - learnedCount})") }
                    )
                }
            }

            // Card list
            itemsIndexed(cardList) { index, card ->
                CardListItem(card = card) {
                    selectedCardIndex = index
                    navigateToCardDetail = true
                }
            }

            // Load more
            if (hasMore && !isLoading && cardList.isNotEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .clickable {
                                pageNum++
                                fetchCards()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "加载更多",
                            fontSize = 14.sp,
                            color = AppColor.Primary
                        )
                    }
                }
            }

            // Loading
            if (isLoading) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.dp
                        )
                    }
                }
            }

            // Empty state
            if (cardList.isEmpty() && !isLoading) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 50.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("📚", fontSize = 40.sp)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = when (currentTab) {
                                    "all" -> "该科目暂无卡片数据"
                                    "learned" -> "还没有学习过的卡片"
                                    else -> "所有卡片都已学习"
                                },
                                fontSize = 16.sp,
                                color = AppColor.TextMedium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StatBox(value: Int, label: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = "$value",
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = color
        )
        Text(
            text = label,
            fontSize = 11.sp,
            color = Color.White.copy(alpha = 0.7f)
        )
    }
}

@Composable
fun CardListItem(card: Card, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                DifficultyBadge(card.difficultyLevel ?: 1)
                StatusBadge(card.status ?: 0)
            }

            Text(
                text = card.frontContent,
                fontSize = 15.sp,
                color = AppColor.TextPrimary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    card.subjectName?.let {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = AppColor.InfoLight
                        ) {
                            Text(
                                text = it,
                                fontSize = 11.sp,
                                color = AppColor.Primary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = "#${card.cardId}",
                        fontSize = 11.sp,
                        color = AppColor.TextSecondary
                    )
                }
                Text(
                    text = "点击查看 →",
                    fontSize = 12.sp,
                    color = AppColor.Primary
                )
            }
        }
    }
}

@Composable
fun DifficultyBadge(level: Int) {
    val color = when {
        level <= 2 -> AppColor.Green
        level == 3 -> AppColor.Orange
        else -> AppColor.Danger
    }
    val bgColor = when {
        level <= 2 -> AppColor.GreenLight
        level == 3 -> AppColor.OrangeLight
        else -> AppColor.DangerLight
    }
    Surface(shape = RoundedCornerShape(4.dp), color = bgColor) {
        Text(
            text = "难度 $level",
            fontSize = 11.sp,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun StatusBadge(status: Int) {
    val (text, color, bgColor) = when (status) {
        2 -> Triple("✓ 掌握", AppColor.Green, AppColor.GreenLight)
        1 -> Triple("~ 模糊", AppColor.Amber, AppColor.AmberLight)
        else -> Triple("✗ 未学", AppColor.NeutralGray, AppColor.BackgroundGray)
    }
    Surface(shape = RoundedCornerShape(4.dp), color = bgColor) {
        Text(
            text = text,
            fontSize = 11.sp,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
