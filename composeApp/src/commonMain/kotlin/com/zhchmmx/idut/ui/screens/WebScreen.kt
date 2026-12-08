package com.zhchmmx.idut.ui.screens

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.zhchmmx.idut.data.AuthManager
import com.zhchmmx.idut.data.LoginBus
import com.zhchmmx.idut.data.SessionRefresher
import com.zhchmmx.idut.platform.CookieBridge
import com.zhchmmx.idut.ui.LoadingBox
import com.zhchmmx.idut.ui.PlatformWebView
import com.zhchmmx.idut.ui.ScreenScaffold
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** 页面销毁后 rememberCoroutineScope 会被取消，Cookie 回写用独立作用域。 */
private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

/**
 * 内嵌校园服务网页：打开前按需续 CAS 票并注入登录 Cookie；
 * 关闭时把 WebView 里的新 Cookie（如网页登录的 CASTGC）同步回共享层。
 */
@Composable
fun WebScreen(url: String, title: String, onBack: () -> Unit) {
    var ready by remember(url) { mutableStateOf(false) }

    LaunchedEffect(url) {
        runCatching {
            SessionRefresher.ensure()
            AuthManager.injectSession()
        }
        ready = true
    }

    DisposableEffect(url) {
        onDispose {
            cleanupScope.launch {
                runCatching { CookieBridge.syncFromPlatform() }
                LoginBus.refresh()
            }
        }
    }

    ScreenScaffold(title = title, onBack = onBack) { modifier ->
        if (ready) {
            PlatformWebView(url = url, modifier = modifier.fillMaxSize())
        } else {
            LoadingBox("正在准备登录态…", modifier)
        }
    }
}