package com.zhchmmx.idutmaterial.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Icon
import com.zhchmmx.idutmaterial.ui.glass.IconButton
import androidx.compose.material3.MaterialTheme
import com.zhchmmx.idutmaterial.ui.glass.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zhchmmx.idutmaterial.data.CampusModule
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyGridState

@Composable
fun SectionTitle(
    text: String,
    action: String? = null,
    onAction: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
        if (trailing != null) trailing()
        if (action != null && onAction != null) {
            Text(
                text = action,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
fun ModuleTile(
    module: CampusModule,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        modifier = modifier,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ModuleIconBadge(module = module, containerSize = 44.dp)
            Spacer(Modifier.size(8.dp))
            Text(
                text = module.name,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private val ModuleTileHeight = 104.dp
private val ModuleGridSpacing = 10.dp

/** 网格顶部留白：编辑模式下第一排的删除叉会往上探出 6dp，别让它贴到标题。 */
private val ModuleGridTopPadding = 14.dp

/**
 * 首页「常用服务」图标网格。
 *
 * 排序交给 sh.calvin.reorderable：长按后图标跟手飘起，拖动途中其他图标实时让位，
 * 松手才落到新位置；非编辑模式下长按不触发拖动。
 */
@Composable
fun ModuleGrid(
    modules: List<CampusModule>,
    onOpen: (CampusModule) -> Unit,
    columns: Int = 4,
    /** 编辑模式：只有开着才允许长按拖动，也才显示右上角的删除叉。 */
    editMode: Boolean = false,
    /** 拖动松手后提交新的顺序（按 id 给出完整顺序）。 */
    onReorder: ((List<String>) -> Unit)? = null,
    onRemove: ((String) -> Unit)? = null
) {
    val byId = remember(modules) { modules.associateBy { it.id } }
    var order by remember(modules) { mutableStateOf(modules.map { it.id }) }
    // 拖动回调里要读最新的顺序和回调，闭包会滞后，所以走 rememberUpdatedState。
    val latestOrder = rememberUpdatedState(order)
    val latestOnReorder = rememberUpdatedState(onReorder)
    val latestModules = rememberUpdatedState(modules)
    val haptic = LocalHapticFeedback.current

    val gridState = rememberLazyGridState()
    val reorderableState = rememberReorderableLazyGridState(gridState) { from, to ->
        order = order.toMutableList().apply { add(to.index, removeAt(from.index)) }
    }

    val rows = (order.size + columns - 1) / columns
    val gridHeight = ModuleGridTopPadding +
        ModuleTileHeight * rows +
        ModuleGridSpacing * (rows - 1).coerceAtLeast(0)

    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        state = gridState,
        userScrollEnabled = false,
        contentPadding = PaddingValues(top = ModuleGridTopPadding),
        verticalArrangement = Arrangement.spacedBy(ModuleGridSpacing),
        horizontalArrangement = Arrangement.spacedBy(ModuleGridSpacing),
        modifier = Modifier
            .fillMaxWidth()
            .height(gridHeight)
    ) {
        items(order, key = { it }) { id ->
            val module = byId[id]
            if (module != null) {
                ReorderableItem(reorderableState, key = id) { isDragging ->
                    val scale by animateFloatAsState(
                        targetValue = if (isDragging) 1.08f else 1f,
                        label = "tileScale"
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(ModuleTileHeight)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                if (isDragging) {
                                    shadowElevation = 14.dp.toPx()
                                    shape = RoundedCornerShape(20.dp)
                                }
                            }
                            .longPressDraggableHandle(
                                enabled = editMode && onReorder != null,
                                onDragStarted = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                },
                                onDragStopped = {
                                    val committed = latestOrder.value
                                    if (committed != latestModules.value.map { it.id }) {
                                        latestOnReorder.value?.invoke(committed)
                                    }
                                }
                            )
                    ) {
                        ModuleTile(
                            module = module,
                            onClick = { if (!editMode) onOpen(module) },
                            modifier = Modifier.fillMaxSize()
                        )
                        if (editMode && onRemove != null) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 6.dp, y = (-6).dp)
                                    .size(22.dp)
                                    .clickable { onRemove(module.id) }
                            ) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "从首页移除",
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EntryRow(
    module: CampusModule,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onRemove: (() -> Unit)? = null,
    /** 长按整行：服务列表用它一键加到首页。 */
    onLongClick: (() -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
        modifier = modifier.fillMaxWidth(),
        onClick = onClick,
        onLongClick = onLongClick
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ModuleIconBadge(module = module, containerSize = 40.dp)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = module.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (module.note != null) {
                        Spacer(Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = module.note,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Text(
                    text = module.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (onRemove != null) {
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "移出服务列表",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
