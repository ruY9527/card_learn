package com.card.learn.android.screens.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import com.card.learn.android.models.*
import com.card.learn.android.network.RetrofitClient
import com.card.learn.android.ui.theme.AppColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginDialog(
    onDismiss: () -> Unit,
    onLoginSuccess: (UserInfo, String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val api = RetrofitClient.apiService

    var selectedTab by remember { mutableIntStateOf(0) } // 0=login, 1=register

    // Login fields
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var captcha by remember { mutableStateOf("") }
    var captchaKey by remember { mutableStateOf("") }
    var captchaImage by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var isLoginLoading by remember { mutableStateOf(false) }
    var loginError by remember { mutableStateOf("") }

    // Register fields
    var regEmail by remember { mutableStateOf("") }
    var regCode by remember { mutableStateOf("") }
    var regCodeKey by remember { mutableStateOf("") }
    var regPassword by remember { mutableStateOf("") }
    var regConfirmPassword by remember { mutableStateOf("") }
    var regShowPassword by remember { mutableStateOf(false) }
    var regIsLoading by remember { mutableStateOf(false) }
    var regError by remember { mutableStateOf("") }
    var regSuccess by remember { mutableStateOf("") }
    var emailCodeCountdown by remember { mutableIntStateOf(0) }

    fun refreshCaptcha() {
        scope.launch {
            try {
                val data = api.getCaptcha().data
                captchaKey = data?.key ?: ""
                captchaImage = data?.image ?: ""
            } catch (_: Exception) {
                loginError = "获取验证码失败"
            }
        }
    }

    fun doLogin() {
        if (username.trim().length < 3 || password.trim().length < 3 || captcha.trim().length < 4) return
        isLoginLoading = true
        loginError = ""
        scope.launch {
            try {
                val response = api.login(
                    mapOf(
                        "username" to username.trim(),
                        "password" to password.trim(),
                        "captcha" to captcha.trim(),
                        "captchaKey" to captchaKey
                    )
                )
                val data = response.data
                if (response.code == 200 && data != null) {
                    onLoginSuccess(data.user, data.token)
                } else {
                    loginError = response.message ?: "登录失败"
                    refreshCaptcha()
                }
            } catch (e: Exception) {
                loginError = e.message ?: "登录失败"
                refreshCaptcha()
            }
            isLoginLoading = false
        }
    }

    fun sendEmailCode() {
        val email = regEmail.trim()
        if (email.isEmpty()) return
        regError = ""
        regSuccess = ""
        scope.launch {
            try {
                val response = api.sendEmailCode(mapOf("email" to email, "type" to "register"))
                if (response.code != 200) {
                    regError = response.message ?: "发送失败"
                    return@launch
                }
                regCodeKey = response.data?.codeKey ?: ""
                if (regCodeKey.isEmpty()) {
                    regError = "未获取到验证码标识，请重试"
                    return@launch
                }
                regSuccess = "验证码已发送，请查收邮件"
                emailCodeCountdown = 60
                while (emailCodeCountdown > 0) {
                    delay(1000)
                    emailCodeCountdown--
                }
            } catch (e: Exception) {
                regError = e.message ?: "发送失败"
            }
        }
    }

    fun doRegister() {
        val emailValid = regEmail.contains("@") && regEmail.contains(".")
        val codeValid = regCode.trim().length >= 4
        val passwordValid = regPassword.length in 6..20
        val confirmValid = regPassword == regConfirmPassword
        if (!emailValid || !codeValid || !passwordValid || !confirmValid) return

        regIsLoading = true
        regError = ""
        regSuccess = ""
        scope.launch {
            try {
                val response = api.emailRegister(
                    mapOf(
                        "email" to regEmail.trim(),
                        "code" to regCode.trim(),
                        "codeKey" to regCodeKey,
                        "password" to regPassword
                    )
                )
                val data = response.data
                regIsLoading = false
                if (response.code != 200) {
                    regError = response.message ?: "注册失败"
                } else if (data != null && data.isAutoLogin) {
                    onLoginSuccess(data.user!!, data.token!!)
                } else {
                    regSuccess = "注册成功，请查收激活邮件并在24小时内完成激活"
                    delay(2000)
                    selectedTab = 0
                    regEmail = ""; regCode = ""; regCodeKey = ""; regPassword = ""; regConfirmPassword = ""; regSuccess = ""
                }
            } catch (e: Exception) {
                regError = e.message ?: "注册失败"
                regIsLoading = false
            }
        }
    }

    LaunchedEffect(Unit) {
        refreshCaptcha()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = null,
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Title
                Text("🔐", fontSize = 48.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    if (selectedTab == 0) "欢迎登录" else "注册账号",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = AppColor.TextPrimary
                )
                Text(
                    if (selectedTab == 0) "登录后可保存学习进度并提交反馈" else "使用邮箱注册新账号",
                    fontSize = 14.sp,
                    color = AppColor.TextSecondary
                )
                Spacer(modifier = Modifier.height(16.dp))

                // Tab switch
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    TabButton("登录", selectedTab == 0) {
                        selectedTab = 0; loginError = ""; regError = ""
                    }
                    Spacer(modifier = Modifier.width(32.dp))
                    TabButton("注册", selectedTab == 1) {
                        selectedTab = 1; loginError = ""; regError = ""
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))

                if (selectedTab == 0) {
                    // Login form
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it; loginError = "" },
                        label = { Text("用户名或邮箱") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; loginError = "" },
                        label = { Text("密码") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = null
                                )
                            }
                        },
                        shape = RoundedCornerShape(10.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = captcha,
                            onValueChange = { captcha = it; loginError = "" },
                            label = { Text("验证码") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp)
                        )
                        if (captchaImage.isNotEmpty()) {
                            val base64Str = captchaImage.removePrefix("data:image/png;base64,")
                            try {
                                val bytes = Base64.decode(base64Str, Base64.DEFAULT)
                                val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                Image(
                                    bitmap = bitmap.asImageBitmap(),
                                    contentDescription = "验证码",
                                    modifier = Modifier
                                        .size(100.dp, 40.dp)
                                        .clickable { refreshCaptcha() }
                                )
                            } catch (_: Exception) {
                                Surface(
                                    modifier = Modifier.size(100.dp, 40.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    color = AppColor.Divider
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("点击刷新", fontSize = 10.sp, color = AppColor.TextSecondary)
                                    }
                                }
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { refreshCaptcha() }) {
                            Text("🔄 刷新验证码", fontSize = 12.sp, color = AppColor.Primary)
                        }
                    }

                    if (loginError.isNotEmpty()) {
                        Text(loginError, fontSize = 14.sp, color = AppColor.Error, modifier = Modifier.padding(top = 4.dp))
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    val isLoginValid = username.trim().length >= 3 && password.trim().length >= 3 && captcha.trim().length >= 4
                    Button(
                        onClick = { doLogin() },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = isLoginValid && !isLoginLoading,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isLoginValid) AppColor.Primary else AppColor.DisabledText
                        )
                    ) {
                        if (isLoginLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(if (isLoginLoading) "登录中..." else "立即登录", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    }

                } else {
                    // Register form
                    OutlinedTextField(
                        value = regEmail,
                        onValueChange = { regEmail = it; regError = "" },
                        label = { Text("邮箱") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        shape = RoundedCornerShape(10.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = regCode,
                            onValueChange = { regCode = it; regError = "" },
                            label = { Text("验证码") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp)
                        )
                        Button(
                            onClick = { sendEmailCode() },
                            enabled = emailCodeCountdown == 0 && regEmail.trim().isNotEmpty(),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (emailCodeCountdown > 0) AppColor.DisabledText else AppColor.Primary
                            )
                        ) {
                            Text(
                                if (emailCodeCountdown > 0) "${emailCodeCountdown}s" else "获取验证码",
                                fontSize = 13.sp
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = regPassword,
                        onValueChange = { regPassword = it; regError = "" },
                        label = { Text("6-20位，需包含字母和数字") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        visualTransformation = if (regShowPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        shape = RoundedCornerShape(10.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = regConfirmPassword,
                        onValueChange = { regConfirmPassword = it; regError = "" },
                        label = { Text("请再次输入密码") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        visualTransformation = if (regShowPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        shape = RoundedCornerShape(10.dp)
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { regShowPassword = !regShowPassword }) {
                            Text(
                                if (regShowPassword) "🙈 隐藏密码" else "👁️ 显示密码",
                                fontSize = 12.sp,
                                color = AppColor.Primary
                            )
                        }
                    }

                    if (regSuccess.isNotEmpty()) {
                        Text(regSuccess, fontSize = 14.sp, color = AppColor.Success, modifier = Modifier.padding(top = 4.dp))
                    }
                    if (regError.isNotEmpty()) {
                        Text(regError, fontSize = 14.sp, color = AppColor.Error, modifier = Modifier.padding(top = 4.dp))
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    val emailValid = regEmail.contains("@") && regEmail.contains(".")
                    val isRegValid = emailValid && regCode.trim().length >= 4 && regPassword.length in 6..20 && regPassword == regConfirmPassword
                    Button(
                        onClick = { doRegister() },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = isRegValid && !regIsLoading,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isRegValid) AppColor.Primary else AppColor.DisabledText
                        )
                    ) {
                        if (regIsLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(if (regIsLoading) "注册中..." else "注册", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(onClick = { selectedTab = 0 }) {
                        Row {
                            Text("已有账号？", color = AppColor.TextSecondary, fontSize = 14.sp)
                            Text("立即登录", color = AppColor.Primary, fontSize = 14.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("✕", fontSize = 18.sp, color = AppColor.TextSecondary)
            }
        }
    )
}

@Composable
fun TabButton(title: String, isSelected: Boolean, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(
            title,
            fontSize = 16.sp,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (isSelected) AppColor.Primary else AppColor.TextSecondary
        )
        Spacer(modifier = Modifier.height(8.dp))
        Divider(
            modifier = Modifier.width(40.dp),
            thickness = 2.dp,
            color = if (isSelected) AppColor.Primary else Color.Transparent
        )
    }
}
