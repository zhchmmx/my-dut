package com.zhchmmx.idut.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.zhchmmx.idut.util.Prefs

/** 强调色预设与深色模式（自 Android 版 Appearance 简化移植，双端一致）。 */
object Appearance {

    private val prefs = Prefs("appearance")

    val accents: List<Pair<String, Color>> = listOf(
        "大工蓝" to Color(0xFF1565C0),
        "玉兰紫" to Color(0xFF6750A4),
        "松石绿" to Color(0xFF00696D),
        "海棠红" to Color(0xFFB3261E),
        "银杏黄" to Color(0xFF8B5000),
        "石墨灰" to Color(0xFF455A64)
    )

    fun accentIndex(): Int =
        prefs.getString("accent", null)?.toIntOrNull()?.coerceIn(0, accents.size - 1) ?: 0

    fun setAccentIndex(index: Int) {
        prefs.edit().putString("accent", index.toString()).apply()
    }

    /** system / light / dark */
    fun darkMode(): String = prefs.getString("dark_mode", null) ?: "system"

    fun setDarkMode(mode: String) {
        prefs.edit().putString("dark_mode", mode).apply()
    }
}

@Composable
fun IDUTTheme(
    accent: Color,
    darkMode: String,
    content: @Composable () -> Unit
) {
    val dark = when (darkMode) {
        "light" -> false
        "dark" -> true
        else -> isSystemInDarkTheme()
    }
    val scheme = if (dark) {
        darkColorScheme(
            primary = accent.lighten(0.55f),
            secondary = accent.lighten(0.4f),
            tertiary = accent.lighten(0.25f)
        )
    } else {
        lightColorScheme(
            primary = accent,
            secondary = accent.lighten(0.2f),
            tertiary = accent.lighten(0.35f)
        )
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

private fun Color.lighten(factor: Float): Color = Color(
    red = red + (1f - red) * factor,
    green = green + (1f - green) * factor,
    blue = blue + (1f - blue) * factor,
    alpha = alpha
)

/** 课表课程配色（按课程名哈希取色，双端一致）。 */
val coursePalette = listOf(
    Color(0xFF1565C0), Color(0xFF00696D), Color(0xFF6750A4),
    Color(0xFFB3261E), Color(0xFF8B5000), Color(0xFF2E7D32),
    Color(0xFFAD1457), Color(0xFF4527A0), Color(0xFF00838F)
)

fun courseColor(name: String): Color {
    var hash = 0
    for (c in name) hash = hash * 31 + c.code
    val index = ((hash % coursePalette.size) + coursePalette.size) % coursePalette.size
    return coursePalette[index]
}