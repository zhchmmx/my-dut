package com.zhchmmx.idut.platform

/** 同步入口触发异步平台 Cookie 清理（org.json 替身 CookieManager 用）。 */
expect object CookieCleanup {
    fun request()
}