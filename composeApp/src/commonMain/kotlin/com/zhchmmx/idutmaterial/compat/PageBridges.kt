package com.zhchmmx.idutmaterial.compat

/** 打开网页页（Android=WebActivity，iOS=共享 WebView 路由）。 */
expect fun openWebPage(
    context: PlatformContext,
    url: String,
    title: String,
    desktop: Boolean = false,
    weishao: Boolean = false,
    thenUrl: String? = null,
    thenMatch: String? = null
)
