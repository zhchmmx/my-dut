package com.zhchmmx.idut.platform

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

actual object CookieCleanup {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    actual fun request() {
        scope.launch { CookieBridge.clearAll() }
    }
}