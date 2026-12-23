package com.card.learn.android.screens.plaza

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
import com.card.learn.android.network.V2GroupRankingVO
import com.card.learn.android.network.V2PlazaDeckVO
import com.card.learn.android.network.V2StudyGroupVO
import com.card.learn.android.ui.theme.AppColor
import com.card.learn.android.viewmodel.AppViewModel
import kotlinx.coroutines.launch

/**
 * v2.7 卡组广场与研友自习室：公开卡组订阅/评分 + 自习室加入/打卡/周榜
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlazaScreen(
    appViewModel: AppViewModel,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val api = RetrofitClient.v2ApiService
    val token = appViewModel.authToken

    var tab by remember { mutableIntStateOf(0) }
    var decks by remember { mutableStateOf<List<V2PlazaDeckVO>>(emptyList()) }
    var groups by remember { mutableStateOf<List<V2StudyGroupVO>>(emptyList()) }
    var ranking by remember { mutableStateOf<V2GroupRankingVO?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    suspend fun loadAll() {
        try {
            decks = api.plazaDecks(null, null, "hot", token).data.orEmpty()
            groups = api.groupList(null, false, token).data.orEmpty()
        } catch (e: Exception) {
            message = e.message
        }
    }

    LaunchedEffect(Unit) { loadAll() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("卡组广场与自习室") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(AppColor.BackgroundLight)
        ) {
            TabRow(selectedTabIndex = tab, containerColor = Color.White, contentColor = AppColor.Primary) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("共享卡组广场") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("研友自习室") })
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                message?.let { msg ->
                    item { Text(msg, fontSize = 13.sp, color = AppColor.Primary) }
                }

                if (tab == 0) {
                    if (decks.isEmpty()) {
                        item { Text("暂无公开卡组", fontSize = 14.sp, color = AppColor.TextSecondary) }
                    }
                    items(decks, key = { it.deckId }) { deck ->
                        Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(deck.deckName ?: "", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = AppColor.TextPrimary)
                                Text(deck.description ?: "", fontSize = 12.sp, color = AppColor.TextSecondary, maxLines = 2)
                                Text("订阅 ${deck.subscriberCount ?: 0} · 评分 ${deck.ratingAvg ?: 0.0} · 克隆 ${deck.cloneCount ?: 0}",
                                    fontSize = 11.sp, color = AppColor.TextSecondary)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                try {
                                                    api.plazaToggleSubscribe(deck.deckId, token)
                                                    decks = api.plazaDecks(null, null, "hot", token).data.orEmpty()
                                                } catch (e: Exception) { message = e.message }
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (deck.subscribed == true) AppColor.Success else AppColor.Primary
                                        )
                                    ) {
                                        Text(if (deck.subscribed == true) "已订阅" else "订阅卡组")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                try {
                                                    api.plazaRateDeck(deck.deckId, mapOf("rating" to 5), token)
                                                    message = "评分成功"
                                                } catch (e: Exception) { message = e.message }
                                            }
                                        }
                                    ) { Text("评分 5") }
                                }
                            }
                        }
                    }
                } else {
                    if (groups.isEmpty()) {
                        item { Text("暂无公开自习室", fontSize = 14.sp, color = AppColor.TextSecondary) }
                    }
                    items(groups, key = { it.groupId }) { group ->
                        Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(group.groupName ?: "", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = AppColor.TextPrimary)
                                    Spacer(modifier = Modifier.weight(1f))
                                    Text("${group.memberCount ?: 0}/${group.maxMembers ?: 0} 人", fontSize = 11.sp, color = AppColor.TextSecondary)
                                }
                                Text(group.description ?: "", fontSize = 12.sp, color = AppColor.TextSecondary, maxLines = 2)
                                Text("邀请码 ${group.inviteCode ?: ""} · 每日目标 ${group.dailyTargetCards ?: 0} 张",
                                    fontSize = 11.sp, color = AppColor.TextSecondary)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (group.joined == true) {
                                        Button(
                                            onClick = {
                                                scope.launch {
                                                    try {
                                                        api.groupCheckin(group.groupId, mapOf("studiedCards" to 20, "note" to "已完成今日打卡"), token)
                                                        message = "今日打卡成功"
                                                    } catch (e: Exception) { message = e.message }
                                                }
                                            },
                                            modifier = Modifier.weight(1f),
                                            colors = ButtonDefaults.buttonColors(containerColor = AppColor.Success)
                                        ) { Text("今日打卡") }
                                        OutlinedButton(
                                            onClick = {
                                                scope.launch {
                                                    try {
                                                        ranking = api.groupRanking(group.groupId, token).data
                                                    } catch (e: Exception) { message = e.message }
                                                }
                                            }
                                        ) { Text("周榜") }
                                    } else {
                                        Button(
                                            onClick = {
                                                scope.launch {
                                                    try {
                                                        api.groupJoin(mapOf("groupId" to group.groupId), token)
                                                        groups = api.groupList(null, false, token).data.orEmpty()
                                                    } catch (e: Exception) { message = e.message }
                                                }
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = ButtonDefaults.buttonColors(containerColor = AppColor.Primary)
                                        ) { Text("加入小组") }
                                    }
                                }
                                if (ranking?.groupId == group.groupId) {
                                    val r = ranking!!
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("近 7 天打卡榜 · 今日已打卡 ${r.todayCheckinCount} 人",
                                            fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = AppColor.TextPrimary)
                                        r.rankings.take(5).forEach { item ->
                                            Row {
                                                Text("#${item.rank ?: 0} 用户 ${item.userId ?: 0}", fontSize = 11.sp, color = AppColor.TextSecondary)
                                                Spacer(modifier = Modifier.weight(1f))
                                                Text("打卡 ${item.checkinDays ?: 0} 天 · ${item.totalCards ?: 0} 张",
                                                    fontSize = 11.sp, color = AppColor.TextSecondary)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
