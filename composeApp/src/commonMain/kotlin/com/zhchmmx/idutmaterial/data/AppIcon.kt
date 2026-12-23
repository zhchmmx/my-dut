package com.zhchmmx.idutmaterial.data

import com.zhchmmx.idutmaterial.compat.PlatformContext

enum class AppIconStyle(val key: String, val label: String) {
    Glyph("glyph", "工字形"),
    Emblem("emblem", "校徽")
}

enum class AppIconColor(val key: String, val label: String, val argb: Long) {
    Blue("blue", "经典蓝", 0xFF0056A6),
    Teal("teal", "青碧", 0xFF0E7490),
    Green("green", "森绿", 0xFF2E7D32),
    Purple("purple", "暮紫", 0xFF6D4C9F),
    Orange("orange", "暖橙", 0xFFC05621),
    Red("red", "绯红", 0xFFB43A3A),
    Pink("pink", "樱粉", 0xFFB04A7A),
    Slate("slate", "石墨", 0xFF37474F)
}

data class AppIconChoice(
    val style: AppIconStyle = AppIconStyle.Glyph,
    val color: AppIconColor = AppIconColor.Blue
) {
    val storageKey: String get() = "${style.key}_${color.key}"
}

fun AppIconStyle.pascalKey(): String = when (this) {
    AppIconStyle.Glyph -> "Glyph"
    AppIconStyle.Emblem -> "Emblem"
}

fun AppIconColor.pascalKey(): String = when (this) {
    AppIconColor.Blue -> "Blue"
    AppIconColor.Teal -> "Teal"
    AppIconColor.Green -> "Green"
    AppIconColor.Purple -> "Purple"
    AppIconColor.Orange -> "Orange"
    AppIconColor.Red -> "Red"
    AppIconColor.Pink -> "Pink"
    AppIconColor.Slate -> "Slate"
}

expect object AppIconService {
    fun current(context: PlatformContext): AppIconChoice
    fun apply(context: PlatformContext, choice: AppIconChoice, onResult: (Boolean) -> Unit)
}
