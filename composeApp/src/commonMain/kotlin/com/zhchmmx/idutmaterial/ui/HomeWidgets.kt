package com.zhchmmx.idutmaterial.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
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
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.key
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
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.dp
import com.zhchmmx.idutmaterial.data.HomeWidget
import com.zhchmmx.idutmaterial.data.HomeWidgetStore
import com.zhchmmx.idutmaterial.data.LibraryRepository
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
    WidgetDef(HomeWidgetStore.ID_NETWORK, "校园网流量", Icons.Outlined.Wifi),
    WidgetDef(HomeWidgetStore.ID_LIBRARY, "图书借阅", Icons.Outlined.MenuBook)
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
    libraryStatus: LibraryRepository.Status?,
    libraryHint: String,
    onOpenSchedule: () -> Unit,
    onOpenExam: () -> Unit,
    onOpenEcard: () -> Unit,
    onOpenNetwork: () -> Unit,
    onOpenLibrary: () -> Unit,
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
    val slotCenters = remember { mutableStateMapOf<String, Offset>() }
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragCenter by remember { mutableStateOf(Offset.Zero) }
    var resizingId by remember { mutableStateOf<String?>(null) }
    var resizeTarget by remember { mutableStateOf<WidgetSize?>(null) }
    var gridWidthPx by remember { mutableStateOf(0) }
    val haptic = LocalHapticFeedback.current
    val latestWidgets = rememberUpdatedState(widgets)
    val latestOnReorder = rememberUpdatedState(onReorder)

    // 单个自定义 Layout 放置所有组件：按 key 保留节点状态，重排时拖动手势不会被打断。
    Layout(
        modifier = Modifier.fillMaxWidth().onGloballyPositioned { gridWidthPx = it.size.width },
        content = {
            widgets.forEach { w ->
                key(w.id) {
                    WidgetSlot(
                        widget = w,
                        editMode = editMode,
                        bounds = bounds,
                        slotCenters = slotCenters,
                        draggingId = draggingId,
                        dragCenter = dragCenter,
                        resizingId = resizingId,
                        resizeTarget = resizeTarget,
                        gridWidthPx = gridWidthPx,
                        haptic = haptic,
                        latestWidgets = latestWidgets,
                        latestOnReorder = latestOnReorder,
                        onDragStart = { id, center ->
                            draggingId = id
                            dragCenter = center
                        },
                        onDragMove = { amount ->
                            val id = draggingId ?: return@WidgetSlot
                            dragCenter += amount
                            val list = latestWidgets.value
                            val hovered = list.firstOrNull { other ->
                                other.id != id && bounds[other.id]?.contains(dragCenter) == true
                            }
                            if (hovered != null) {
                                val ids = list.map { it.id }.toMutableList()
                                val from = ids.indexOf(id)
                                val to = ids.indexOf(hovered.id)
                                if (from >= 0 && to >= 0 && from != to) {
                                    ids.removeAt(from)
                                    ids.add(to, id)
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    latestOnReorder.value(ids)
                                }
                            }
                        },
                        onDragEnd = { draggingId = null },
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
                        },
                        onCycleSize = { onResize(w.id, w.size.next()) },
                        onRemove = { onRemove(w.id) },
                        agenda = agenda,
                        balance = balance,
                        balanceHint = balanceHint,
                        networkStatus = networkStatus,
                        networkHint = networkHint,
                        libraryStatus = libraryStatus,
                        libraryHint = libraryHint,
                        onOpenSchedule = onOpenSchedule,
                        onOpenExam = onOpenExam,
                        onOpenEcard = onOpenEcard,
                        onOpenNetwork = onOpenNetwork,
                        onOpenLibrary = onOpenLibrary
                    )
                }
            }
        }
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val gapPx = WidgetGap.roundToPx()
        val unitPx = WidgetRowUnit.roundToPx()
        val cellPx = (width - 3 * gapPx) / 4f
        fun colsWidth(cols: Int) = (cellPx * cols + gapPx * (cols - 1)).roundToInt()
        fun rowsHeight(rows: Int) = unitPx * rows + gapPx * (rows - 1)

        // 按配置顺序贪心装箱，算出每个组件的位置（左上角对齐各自行顶）。
        val positions = IntArray(widgets.size * 2)
        var y = 0
        var index = 0
        while (index < widgets.size) {
            var usedCols = 0
            var rowHeight = 0
            var x = 0
            val rowStart = index
            while (index < widgets.size && usedCols + widgets[index].size.cols <= 4) {
                val w = widgets[index]
                positions[index * 2] = x
                positions[index * 2 + 1] = y
                x += colsWidth(w.size.cols) + gapPx
                usedCols += w.size.cols
                rowHeight = maxOf(rowHeight, rowsHeight(w.size.rows))
                index++
            }
            if (index == rowStart) {
                // 理论上不会出现（最小宽度 2 列），兜底防止死循环。
                index++
                continue
            }
            y += rowHeight + gapPx
        }
        val totalHeight = if (widgets.isEmpty()) 0 else (y - gapPx).coerceAtLeast(0)

        layout(width, totalHeight) {
            measurables.forEachIndexed { i, measurable ->
                val w = widgets[i]
                val placeable = measurable.measure(
                    Constraints.fixed(colsWidth(w.size.cols), rowsHeight(w.size.rows))
                )
                placeable.place(positions[i * 2], positions[i * 2 + 1])
            }
        }
    }
}

