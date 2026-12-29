package com.card.learn.android.screens.exam

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.card.learn.android.network.RetrofitClient
import com.card.learn.android.ui.theme.AppColor
import kotlinx.coroutines.launch

/**
 * v5.4 卡组快捷工具：硬骨头瘦身 / 卡组合并 / 文本导入预演与一键入库
 */
@Composable
fun DeckQuickToolsSection(token: String) {
    val scope = rememberCoroutineScope()
    val api = RetrofitClient.v2ApiService

    var expanded by remember { mutableStateOf(false) }
    var targetDeckId by remember { mutableStateOf("") }
    var sourceDeckId by remember { mutableStateOf("") }
    var importText by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("卡组快捷工具", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = AppColor.TextPrimary)
                TextButton(onClick = { expanded = !expanded }) {
                    Text(if (expanded) "收起" else "展开")
                }
            }

            if (expanded) {
                statusMessage?.let { msg ->
                    Text(msg, fontSize = 12.sp, color = AppColor.Primary)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = targetDeckId,
                        onValueChange = { targetDeckId = it },
                        label = { Text("目标卡组 ID") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = sourceDeckId,
                        onValueChange = { sourceDeckId = it },
                        label = { Text("源卡组 ID（合并）") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val tid = targetDeckId.trim().toLongOrNull()
                            if (tid == null) {
                                statusMessage = "请输入有效的目标卡组 ID"
                                return@OutlinedButton
                            }
                            scope.launch {
                                try {
                                    api.pruneMasteredFromDeck(tid, token)
                                    statusMessage = "已移出卡组 #$tid 内已掌握卡片"
                                } catch (e: Exception) {
                                    statusMessage = e.message ?: "瘦身失败"
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("移出已掌握") }

                    OutlinedButton(
                        onClick = {
                            val tid = targetDeckId.trim().toLongOrNull()
                            val sid = sourceDeckId.trim().toLongOrNull()
                            if (tid == null || sid == null) {
                                statusMessage = "请输入有效的目标/源卡组 ID"
                                return@OutlinedButton
                            }
                            scope.launch {
                                try {
                                    api.mergeDecks(tid, sid, token)
                                    statusMessage = "已将 #$sid 合并至 #$tid"
                                } catch (e: Exception) {
                                    statusMessage = e.message ?: "合并失败"
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("合并卡组") }
                }

                OutlinedTextField(
                    value = importText,
                    onValueChange = { importText = it },
                    label = { Text("粘贴 JSON / Markdown / Anki TSV 文本") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            if (importText.isBlank()) {
                                statusMessage = "请先粘贴待导入文本"
                                return@OutlinedButton
                            }
                            scope.launch {
                                try {
                                    api.previewDeckImport(mapOf("content" to importText, "format" to "AUTO"), token)
                                    statusMessage = "预演解析完成，格式有效"
                                } catch (e: Exception) {
                                    statusMessage = e.message ?: "预演失败"
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("导入预演") }

                    Button(
                        onClick = {
                            val tid = targetDeckId.trim().toLongOrNull()
                            if (tid == null || importText.isBlank()) {
                                statusMessage = "请填写目标卡组 ID 与导入文本"
                                return@Button
                            }
                            scope.launch {
                                try {
                                    api.importDeckText(
                                        tid,
                                        mapOf("content" to importText, "format" to "AUTO", "skipDuplicates" to true),
                                        token
                                    )
                                    statusMessage = "已一键入库至卡组 #$tid"
                                } catch (e: Exception) {
                                    statusMessage = e.message ?: "入库失败"
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColor.Primary)
                    ) { Text("一键入库") }
                }
            }
        }
    }
}
