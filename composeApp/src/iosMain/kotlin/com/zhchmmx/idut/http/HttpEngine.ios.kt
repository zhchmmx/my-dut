package com.zhchmmx.idut.http

import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin

actual fun createHttpClient(): HttpClient = HttpClient(Darwin) {
    applyHttpDefaults()
    engine {
        // iOS 上 WKWebView 和 NSURLSession 是两套 Cookie 库，系统不会同步。
        // 我们自己在请求头里拼 WK 那一份，NSURLSession 若再自动附加一份旧的，
        // 平台会收到两个同名 Session Cookie，直接判成会话无效（登录已过期）。
        // Android 的 OkHttp 本来就没有 CookieJar，关掉这个才和安卓一致。
        configureRequest { setHTTPShouldHandleCookies(false) }
    }
}
