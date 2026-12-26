package com.zhchmmx.idut.platform

import com.zhchmmx.idutmaterial.data.WidgetBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

actual object CookieCleanup {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    actual fun request() {
        // 退出时 Cookie 尚未异步清除，不能再根据旧会话推断登录状态。
        WidgetBridge.clearSharedData()
        scope.launch { CookieBridge.clearAll() }
    }
}