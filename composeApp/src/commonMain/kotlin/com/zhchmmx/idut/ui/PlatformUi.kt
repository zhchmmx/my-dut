package com.zhchmmx.idut.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Android=activity BackHandler；iOS 用界面返回按钮，无系统返回键。 */
@Composable
expect fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit)

/** 内嵌网页：Android=WebView，iOS=WKWebView。Cookie 已由共享层注入。 */
@Composable
expect fun PlatformWebView(url: String, modifier: Modifier = Modifier)