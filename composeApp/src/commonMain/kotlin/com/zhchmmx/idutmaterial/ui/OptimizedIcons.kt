package com.zhchmmx.idutmaterial.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.LocalLibrary
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.vector.ImageVector
import com.zhchmmx.idutmaterial.compat.LocalContext
import com.zhchmmx.idutmaterial.data.AppSettings

/**
 * 默认加进服务列表和首页常用服务的五个学校服务，统一换成项目图标库里的图标。
 *
 * 学校下发的原版图标风格各异，和自建模块摆在一起很跳；这里按服务名匹配，
 * 匹配不上的服务仍然用原版图标，所以设置里写的是「仅部分服务有优化图标」。
 */
object OptimizedIcons {

    private val byName: List<Pair<String, ImageVector>> = listOf(
        "智慧学工" to Icons.Outlined.Groups,
        "图书借阅" to Icons.Outlined.MenuBook,
        "活动报名" to Icons.Outlined.EventAvailable,
        "智慧图书馆" to Icons.Outlined.LocalLibrary,
        "办事大厅" to Icons.Outlined.AccountBalance
    )

    fun forName(name: String): ImageVector? {
        val normalized = normalize(name)
        if (normalized.isBlank()) return null
        return byName.firstOrNull { normalized.contains(normalize(it.first)) }?.second
    }

    /** 和默认入口的匹配规则保持一致：忽略空格、统一括号。 */
    private fun normalize(value: String): String =
        value.replace(" ", "")
            .replace("（", "(")
            .replace("）", ")")
            .trim()
}

/** 开关打开、且这个服务有优化图标时返回图标；否则返回 null，继续用原版图标。 */
@Composable
fun rememberOptimizedIcon(name: String): ImageVector? {
    val context = LocalContext.current
    val enabled by remember(context) { AppSettings.optimizedIconsFlow(context) }.collectAsState()
    return if (enabled) OptimizedIcons.forName(name) else null
}
