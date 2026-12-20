package com.zhchmmx.idutmaterial.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Image
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import com.zhchmmx.idutmaterial.ui.glass.Button
import com.zhchmmx.idutmaterial.ui.glass.Card
import com.zhchmmx.idutmaterial.ui.glass.CardDefaults
import com.zhchmmx.idutmaterial.ui.glass.Checkbox
import com.zhchmmx.idutmaterial.ui.glass.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import com.zhchmmx.idutmaterial.ui.glass.IconButton
import androidx.compose.material3.MaterialTheme
import com.zhchmmx.idutmaterial.ui.glass.OutlinedTextField
import com.zhchmmx.idutmaterial.ui.glass.Scaffold
import com.zhchmmx.idutmaterial.ui.glass.TextButton
import androidx.compose.material3.Text
import com.zhchmmx.idutmaterial.ui.glass.TopAppBar
import com.zhchmmx.idutmaterial.ui.glass.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import com.zhchmmx.idutmaterial.compat.LocalContext
import com.zhchmmx.idutmaterial.compat.openWebPage
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.zhchmmx.idutmaterial.compat.Base64
import androidx.compose.ui.window.Dialog
import com.zhchmmx.idutmaterial.data.AuthManager
import com.zhchmmx.idutmaterial.data.WhistleAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val AGREEMENT_URL = "https://its.dlut.edu.cn/upload/app/agreements/index.html"
private const val PRIVACY_URL = "https://its.dlut.edu.cn/upload/app/privacy/index.html"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    onBack: () -> Unit,
    onSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var studentNumber by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var agreed by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var captchaImage by remember { mutableStateOf<String?>(null) }
    var captchaStudent by remember { mutableStateOf("") }
    var captchaError by remember { mutableStateOf<String?>(null) }

    fun submitLogin(code: String = "") {
        if (!agreed) {
            error = "请先阅读并同意《服务协议》和《隐私政策》"
            return
        }
        val student = studentNumber.trim()
        if (student.isBlank() || password.isBlank()) {
            error = "请输入学号和密码"
            return
        }
        error = null
        loading = true
        scope.launch {
            try {
                val result = withContext(Dispatchers.Default) {
                    WhistleAuth.login(context, student, password, code)
                }
                AuthManager.saveWhistleSession(
                    context,
                    result.skey,
                    result.name,
                    result.studentNumber,
                    result.tgtJson,
                    result.verify,
                    result.identity,
                    result.userId,
                    result.pword,
                    result.skeyExpiresHours,
                    result.avatarPhoto,
                    result.avatarUrl
                )
                password = ""
                captchaImage = null
                captchaError = null
                onSuccess()
            } catch (e: WhistleAuth.CaptchaRequiredException) {
                val image = e.imageBase64.ifBlank {
                    withContext(Dispatchers.Default) {
                        WhistleAuth.fetchCaptcha(context, student)
                    }
                }
                val hadCaptcha = captchaImage != null
                captchaStudent = student
                captchaImage = image
                captchaError = if (hadCaptcha) "验证码不正确，已换一张，请重试" else null
                error = null
            } catch (e: Exception) {
                error = e.message ?: "登录失败，请稍后重试"
            } finally {
                loading = false
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("登录") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Outlined.Close, contentDescription = "关闭")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "登录 My大工",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "登录后可访问课表、成绩和玉兰卡。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "登录前请知悉",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "· 使用统一身份认证账号和密码登录，可以解锁全部功能。",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = "· 不能与官方 i大工 同时登录，登录后官方客户端会被挤下线。",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            OutlinedTextField(
                value = studentNumber,
                onValueChange = { studentNumber = it.trim() },
                label = { Text("学号 / 一卡通号") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("统一身份认证密码") },
                singleLine = true,
                visualTransformation = if (passwordVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = if (passwordVisible) {
                                Icons.Outlined.VisibilityOff
                            } else {
                                Icons.Outlined.Visibility
                            },
                            contentDescription = if (passwordVisible) "隐藏密码" else "显示密码"
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            val linkColor = MaterialTheme.colorScheme.primary
            val linkStyles = remember(linkColor) {
                TextLinkStyles(
                    style = SpanStyle(
                        color = linkColor,
                        textDecoration = TextDecoration.Underline
                    )
                )
            }
            val agreementText = remember(linkStyles) {
                buildAnnotatedString {
                    append("我已阅读并同意")
                    val agreementStart = length
                    append("《服务协议》")
                    addLink(
                        LinkAnnotation.Url(AGREEMENT_URL, linkStyles) {
                            openWebPage(context, AGREEMENT_URL, "服务协议")
                        },
                        agreementStart,
                        length
                    )
                    append("和")
                    val privacyStart = length
                    append("《隐私政策》")
                    addLink(
                        LinkAnnotation.Url(PRIVACY_URL, linkStyles) {
                            openWebPage(context, PRIVACY_URL, "隐私政策")
                        },
                        privacyStart,
                        length
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Checkbox(
                    checked = agreed,
                    onCheckedChange = { agreed = it }
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = agreementText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            }

            error?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = { submitLogin() },
                enabled = !loading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("正在登录…")
                } else {
                    Text("登录")
                }
            }

            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(16.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "密码只用于这一次换令牌，不会保存在本机。",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "如果学校要求图片验证码，会弹出验证码输入框；输入后即可继续登录。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
        }
    }

    captchaImage?.let { image ->
        CaptchaDialog(
            imageBase64 = image,
            studentNumber = captchaStudent,
            onDismiss = { captchaImage = null },
            onConfirm = { code -> submitLogin(code) },
            onRefresh = {
                scope.launch {
                    captchaError = null
                    val newImage = withContext(Dispatchers.Default) {
                        WhistleAuth.fetchCaptcha(context, captchaStudent)
                    }
                    if (newImage.isNotBlank()) captchaImage = newImage
                }
            },
            error = captchaError,
            loading = loading
        )
    }
}

@Composable
private fun CaptchaDialog(
    imageBase64: String,
    studentNumber: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    onRefresh: () -> Unit,
    error: String?,
    loading: Boolean
) {
    // 图片刷新后必须清空上一次输入，否则用户会拿旧验证码反复提交。
    var code by remember(imageBase64) { mutableStateOf("") }
    val bitmap = remember(imageBase64) {
        try {
            val raw = imageBase64.substringAfter("base64,", imageBase64)
            val bytes = Base64.decode(raw, Base64.DEFAULT)
            com.zhchmmx.idutmaterial.compat.decodeBytes(bytes)
        } catch (_: Exception) {
            null
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "输入图片验证码",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "学号 $studentNumber",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = "验证码",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(88.dp)
                    )
                } else {
                    Text("验证码图片加载失败，请点「换一张」")
                }
                OutlinedTextField(
                    value = code,
                    onValueChange = { value ->
                        // 官方 PinView 没有数字过滤，验证码可能是字母+数字；
                        // 只允许数字会让用户永远输不对。
                        code = value.filter {
                            it in '0'..'9' || it in 'a'..'z' || it in 'A'..'Z'
                        }.take(4)
                    },
                    label = { Text("4 位验证码") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onRefresh, enabled = !loading) {
                        Text("换一张")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onConfirm(code) },
                        enabled = code.length == 4 && !loading
                    ) {
                        if (loading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("验证中…")
                        } else {
                            Text("验证并登录")
                        }
                    }
                }
            }
        }
    }
}
