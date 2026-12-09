package com.zhchmmx.idutmaterial.compat

/**
 * 挂起直到界面首帧真正绘制完成。
 *
 * 原版在 Activity 里同步做 CookieManager/WebView 初始化，冷启动时会把首帧拖住
 * （Android 12+ 表现为一直停在系统启动页）。迁到 KMP 后这些初始化统一挪到
 * 首帧之后执行，这里提供跨平台的「等首帧」原语。
 */
expect suspend fun awaitFirstFrame()