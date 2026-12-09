package com.zhchmmx.idutmaterial.compat

import androidx.compose.runtime.ProvidableCompositionLocal

/**
 * 原工程到处传 android.content.Context。KMP 下用 expect class 占位：
 * Android 侧就是 Context 本身（typealias），iOS 侧是一个空壳单例，
 * 这样原版 UI/数据代码里的 context 参数可以原样保留。
 */
expect abstract class PlatformContext

expect val LocalContext: ProvidableCompositionLocal<PlatformContext>

expect val PlatformContext.applicationContext: PlatformContext

/** 原版把 Context 强转 ComponentActivity 来挂隐藏 WebView；这里统一成 WebHost。 */
expect class WebHost

expect fun webHostOrNull(context: PlatformContext): WebHost?
/** 取一个平台 Context（无宿主页面时用，例如隐藏 WebView 读数据）。 */
expect fun platformContext(): PlatformContext
