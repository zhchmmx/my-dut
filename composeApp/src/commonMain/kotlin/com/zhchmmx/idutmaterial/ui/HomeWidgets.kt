package com.zhchmmx.idutmaterial.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zhchmmx.idutmaterial.data.HomeWidget
import com.zhchmmx.idutmaterial.data.HomeWidgetStore
import com.zhchmmx.idutmaterial.data.NetworkRepository
import com.zhchmmx.idutmaterial.data.WidgetSize
import com.zhchmmx.idutmaterial.ui.glass.Card
import com.zhchmmx.idutmaterial.ui.glass.CardDefaults
import com.zhchmmx.idutmaterial.ui.glass.Surface
import com.zhchmmx.idutmaterial.ui.glass.TextButton

/** 一行网格的高度；两行加间距约 174dp，和旧卡片一致。 */
private val WidgetRowUnit = 82.dp
private val WidgetGap = 10.dp

/** 小组件目录：以后加新组件往这里添一条即可。 */
data class WidgetDef(val id: String, val name: String, val icon: ImageVector)

val homeWidgetDefs = listOf(
    WidgetDef(HomeWidgetStore.ID_SCHEDULE, "今日课程", Icons.Outlined.CalendarMonth),
    WidgetDef(HomeWidgetStore.ID_ECARD, "玉兰卡余额", Icons.Outlined.CreditCard),
    WidgetDef(HomeWidgetStore.ID_NETWORK, "校园网流量", Icons.Outlined.Wifi)
)

private fun widgetHeight(size: WidgetSize) =
    WidgetRowUnit * size.rows + WidgetGap * (size.rows - 1)

/**
 * 首页小组件网格：4 列，按配置顺序贪心装箱成行。
 * 编辑模式下每个组件带删除、尺寸循环、左右移动按钮，点击不再跳转。
 */
