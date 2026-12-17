package com.zhchmmx.idutmaterial.ui

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zhchmmx.idutmaterial.data.HomeWidget
import com.zhchmmx.idutmaterial.data.HomeWidgetStore
import com.zhchmmx.idutmaterial.data.NetworkRepository
import com.zhchmmx.idutmaterial.data.WidgetSize
import com.zhchmmx.idutmaterial.ui.glass.Card
import com.zhchmmx.idutmaterial.ui.glass.CardDefaults
import com.zhchmmx.idutmaterial.ui.glass.ModalBottomSheet
import com.zhchmmx.idutmaterial.ui.glass.Surface
import com.zhchmmx.idutmaterial.ui.glass.TextButton
import com.zhchmmx.idutmaterial.ui.glass.rememberModalBottomSheetState
import kotlin.math.abs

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
 * 编辑模式下每个组件带移除、尺寸循环按钮，长按可拖动换位置。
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
    onReorder: (List<String>) -> Unit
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
                    "点「小组件」右边的 + 把课表、余额、校园网放回来。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    val bounds = remember { mutableStateMapOf<String, Rect>() }
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    val haptic = LocalHapticFeedback.current
    val latestWidgets = rememberUpdatedState(widgets)
    val latestOnReorder = rememberUpdatedState(onReorder)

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
                    val isDragging = draggingId == w.id
                    Box(
                        modifier = Modifier
                            .weight(w.size.cols.toFloat())
                            .fillMaxSize()
                            .then(
                                if (isDragging) {
                                    Modifier
                                        .graphicsLayer {
                                            translationX = dragOffset.x
                                            translationY = dragOffset.y
                                            scaleX = 1.04f
                                            scaleY = 1.04f
                                        }
                                        .shadow(12.dp, RoundedCornerShape(22.dp))
                                } else {
                                    Modifier
                                }
                            )
                            .onGloballyPositioned { coords ->
                                if (draggingId == null) bounds[w.id] = coords.boundsInRoot()
                            }
                    ) {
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
                            // 长按拖动：松手时按落点找目标位置。
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pointerInput(w.id, widgets) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                draggingId = w.id
                                                dragOffset = Offset.Zero
                                            },
                                            onDrag = { change, amount ->
                                                change.consume()
                                                dragOffset += amount
                                            },
                                            onDragEnd = {
                                                val from = w.id
                                                val offset = dragOffset
                                                val startRect = bounds[from]
                                                draggingId = null
                                                dragOffset = Offset.Zero
                                                if (startRect != null) {
                                                    val center = startRect.center + offset
                                                    val others = latestWidgets.value.filter { it.id != from }
                                                    val target = others.minByOrNull { other ->
                                                        val r = bounds[other.id] ?: return@minByOrNull Float.MAX_VALUE
                                                        abs(r.center.x - center.x) + abs(r.center.y - center.y)
                                                    }
                                                    if (target != null) {
                                                        val ids = latestWidgets.value.map { it.id }.toMutableList()
                                                        val fromIndex = ids.indexOf(from)
                                                        val targetIndex = latestWidgets.value.indexOfFirst { it.id == target.id }
                                                        if (fromIndex >= 0 && targetIndex >= 0 && fromIndex != targetIndex) {
                                                            ids.removeAt(fromIndex)
                                                            ids.add(targetIndex, from)
                                                            latestOnReorder.value(ids)
                                                        }
                                                    }
                                                }
                                            },
                                            onDragCancel = {
                                                draggingId = null
                                                dragOffset = Offset.Zero
                                            }
                                        )
                                    }
                            )
                            WidgetEditOverlay(
                                size = w.size,
                                onRemove = { onRemove(w.id) },
                                onResize = { onResize(w.id) }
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
    val noop: () -> Unit = {}
    when (def.id) {
        HomeWidgetStore.ID_SCHEDULE -> WidgetCard(
            icon = def.icon,
            label = agenda.label,
            title = agenda.title,
            detail = agenda.detail,
            emphasized = agenda.running || agenda.isExam,
            size = size,
            onClick = when {
                !interactive -> noop
                agenda.isExam -> onOpenExam
                else -> onOpenSchedule
            }
        )
        HomeWidgetStore.ID_ECARD -> WidgetCard(
            icon = def.icon,
            label = "玉兰卡余额",
            title = balance?.let { "¥$it" } ?: "—",
            detail = if (balance != null) "点击查看流水" else balanceHint,
            emphasized = false,
            size = size,
            onClick = if (interactive) onOpenEcard else noop
        )
        HomeWidgetStore.ID_NETWORK -> WidgetCard(
            icon = def.icon,
            label = "校园网流量",
            title = networkStatus?.let {
                if (it.totalBytes > 0L) "剩余 ${NetworkUnit.GB.format(it.remainingBytes)}"
                else "已用 ${NetworkUnit.GB.format(it.usedBytes)}"
            } ?: networkHint,
            detail = networkStatus?.let {
                val feeText = it.feeDisplayText()
                if (it.totalBytes > 0L) "已用 ${NetworkUnit.GB.format(it.usedBytes)} · 网费 $feeText"
                else "网费 $feeText"
            } ?: "点一下查看详情",
            emphasized = false,
            size = size,
            onClick = if (interactive) onOpenNetwork else noop
        )
    }
}