/** 单个小组件槽位：负责拖动位移、换位避让动画、编辑覆盖层。 */
@Composable
private fun WidgetSlot(
    widget: HomeWidget,
    editMode: Boolean,
    bounds: MutableMap<String, Rect>,
    slotCenters: MutableMap<String, Offset>,
    draggingId: String?,
    dragCenter: Offset,
    resizingId: String?,
    resizeTarget: WidgetSize?,
    gridWidthPx: Int,
    haptic: HapticFeedback,
    latestWidgets: State<List<HomeWidget>>,
    latestOnReorder: State<(List<String>) -> Unit>,
    onDragStart: (String, Offset) -> Unit,
    onDragMove: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onResizePreview: (WidgetSize?) -> Unit,
    onResizeCommit: (WidgetSize) -> Unit,
    onCycleSize: () -> Unit,
    onRemove: () -> Unit,
    agenda: TodayCourse,
    balance: String?,
    balanceHint: String,
    networkStatus: NetworkRepository.Status?,
    networkHint: String,
    libraryStatus: LibraryRepository.Status?,
    libraryHint: String,
    onOpenSchedule: () -> Unit,
    onOpenExam: () -> Unit,
    onOpenEcard: () -> Unit,
    onOpenNetwork: () -> Unit,
    onOpenLibrary: () -> Unit
) {
    val def = homeWidgetDefs.firstOrNull { it.id == widget.id } ?: return
    val isDragging = draggingId == widget.id

    // 换位避让动画：只看网格内的槽位位置，页面滚动时不会触发位移。
    val shift = remember(widget.id) { Animatable(Offset.Zero, Offset.VectorConverter) }
    var lastCenter by remember(widget.id) { mutableStateOf<Offset?>(null) }
    val center = slotCenters[widget.id]
    LaunchedEffect(center, isDragging) {
        if (center != null) {
            val old = lastCenter
            if (old != null && !isDragging && center != old) {
                shift.snapTo(old - center)
                shift.animateTo(
                    targetValue = Offset.Zero,
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
                )
            }
            lastCenter = center
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(
                when {
                    isDragging -> 2f
                    resizingId == widget.id -> 3f
                    else -> 0f
                }
            )
            .onGloballyPositioned { coords ->
                bounds[widget.id] = coords.boundsInRoot()
                slotCenters[widget.id] = coords.positionInParent() +
                    Offset(coords.size.width / 2f, coords.size.height / 2f)
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (isDragging) {
                        val c = bounds[widget.id]?.center
                        if (c != null) {
                            translationX = dragCenter.x - c.x
                            translationY = dragCenter.y - c.y
                        }
                        scaleX = 1.04f
                        scaleY = 1.04f
                    } else {
                        translationX = shift.value.x
                        translationY = shift.value.y
                    }
                }
                .then(
                    if (isDragging) Modifier.shadow(12.dp, RoundedCornerShape(22.dp)) else Modifier
                )
        ) {
            WidgetContent(
                def = def,
                size = widget.size,
                agenda = agenda,
                balance = balance,
                balanceHint = balanceHint,
                networkStatus = networkStatus,
                networkHint = networkHint,
                libraryStatus = libraryStatus,
                libraryHint = libraryHint,
                onOpenSchedule = onOpenSchedule,
                onOpenExam = onOpenExam,
                onOpenEcard = onOpenEcard,
                onOpenNetwork = onOpenNetwork,
                onOpenLibrary = onOpenLibrary,
                interactive = !editMode
            )
            if (editMode) {
                // 长按拖动：拖动过程中悬停到别的组件就实时换位，其他组件自动避让。
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(widget.id) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    bounds[widget.id]?.let { onDragStart(widget.id, it.center) }
                                },
                                onDrag = { change, amount ->
                                    change.consume()
                                    onDragMove(amount)
                                },
                                onDragEnd = { onDragEnd() },
                                onDragCancel = { onDragEnd() }
                            )
                        }
                )
                if (resizingId == widget.id) {
                    resizeTarget?.let { target ->
                        ResizePreview(target = target, gridWidthPx = gridWidthPx)
                    }
                }
                WidgetEditOverlay(
                    size = widget.size,
                    onRemove = onRemove,
                    onCycleSize = onCycleSize,
                    onResizePreview = onResizePreview,
                    onResizeCommit = onResizeCommit
                )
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
    libraryStatus: LibraryRepository.Status?,
    libraryHint: String,
    onOpenSchedule: () -> Unit,
    onOpenExam: () -> Unit,
    onOpenEcard: () -> Unit,
    onOpenNetwork: () -> Unit,
    onOpenLibrary: () -> Unit,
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
        HomeWidgetStore.ID_LIBRARY -> WidgetCard(
            icon = def.icon,
            label = "图书借阅",
            title = libraryStatus?.let { "在借 ${it.books} 本" } ?: libraryHint,
            detail = libraryStatus?.let { st ->
                st.dueDate?.let { "最近应还 $it" } ?: "点击查看借阅详情"
            } ?: "点击查看借阅详情",
            emphasized = libraryStatus?.let { it.books > 0 && it.dueDate != null && it.dueDate < todayText() } ?: false,
            size = size,
            onClick = if (interactive) onOpenLibrary else noop,
            extra = if (size == WidgetSize.FULL && libraryStatus != null) {
                {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (libraryStatus.dueDate != null) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "应还 ${libraryStatus.dueDate}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            text = "预约 ${libraryStatus.pregs} 本 · 状态 ${libraryStatus.flag}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else null
        )
    }
}

private fun todayText(): String = com.zhchmmx.idutmaterial.compat.LocalDate.now().toString()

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
                    modifier = Modifier.size(14.dp)
                )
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
            .wrapContentSize(Alignment.TopStart, unbounded = true)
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
