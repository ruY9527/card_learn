package com.card.learn.android.screens.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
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
import com.card.learn.android.network.RetrofitClient
import com.card.learn.android.ui.theme.AppColor
import com.card.learn.android.viewmodel.AppViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgressCardsScreen(
    type: String,
    subjectId: Int,
    appViewModel: AppViewModel,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val api = RetrofitClient.apiService

    var cardList by remember { mutableStateOf<List<Card>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var pageNum by remember { mutableIntStateOf(1) }
    var hasMore by remember { mutableStateOf(true) }
    var total by remember { mutableIntStateOf(0) }

    // Navigation
    var navigateToDetail by remember { mutableStateOf(false) }
    var selectedIndex by remember { mutableIntStateOf(0) }

    val title = when (type) {
        "learned" -> "已学习"
        "mastered" -> "已掌握"
        "review" -> "待复习"
        "unlearned" -> "未学习"
        else -> "全部"
    }

    fun fetchCards() {
        if (isLoading) return
        scope.launch {
            isLoading = true
            try {
                val userId = appViewModel.userInfo?.userId
                val statusParam = when (type) {
                    "learned" -> "1,2"
                    "mastered" -> "2"
                    "review" -> "1"
                    "unlearned" -> "0"
                    else -> null
                }
                val pageData = api.getCardPage(
                    subjectId = subjectId,
                    frontContent = null,
                    userId = userId,
                    status = statusParam,
                    pageNum = pageNum,
                    pageSize = 20
                ).data

                val cards = pageData?.records ?: emptyList()
                total = pageData?.total ?: 0

                if (pageNum == 1) {
                    cardList = cards
                } else {
                    cardList = cardList + cards
                }
                hasMore = cardList.size < total
            } catch (_: Exception) {
                if (pageNum == 1) cardList = emptyList()
            }
            isLoading = false
        }
    }

    LaunchedEffect(Unit) {
        fetchCards()
    }

    if (navigateToDetail && cardList.isNotEmpty()) {
        CardDetailScreenWrapper(
            cardList = cardList,
            currentIndex = selectedIndex,
            subjectId = subjectId,
            subjectName = title,
            appViewModel = appViewModel,
            onBack = { navigateToDetail = false }
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, "返回")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.White
                )
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(vertical = 8.dp)
        ) {
            item {
                Text(
                    text = "共 $total 张卡片",
                    fontSize = 14.sp,
                    color = AppColor.TextSecondary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            itemsIndexed(cardList) { index, card ->
                CardListItem(card = card) {
                    selectedIndex = index
                    navigateToDetail = true
                }
            }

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
                        Text("加载更多", fontSize = 14.sp, color = AppColor.Primary)
                    }
                }
            }

            if (isLoading) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                    }
                }
            }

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
                            Text("暂无卡片数据", fontSize = 16.sp, color = AppColor.TextMedium)
                        }
                    }
                }
            }
        }
    }
}