@Composable
fun HomeWidgetGrid(
    widgets: List<HomeWidget>,
    editMode: Boolean,
    agenda: TodayCourse,
    balance: String?,
    balanceHint: String,
    networkStatus: NetworkRepository.Status?,
    networkHint: String,
    onOpenSchedule: () -> Unit,
    onOpenExam: () -> Unit,
    onOpenEcard: () -> Unit,
    onOpenNetwork: () -> Unit,
    onResize: (String) -> Unit,
    onRemove: (String) -> Unit,
    onMove: (String, Int) -> Unit
) {
    if (widgets.isEmpty()) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(18.dp)) {
                Text("首页还没有小组件", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "点下面的「添加小组件」把课表、余额、校园网放回来。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    // 贪心装箱：顺序不变，放不下就换行。
    val rows = mutableListOf<MutableList<HomeWidget>>()
    widgets.forEach { w ->
        val size = w.size
        val last = rows.lastOrNull()
        if (last != null && last.sumOf { it.size.cols } + size.cols <= 4) {
            last += w
        } else {
            rows += mutableListOf(w)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(WidgetGap)) {
        rows.forEach { row ->
            val height = widgetHeight(row.maxOf { it.size })
            Row(
                modifier = Modifier.fillMaxWidth().height(height),
                horizontalArrangement = Arrangement.spacedBy(WidgetGap)
            ) {
                row.forEach { w ->
                    val def = homeWidgetDefs.firstOrNull { it.id == w.id } ?: return@forEach
                    Box(modifier = Modifier.weight(w.size.cols.toFloat())) {
                        WidgetContent(
                            def = def,
                            size = w.size,
                            agenda = agenda,
                            balance = balance,
                            balanceHint = balanceHint,
                            networkStatus = networkStatus,
                            networkHint = networkHint,
                            onOpenSchedule = onOpenSchedule,
                            onOpenExam = onOpenExam,
                            onOpenEcard = onOpenEcard,
                            onOpenNetwork = onOpenNetwork,
                            interactive = !editMode
                        )
                        if (editMode) {
                            WidgetEditOverlay(
                                size = w.size,
                                canMoveLeft = widgets.indexOf(w) > 0,
                                canMoveRight = widgets.indexOf(w) < widgets.lastIndex,
                                onRemove = { onRemove(w.id) },
                                onResize = { onResize(w.id) },
                                onMoveLeft = { onMove(w.id, -1) },
                                onMoveRight = { onMove(w.id, 1) }
                            )
                        }
                    }
                }
                // 行没填满时补空位，保持半宽组件只占一半。
                val used = row.sumOf { it.size.cols }
                if (used < 4) Spacer(Modifier.weight((4 - used).toFloat()))
            }
        }
    }
}

@Composable
private fun WidgetContent(
    def: WidgetDef,
    size: WidgetSize,
    agenda: TodayCourse,
    balance: String?,
    balanceHint: String,
    networkStatus: NetworkRepository.Status?,
    networkHint: String,
    onOpenSchedule: () -> Unit,
    onOpenExam: () -> Unit,
    onOpenEcard: () -> Unit,
    onOpenNetwork: () -> Unit,
    interactive: Boolean
) {
    when (def.id) {
        HomeWidgetStore.ID_SCHEDULE -> InfoWidget(
            icon = def.icon,
            label = agenda.label,
            title = agenda.title,
            detail = agenda.detail,
            badge = agenda.badge,
            emphasized = agenda.running || agenda.isExam,
            size = size,
            onClick = if (!interactive) ({}) else if (agenda.isExam) onOpenExam else onOpenSchedule
        )
        HomeWidgetStore.ID_ECARD -> InfoWidget(
            icon = def.icon,
            label = "玉兰卡余额",
            title = balance?.let { "¥$it" } ?: "—",
            detail = if (balance != null) "点击查看流水" else balanceHint,
            badge = null,
            emphasized = false,
            size = size,
            onClick = if (interactive) onOpenEcard else ({})
        )
        HomeWidgetStore.ID_NETWORK -> NetworkWidget(
            status = networkStatus,
            hint = networkHint,
            size = size,
            onClick = if (interactive) onOpenNetwork else ({})
        )
    }
}

/** 课表 / 余额这类「图标 + 标签 + 主值 + 说明」的通用组件，按尺寸自适应。 */
@Composable
private fun InfoWidget(
    icon: ImageVector,
    label: String,
    title: String,
    detail: String,
    badge: String?,
    emphasized: Boolean,
    size: WidgetSize,
    onClick: () -> Unit
) {
    val container = if (emphasized) MaterialTheme.colorScheme.primaryContainer
    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
    val onContainer = if (emphasized) MaterialTheme.colorScheme.onPrimaryContainer
    else MaterialTheme.colorScheme.onSurface
    val muted = if (emphasized) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
    else MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = container,
        modifier = Modifier.fillMaxSize(),
        onClick = onClick
    ) {
        if (size.rows >= 2) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (emphasized) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(label, style = MaterialTheme.typography.labelMedium, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = onContainer, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Text(detail, style = MaterialTheme.typography.labelSmall, color = muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (!badge.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (emphasized) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.10f)
                        else MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                    ) {
                        Text(
                            badge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (emphasized) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(label, style = MaterialTheme.typography.labelSmall, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = onContainer, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (size.cols >= 4) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        detail,
                        style = MaterialTheme.typography.labelSmall,
                        color = muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

/** 校园网组件：全宽用横排，半宽用竖排，矮条只留主值。 */
@Composable
private fun NetworkWidget(
    status: NetworkRepository.Status?,
    hint: String,
    size: WidgetSize,
    onClick: () -> Unit
) {
    val title = status?.let {
        if (it.totalBytes > 0L) "剩余 ${NetworkUnit.GB.format(it.remainingBytes)}"
        else "已用 ${NetworkUnit.GB.format(it.usedBytes)}"
    } ?: hint
    val detail = status?.let {
        val feeText = it.feeDisplayText()
        if (it.totalBytes > 0L) "已用 ${NetworkUnit.GB.format(it.usedBytes)} · 网费 $feeText"
        else "网费 $feeText"
    } ?: "点一下查看详情"

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        modifier = Modifier.fillMaxSize(),
        onClick = onClick
    ) {
        if (size.cols >= 4) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NetworkIconBubble()
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("校园网流量", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(3.dp))
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (size.rows >= 2) {
                        Spacer(Modifier.height(2.dp))
                        Text(detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
        } else {
            Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Wifi, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("校园网流量", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = if (size.rows >= 2) 2 else 1, overflow = TextOverflow.Ellipsis)
                if (size.rows >= 2) {
                    Spacer(Modifier.height(4.dp))
                    Text(detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun NetworkIconBubble() {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
    ) {
        Icon(
            imageVector = Icons.Outlined.Wifi,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(10.dp).size(20.dp)
        )
    }
}

/** 编辑模式覆盖层：右上删除、右下尺寸循环、左下左右移动。 */
@Composable
private fun WidgetEditOverlay(
    size: WidgetSize,
    canMoveLeft: Boolean,
    canMoveRight: Boolean,
    onRemove: () -> Unit,
    onResize: () -> Unit,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        EditChip(
            onClick = onRemove,
            modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
        ) {
            Icon(Icons.Outlined.Close, contentDescription = "移除", modifier = Modifier.size(14.dp))
        }
        EditChip(
            onClick = onResize,
            modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp)
        ) {
            Text(size.label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
        }
        Row(
            modifier = Modifier.align(Alignment.BottomStart).padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (canMoveLeft) {
                EditChip(onClick = onMoveLeft) {
                    Icon(Icons.Outlined.ChevronLeft, contentDescription = "前移", modifier = Modifier.size(14.dp))
                }
            }
            if (canMoveRight) {
                EditChip(onClick = onMoveRight) {
                    Icon(Icons.Outlined.ChevronRight, contentDescription = "后移", modifier = Modifier.size(14.dp))
                }
            }
        }
    }
}

@Composable
private fun EditChip(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        shadowElevation = 2.dp,
        modifier = modifier,
        onClick = onClick
    ) {
        Box(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp), contentAlignment = Alignment.Center) {
            content()
        }
    }
}

/** 编辑模式下的「添加小组件」面板：列出还没放上首页的组件。 */
@Composable
fun AddWidgetPanel(
    widgets: List<HomeWidget>,
    onAdd: (String) -> Unit
) {
    val placed = widgets.map { it.id }.toSet()
    val available = homeWidgetDefs.filter { it.id !in placed }
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("添加小组件", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            if (available.isEmpty()) {
                Text(
                    "小组件都在首页了。点组件上的尺寸可以换大小，左右箭头调顺序，叉号移除。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    "点组件上的尺寸换大小，左右箭头调顺序，叉号移除。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                available.forEach { def ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(def.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(def.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        TextButton(onClick = { onAdd(def.id) }) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("添加")
                        }
                    }
                }
            }
        }
    }
}