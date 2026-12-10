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
    com.zhchmmx.idutmaterial.data.AuthManager.injectSession(context)
    com.zhchmmx.idutmaterial.ui.IosNavHub.pushWeb(
        url = url,
        title = title,
        desktop = desktop,
        weishao = weishao,
        thenUrl = thenUrl,
        thenMatch = thenMatch
    )
}
