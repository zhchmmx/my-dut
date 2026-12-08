package com.zhchmmx.idut.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.zhchmmx.idut.data.AuthManager
import com.zhchmmx.idut.data.LoginBus
import com.zhchmmx.idut.data.WhistleAuth
import com.zhchmmx.idut.platform.decodeImageBytes
import com.zhchmmx.idut.ui.ScreenScaffold
import kotlinx.coroutines.launch
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * 账号登录：复刻官方 userLoginCas 流程。
 * 学校要求图片验证码时（60061）展示服务端下发的验证码图片。
 */
@OptIn(ExperimentalEncodingApi::class)
@Composable
fun LoginScreen(
    onBack: () -> Unit,
    onLoggedIn: () -> Unit,
    onOpenWeb: (String, String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var student by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var captchaCode by remember { mutableStateOf("") }
    var captchaImage by remember { mutableStateOf<ImageBitmap?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun decodeCaptcha(base64: String): ImageBitmap? = runCatching {
        val cleaned = base64.substringAfter("base64,", base64)
        decodeImageBytes(Base64.Mime.decode(cleaned))
    }.getOrNull()

    fun refreshCaptcha() {
        if (student.isBlank()) {
            error = "请先输入学号"
            return
        }
        scope.launch {
            loading = true
            val image = runCatching { WhistleAuth.fetchCaptcha(student) }.getOrNull().orEmpty()
            captchaImage = decodeCaptcha(image) ?: captchaImage
            loading = false
        }
    }

    fun submit() {
        if (student.isBlank() || password.isBlank()) {
            error = "请输入学号和密码"
            return
        }
        scope.launch {
            loading = true
            error = null
            try {
                val result = WhistleAuth.login(student.trim(), password, captchaCode.trim())
                AuthManager.saveWhistleSession(
                    skey = result.skey,
                    name = result.name,
                    studentNumber = result.studentNumber,
                    tgtJson = result.tgtJson,
                    verify = result.verify,
                    identity = result.identity,
                    userId = result.userId,
                    pword = result.pword,
                    skeyExpiresHours = result.skeyExpiresHours
                )
                LoginBus.refresh()
                loading = false
                onLoggedIn()
            } catch (e: WhistleAuth.CaptchaRequiredException) {
                val image = e.imageBase64.ifBlank {
                    runCatching { WhistleAuth.fetchCaptcha(student) }.getOrNull().orEmpty()
                }
                captchaImage = decodeCaptcha(image)
                captchaCode = ""
                error = "请输入图片验证码后重新提交"
                loading = false
            } catch (e: Exception) {
                error = e.message ?: "登录失败，请稍后重试"
                loading = false
            }
        }
    }

    ScreenScaffold(title = "登录", onBack = onBack) { modifier ->
        Column(
            modifier = modifier
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("大连理工大学统一身份认证", style = MaterialTheme.typography.headlineSmall)
            Text(
                "密码只用于本次登录请求，不会保存在设备上。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = student,
                onValueChange = { student = it },
                label = { Text("学号") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("密码") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )

            if (captchaImage != null) {
                Card {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            bitmap = captchaImage!!,
                            contentDescription = "验证码",
                            modifier = Modifier.height(48.dp).width(132.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        TextButton(onClick = { refreshCaptcha() }) { Text("换一张") }
                    }
                }
                OutlinedTextField(
                    value = captchaCode,
                    onValueChange = { captchaCode = it },
                    label = { Text("图片验证码") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (error != null) {
                Text(
                    error!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Button(
                onClick = { submit() },
                enabled = !loading,
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(10.dp))
                }
                Text(if (loading) "登录中…" else "登录")
            }

            OutlinedButton(
                onClick = { onOpenWeb("https://sso.dlut.edu.cn/cas/login", "网页登录") },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("改用网页登录（统一身份认证）")
            }
        }
    }
}