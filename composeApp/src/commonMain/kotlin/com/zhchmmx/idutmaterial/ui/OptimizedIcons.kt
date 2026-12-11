package com.zhchmmx.idutmaterial.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.vector.ImageVector
import com.zhchmmx.idutmaterial.compat.LocalContext
import com.zhchmmx.idutmaterial.data.AppSettings
import com.zhchmmx.idutmaterial.data.DEFAULT_OFFICIAL_SERVICES

/**
 * 默认加进服务列表和首页常用服务的学校服务，统一换成项目图标库里的图标。
 *
 * 学校下发的原版图标风格各异，和自建模块摆在一起很跳；这里按服务名匹配，
 * 匹配不上的服务仍然用原版图标，所以设置里写的是「仅部分服务有优化图标」。
 * 匹配规则和默认入口共用同一份 [DEFAULT_OFFICIAL_SERVICES]，不会各写一套。
 */
object OptimizedIcons {

    fun forName(name: String): ImageVector? =
        DEFAULT_OFFICIAL_SERVICES.firstOrNull { it.matches(name) }?.icon
}

/** 开关打开、且这个服务有优化图标时返回图标；否则返回 null，继续用原版图标。 */
@Composable
fun rememberOptimizedIcon(name: String): ImageVector? {
    val context = LocalContext.current
    val enabled by remember(context) { AppSettings.optimizedIconsFlow(context) }.collectAsState()
    return if (enabled) OptimizedIcons.forName(name) else null
}
