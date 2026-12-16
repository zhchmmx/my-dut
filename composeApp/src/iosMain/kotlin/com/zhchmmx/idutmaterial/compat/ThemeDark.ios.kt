package com.zhchmmx.idutmaterial.compat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.LocalSystemTheme
import androidx.compose.ui.SystemTheme

@Suppress("DEPRECATION")
@OptIn(InternalComposeUiApi::class)
@Composable
actual fun ProvideAppDarkTheme(dark: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalSystemTheme provides if (dark) SystemTheme.Dark else SystemTheme.Light,
        content = content
    )
}