/**
 * 三个小组件统一的卡片样式（和原校园网卡片一致）：
 * 左边图标气泡，中间「标签 / 主值 / 说明」，全宽时右边带箭头。
 */
@Composable
private fun WidgetCard(
    icon: ImageVector,
    label: String,
    title: String,
    detail: String,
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
    val accent = if (emphasized) MaterialTheme.colorScheme.onPrimaryContainer
    else MaterialTheme.colorScheme.primary
    val compact = size.cols < 4

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = container,
        modifier = Modifier.fillMaxSize(),
        onClick = onClick
    ) {
        when {
            // 2×2：竖排，图标和标签在上，主值放大占中间，说明压在底部。
            size.rows >= 2 && compact -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = CircleShape, color = accent.copy(alpha = 0.10f)) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.padding(9.dp).size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = onContainer,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = detail,
                    style = MaterialTheme.typography.labelSmall,
                    color = muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            // 4×2：横排但放大，图标更大、主标题用大字号，右侧箭头。
            size.rows >= 2 -> Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(shape = CircleShape, color = accent.copy(alpha = 0.10f)) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.padding(13.dp).size(26.dp)
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = onContainer,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = muted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(10.dp))
                Icon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = null,
                    tint = muted,
                    modifier = Modifier.size(22.dp)
                )
            }
            // 2×1 / 4×1：原来的横排样式。
            else -> Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = if (compact) 12.dp else 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.10f)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier
                            .padding(if (compact) 8.dp else 10.dp)
                            .size(if (compact) 18.dp else 20.dp)
                    )
                }
                Spacer(Modifier.width(if (compact) 10.dp else 12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = title,
                        style = if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = onContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!compact) {
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = muted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

/** 编辑模式覆盖层：右上移除，右下尺寸循环。 */
@Composable
private fun WidgetEditOverlay(
    size: WidgetSize,
    onRemove: () -> Unit,
    onResize: () -> Unit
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

/** 小组件选择抽屉：从底部弹出，列出全部小组件，已添加的置灰标记。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WidgetPickerSheet(
    widgets: List<HomeWidget>,
    onAdd: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val placed = widgets.map { it.id }.toSet()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, bottom = 28.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "添加小组件",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "关闭")
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "选一个放到首页，之后可以在编辑模式下长按拖动换位置、点右下角换大小。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            homeWidgetDefs.forEach { def ->
                val added = def.id in placed
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)) {
                        Icon(
                            imageVector = def.icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(10.dp).size(22.dp)
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Text(
                        text = def.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    if (added) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "已添加",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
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
