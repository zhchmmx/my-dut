package com.zhchmmx.idutmaterial.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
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
import androidx.compose.material.icons.outlined.OpenInFull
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.zIndex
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
import kotlin.math.roundToInt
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
    onResize: (String, WidgetSize) -> Unit,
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
    var resizingId by remember { mutableStateOf<String?>(null) }
    var resizeTarget by remember { mutableStateOf<WidgetSize?>(null) }
    var gridWidthPx by remember { mutableStateOf(0) }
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

    Column(
        modifier = Modifier.onGloballyPositioned { gridWidthPx = it.size.width },
        verticalArrangement = Arrangement.spacedBy(WidgetGap)
    ) {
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
                            if (resizingId == w.id) {
                                resizeTarget?.let { target ->
                                    ResizePreview(target = target, gridWidthPx = gridWidthPx)
                                }
                            }
                            WidgetEditOverlay(
                                size = w.size,
                                onRemove = { onRemove(w.id) },
                                onCycleSize = { onResize(w.id, w.size.next()) },
                                onResizePreview = { target ->
                                    if (target != null) {
                                        resizingId = w.id
                                        resizeTarget = target
                                    } else {
                                        resizingId = null
                                        resizeTarget = null
                                    }
                                },
                                onResizeCommit = { target ->
                                    resizingId = null
                                    resizeTarget = null
                                    if (target != w.size) onResize(w.id, target)
                                }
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
            },
            extra = if (size == WidgetSize.FULL) {
                {
                    val timeText = if (agenda.start != null && agenda.end != null) {
                        "${agenda.start} - ${agenda.end}"
                    } else null
                    if (timeText != null || agenda.badge != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (agenda.badge != null) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = agenda.badge ?: "",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            if (timeText != null) {
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = timeText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            } else null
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
            onClick = if (interactive) onOpenNetwork else noop,
            extra = if (size == WidgetSize.FULL && networkStatus != null && networkStatus.totalBytes > 0L) {
                {
                    val ratio = (networkStatus.usedBytes.toFloat() / networkStatus.totalBytes.toFloat())
                        .coerceIn(0f, 1f)
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.18f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(ratio)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "总额 ${NetworkUnit.GB.format(networkStatus.totalBytes)} · 已用 ${(ratio * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else null
        )
    }
}

/**
 * 三个小组件统一的卡片样式：
 * 2×1 / 4×1 是横排（左图标气泡 + 标签/主值），全宽带箭头；
 * 2×2 竖排，图标在顶、主值放大；4×2 图标放左上角，主值放大，下面放更多内容。
 */
@Composable
private fun WidgetCard(
    icon: ImageVector,
    label: String,
    title: String,
    detail: String,
    emphasized: Boolean,
    size: WidgetSize,
    onClick: () -> Unit,
    extra: (@Composable () -> Unit)? = null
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
            // 2×2：图标和名称在顶，下面紧跟主值，说明贴底。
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
                            modifier = Modifier.padding(7.dp).size(17.dp)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = onContainer,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = detail,
                    style = MaterialTheme.typography.labelSmall,
                    color = muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            // 4×2：图标在左上角，右侧是标签和箭头，下面放大主值、说明和扩展内容。
            size.rows >= 2 -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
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
                        style = MaterialTheme.typography.labelLarge,
                        color = muted,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = muted,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = onContainer,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (extra != null) {
                    Spacer(Modifier.weight(1f))
                    extra.invoke()
                }
            }
            // 2×1 / 4×1：横排样式。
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

/** 编辑模式覆盖层：右上移除，右下尺寸手柄（点按循环切换，拖动时实时预览目标大小）。 */
@Composable
private fun WidgetEditOverlay(
    size: WidgetSize,
    onRemove: () -> Unit,
    onCycleSize: () -> Unit,
    onResizePreview: (WidgetSize?) -> Unit,
    onResizeCommit: (WidgetSize) -> Unit
) {
    val density = LocalDensity.current
    val threshold = with(density) { 28.dp.toPx() }
    val haptic = LocalHapticFeedback.current
    Box(modifier = Modifier.fillMaxSize()) {
        EditChip(
            onClick = onRemove,
            modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
        ) {
            Icon(Icons.Outlined.Close, contentDescription = "移除", modifier = Modifier.size(14.dp))
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(4.dp)
                .pointerInput(size) {
                    var total = Offset.Zero
                    var current: WidgetSize? = null
                    fun targetFor(offset: Offset): WidgetSize {
                        val cols = when {
                            offset.x > threshold -> 4
                            offset.x < -threshold -> 2
                            else -> size.cols
                        }
                        val rows = when {
                            offset.y > threshold -> 2
                            offset.y < -threshold -> 1
                            else -> size.rows
                        }
                        return WidgetSize.values().minByOrNull { abs(it.cols - cols) + abs(it.rows - rows) }
                            ?: size
                    }
                    detectDragGestures(
                        onDragStart = {
                            total = Offset.Zero
                            current = null
                        },
                        onDrag = { change, amount ->
                            change.consume()
                            total += amount
                            if (total.getDistance() > threshold / 2f) {
                                val next = targetFor(total)
                                if (next != current) {
                                    current = next
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onResizePreview(next)
                                }
                            }
                        },
                        onDragEnd = {
                            val done = current
                            current = null
                            if (done != null) onResizeCommit(done) else onResizePreview(null)
                        },
                        onDragCancel = {
                            current = null
                            onResizePreview(null)
                        }
                    )
                }
        ) {
            EditChip(onClick = onCycleSize) {
                Icon(
                    imageVector = Icons.Outlined.OpenInFull,
                    contentDescription = "拖动或点按调整大小",
                    modifier = Modifier.size(13.dp)
                )
                Spacer(Modifier.width(3.dp))
                Text(size.label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** 拖动手柄时的预览框：从原组件左上角出发，宽高带弹簧动画过渡到目标尺寸。 */
@Composable
private fun BoxScope.ResizePreview(target: WidgetSize, gridWidthPx: Int) {
    val density = LocalDensity.current
    val width: Dp = if (gridWidthPx > 0) {
        with(density) {
            val gapPx = WidgetGap.toPx()
            ((gridWidthPx - 3 * gapPx) * target.cols / 4f + (target.cols - 1) * gapPx).toDp()
        }
    } else {
        WidgetRowUnit * target.cols
    }
    val height = widgetHeight(target)
    val animatedWidth by animateDpAsState(
        targetValue = width,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "resizeW"
    )
    val animatedHeight by animateDpAsState(
        targetValue = height,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "resizeH"
    )
    val shape = RoundedCornerShape(20.dp)
    val accent = MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier
            .align(Alignment.TopStart)
            .zIndex(3f)
            .requiredSize(animatedWidth, animatedHeight)
            .clip(shape)
            .background(accent.copy(alpha = 0.16f))
            .border(2.dp, accent, shape),
        contentAlignment = Alignment.Center
    ) {
        Surface(shape = RoundedCornerShape(50), color = accent.copy(alpha = 0.90f)) {
            Text(
                text = target.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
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
