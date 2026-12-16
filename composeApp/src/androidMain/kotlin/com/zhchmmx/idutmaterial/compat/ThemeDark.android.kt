package com.zhchmmx.idutmaterial.compat

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration

@Composable
actual fun ProvideAppDarkTheme(dark: Boolean, content: @Composable () -> Unit) {
    val current = LocalConfiguration.current
    val forced = remember(current, dark) {
        Configuration(current).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
                if (dark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
        }
    }
    CompositionLocalProvider(LocalConfiguration provides forced, content = content)
}
