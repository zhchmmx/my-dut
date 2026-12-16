package com.zhchmmx.idutmaterial.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Refresh
import com.zhchmmx.idutmaterial.ui.theme.AppButton
import com.zhchmmx.idutmaterial.ui.theme.AppCard
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import com.zhchmmx.idutmaterial.ui.theme.AppIconButton
import androidx.compose.material3.MaterialTheme
import com.zhchmmx.idutmaterial.ui.theme.AppOutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import com.zhchmmx.idutmaterial.ui.theme.AppTopBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.zhchmmx.idutmaterial.compat.LocalContext
import com.zhchmmx.idutmaterial.compat.openWebPage
import com.zhchmmx.idutmaterial.data.AuthManager
import com.zhchmmx.idutmaterial.data.SchoolAppRepository
import com.zhchmmx.idutmaterial.data.SportsPlatform
import kotlinx.coroutines.withTimeoutOrNull
import com.zhchmmx.idutmaterial.ui.theme.appWindowColor

/** 智慧学工：与原版 SmartXuegongActivity 相同的解析-跳转流程与界面。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartXuegongHost(navigator: Navigator, onBack: () -> Unit) {
    val context = LocalContext.current
    var retryKey by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var needLogin by remember { mutableStateOf(false) }

    LaunchedEffect(retryKey) {
        val verify = AuthManager.verify(context)?.takeIf { it.isNotBlank() }
        if (!AuthManager.isLoggedIn(context)) {
            loading = false
            needLogin = true
            error = "请先登录后再打开智慧学工。"
            return@LaunchedEffect
        }
        if (verify.isNullOrBlank()) {
            loading = false
            needLogin = true
            error = "当前网页登录态拿不到智慧学工入口，请使用账号密码登录后再试。"
            return@LaunchedEffect
        }
        loading = true
        error = null
        needLogin = false
        val entry = withTimeoutOrNull(30_000L) {
            SchoolAppRepository.resolve(
                context = context,
                keywords = listOf("智慧学工", "学工"),
                cacheKey = "smart_xuegong",
                force = retryKey > 0
            )
        }
        if (entry == null) {
            loading = false
            error = "暂时没有拿到智慧学工入口，请稍后重试。"
            return@LaunchedEffect
        }
        val url = SportsPlatform.officialUrl(entry.url, entry.type, AuthManager.verify(context))
        AuthManager.injectSession(context)
        openWebPage(context, url, "智慧学工", false)
        onBack()
    }

    Scaffold(
        containerColor = appWindowColor(),
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            AppTopBar(
                title = { Text("智慧学工") },
                navigationIcon = {
                    AppIconButton(onClick = onBack) {
                        Icon(Icons.Outlined.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 28.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (loading) {
                CircularProgressIndicator()
                Spacer(Modifier.height(18.dp))
                Text(
                    text = "正在获取学校入口…",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium
                )
            } else {
                AppCard(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = error ?: "暂时无法打开智慧学工。",
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
                if (needLogin) {
                    AppButton(onClick = { navigator.openLogin() }) { Text("去登录") }
                    Spacer(Modifier.height(10.dp))
                }
                AppOutlinedButton(onClick = { retryKey += 1 }) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null)
                    Spacer(Modifier.size(6.dp))
                    Text("重新获取")
                }
            }
        }
    }
}