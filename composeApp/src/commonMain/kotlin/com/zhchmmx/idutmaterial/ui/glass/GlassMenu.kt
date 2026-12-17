package com.zhchmmx.idutmaterial.ui.glass

import androidx.compose.material3.DropdownMenu as M3DropdownMenu
import androidx.compose.material3.DropdownMenuItem as M3DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.styropyr0.prismal.components.PrismalGlassMenu
import com.styropyr0.prismal.components.PrismalGlassMenuItem

/** 三点菜单里的一项。 */
data class AppMenuItem(
    val text: String,
    val icon: ImageVector? = null,
    val enabled: Boolean = true,
    val onClick: () -> Unit
)

/**
 * 三点菜单：Material 模式用 M3 下拉菜单，玻璃模式用 Prismal 的玻璃菜单
 * （从锚点位置放大成面板）。
 *
 * [anchorBounds] 由锚点上的 `Modifier.prismalMenuAnchor { }` 给出，玻璃模式才会用到。
 */
@Composable
fun AppMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    anchorBounds: Rect,
    items: List<AppMenuItem>
) {
    val gc = LocalGlassColors.current
    if (gc == null) {
        M3DropdownMenu(expanded = expanded, onDismissRequest = onDismissRequest) {
            items.forEach { item ->
                M3DropdownMenuItem(
                    text = { Text(item.text) },
                    enabled = item.enabled,
                    leadingIcon = item.icon?.let { icon -> { Icon(icon, contentDescription = null) } },
                    onClick = {
                        onDismissRequest()
                        item.onClick()
                    }
                )
            }
        }
        return
    }
    PrismalGlassMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        anchorBounds = anchorBounds,
        backdrop = LocalGlassBackdrop.current,
        width = 200.dp
    ) {
        items.forEach { item ->
            PrismalGlassMenuItem(
                text = item.text,
                enabled = item.enabled,
                leadingIcon = item.icon?.let { icon -> { Icon(icon, contentDescription = null) } },
                onClick = {
                    onDismissRequest()
                    item.onClick()
                }
            )
        }
    }
}
