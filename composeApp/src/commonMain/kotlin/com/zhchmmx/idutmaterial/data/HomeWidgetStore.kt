package com.zhchmmx.idutmaterial.data

import com.zhchmmx.idutmaterial.compat.applicationContext
import com.zhchmmx.idutmaterial.compat.getSharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

import com.zhchmmx.idutmaterial.compat.PlatformContext as Context

/**
 * 首页小组件的尺寸。首页按 4 列网格排布，[cols]×[rows] 表示占几列几行。
 * 一行高度约 82dp，两行约 174dp，和原来的卡片高度接近。
 */
enum class WidgetSize(val cols: Int, val rows: Int, val label: String) {
    /** 半宽矮条。 */
    SMALL(2, 1, "2×1"),
    /** 半宽方块（原课表/余额卡的样子）。 */
    HALF(2, 2, "2×2"),
    /** 全宽矮条。 */
    BAR(4, 1, "4×1"),
    /** 全宽大块（原校园网卡片的样子）。 */
    FULL(4, 2, "4×2");

    /** 编辑时点尺寸按钮按这个顺序循环。 */
    fun next(): WidgetSize = when (this) {
        SMALL -> HALF
        HALF -> FULL
        FULL -> BAR
        BAR -> SMALL
    }

    companion object {
        fun fromName(name: String?): WidgetSize =
            entries.firstOrNull { it.name == name } ?: HALF
    }
}

/** 首页上的一个小组件：[id] 对应小组件目录，[size] 是用户选的尺寸。 */
data class HomeWidget(val id: String, val size: WidgetSize)

/**
 * 首页小组件的本地配置（顺序 + 尺寸 + 显隐）。
 * 没保存过时用默认三件套：课表 2×2、余额 2×2、校园网 4×2。
 * 存储格式 `id:SIZE,id:SIZE`，以后加新小组件不用改格式。
 */
object HomeWidgetStore {

    private const val PREFS = "home_widgets"
    private const val KEY = "widgets"

    const val ID_SCHEDULE = "schedule"
    const val ID_ECARD = "ecard"
    const val ID_NETWORK = "network"
    const val ID_LIBRARY = "library"

    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version

    fun defaultWidgets(): List<HomeWidget> = listOf(
        HomeWidget(ID_SCHEDULE, WidgetSize.HALF),
        HomeWidget(ID_ECARD, WidgetSize.HALF),
        HomeWidget(ID_NETWORK, WidgetSize.FULL)
    )

    fun load(context: Context): List<HomeWidget> {
        val stored = prefs(context).getString(KEY, null) ?: return defaultWidgets()
        val parsed = stored.split(',')
            .mapNotNull { token ->
                val parts = token.trim().split(':')
                val id = parts.getOrNull(0)?.trim().orEmpty()
                if (id.isBlank()) null
                else HomeWidget(id, WidgetSize.fromName(parts.getOrNull(1)?.trim()))
            }
            .distinctBy { it.id }
        // 存过空列表也是用户的决定（全删了），不回退默认。
        return parsed
    }

    fun save(context: Context, widgets: List<HomeWidget>) {
        val text = widgets.distinctBy { it.id }
            .joinToString(",") { "${it.id}:${it.size.name}" }
        prefs(context).edit().putString(KEY, text).apply()
        _version.value += 1
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, 0)
}