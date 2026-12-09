package com.zhchmmx.idutmaterial.compat

actual fun openWebPage(
    context: PlatformContext,
    url: String,
    title: String,
    desktop: Boolean,
    weishao: Boolean,
    thenUrl: String?,
    thenMatch: String?
) {
    com.zhchmmx.idutmaterial.openWeb(context, url, title, desktop, weishao, thenUrl, thenMatch)
}
