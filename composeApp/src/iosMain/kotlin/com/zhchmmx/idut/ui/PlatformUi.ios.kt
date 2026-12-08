package com.zhchmmx.idut.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.interop.UIKitView
import kotlinx.cinterop.ExperimentalForeignApi
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSURL
import platform.Foundation.NSURLRequest
import platform.WebKit.WKWebView
import platform.WebKit.WKWebViewConfiguration
import platform.WebKit.WKWebsiteDataStore

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    // iOS 无系统返回键，界面顶部提供返回按钮。
}

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun PlatformWebView(url: String, modifier: Modifier) {
    val request = remember(url) {
        NSURL.URLWithString(url)?.let { NSURLRequest.requestWithURL(it) }
    }
    UIKitView(
        modifier = modifier,
        factory = {
            val configuration = WKWebViewConfiguration()
            configuration.websiteDataStore = WKWebsiteDataStore.defaultDataStore()
            WKWebView(frame = CGRectMake(0.0, 0.0, 0.0, 0.0), configuration = configuration).apply {
                allowsBackForwardNavigationGestures = true
                request?.let { loadRequest(it) }
            }
        },
        update = { view ->
            if (view.URL?.absoluteString != url) {
                request?.let { view.loadRequest(it) }
            }
        }
    )
}