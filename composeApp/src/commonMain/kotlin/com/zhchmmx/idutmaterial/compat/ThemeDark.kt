package com.zhchmmx.idutmaterial.compat

import androidx.compose.runtime.Composable

/**
 * 让这段 Compose 内容里的 isSystemInDarkTheme() 返回应用自己选的亮/暗，
 * 而不是系统的夜间模式。
 *
 * Prismal 的组件（底部 Tab、开关、滑块、进度条、菜单项）内部都用 isSystemInDarkTheme()
 * 决定亮暗配色；应用内「主题模式」和系统不一致时（比如系统深色、应用亮色），
 * 这些组件就会保持深色。这里把系统暗色信号覆盖成应用的选择。
 */
@Composable
expect fun ProvideAppDarkTheme(dark: Boolean, content: @Composable () -> Unit)
