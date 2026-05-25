package com.card.learn.android.screens.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.card.learn.android.ui.theme.AppColor

/**
 * 隐私政策弹窗（国内应用市场合规要求）
 * 首次启动时必须展示，用户同意后才能使用应用
 */
@Composable
fun PrivacyDialog(
    onAgree: () -> Unit,
    onDisagree: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { /* 不允许点击外部关闭 */ },
        title = {
            Text(
                text = "隐私政策与用户协议",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = AppColor.TextPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 400.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = """欢迎使用"考研学习卡片"应用！我们非常重视您的个人信息和隐私保护。请您在使用本应用前，仔细阅读并了解以下条款：

一、信息收集
1. 我们会收集您的账号信息（用户名、邮箱）用于账号注册和登录。
2. 我们会记录您的学习进度数据，用于提供学习统计和复习计划功能。
3. 我们不会收集与学习无关的个人敏感信息。

二、信息使用
1. 您的学习数据仅用于为您提供个性化学习服务。
2. 我们不会将您的个人信息出售给第三方。
3. 您的账号信息仅用于身份验证和账号管理。

三、信息存储
1. 您的数据存储在我们的安全服务器上。
2. 我们采用加密技术保护数据传输安全。
3. 您可以随时请求删除您的账号和相关数据。

四、用户权利
1. 您有权查看、修改和删除您的个人信息。
2. 您有权注销账号，注销后数据将被永久删除。
3. 您有权撤回对隐私政策的同意。

五、未成年人保护
如果您是未满18周岁的未成年人，请在法定监护人的陪同下阅读本政策，并在监护人同意后使用本应用。

六、政策更新
我们可能会不时更新本隐私政策，更新后的政策将在应用内公布。

如您对本隐私政策有任何疑问，请联系我们：support@cardlearn.com""",
                    fontSize = 13.sp,
                    color = AppColor.TextMedium,
                    lineHeight = 20.sp
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onAgree,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AppColor.Primary)
            ) {
                Text("同意并继续")
            }
        },
        dismissButton = {
            TextButton(onClick = onDisagree) {
                Text("不同意", color = AppColor.TextSecondary)
            }
        }
    )
}

/**
 * 检查是否已同意隐私政策
 */
object PrivacyManager {
    private const val PREF_NAME = "privacy_prefs"
    private const val KEY_AGREED = "privacy_agreed"

    fun hasAgreed(context: android.content.Context): Boolean {
        val prefs = context.getSharedPreferences(PREF_NAME, android.content.Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_AGREED, false)
    }

    fun setAgreed(context: android.content.Context) {
        context.getSharedPreferences(PREF_NAME, android.content.Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AGREED, true)
            .apply()
    }
}
