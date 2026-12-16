@file:OptIn(ExperimentalHazeApi::class)

package com.zhchmmx.idutmaterial.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.SheetState
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.glass.ContinuousRoundedCornerShape
import dev.chrisbanes.haze.glass.hazeGlass
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 液态玻璃控件。
 *
 * 玻璃模式下**不再复用 Material 控件的内部绘制**——按钮、标签、开关、滑块、输入框、
 * 顶栏、弹窗、进度条、底部导航全部自己画：胶囊形、玻璃折射、按压回弹。
 * Material 模式仍然原样落到 Material 3 组件，和 1.9.2 一致。
 *
 * 所有外壳只消费底图和页面内容两层折射源，不注册新源，控件不会把自己折射进去。
 */

private val Pill = RoundedCornerShape(percent = 50)

/** 玻璃控件统一用的回弹，比 Material 的动效更"软"。 */
private val GlassSpring = spring<Float>(
    dampingRatio = Spring.DampingRatioMediumBouncy,
    stiffness = Spring.StiffnessMediumLow
)

/** 按压时整体缩一下再弹回来，代替 Material 的水波纹。 */
@Composable
private fun Modifier.glassPress(source: MutableInteractionSource): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 700f),
        label = "glassPress"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** contentColorFor 遇到半透明色会返回 Unspecified，文字会变黑，这里兜一下。 */
@Composable
private fun resolveContentColor(color: Color): Color =
    if (color == Color.Unspecified) MaterialTheme.colorScheme.onSurface else color

// ---------------------------------------------------------------- 按钮 / 标签

/** 玻璃胶囊：按钮、标签这类小控件共用。 */
@Composable
private fun GlassPill(
    onClick: () -> Unit,
    modifier: Modifier,
    tint: Color,
    contentColor: Color,
    minHeight: Dp,
    contentPadding: PaddingValues,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val state = LocalHazeState.current ?: return
    val skin = rememberGlassSkin(Pill, tint)
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .clip(skin.shape)
            .hazeGlass(input = HazeInput.Sources(state), style = skin.style)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .glassPress(interaction)
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            Row(
                modifier = Modifier
                    .defaultMinSize(minHeight = minHeight)
                    .padding(contentPadding),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                content()
            }
        }
    }
}

@Composable
fun AppButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    if (!glassOn() || LocalHazeState.current == null) {
        Button(onClick = onClick, modifier = modifier, enabled = enabled, content = content)
        return
    }
    val scheme = MaterialTheme.colorScheme
    GlassPill(
        onClick = onClick,
        modifier = modifier,
        tint = scheme.primary.copy(alpha = if (enabled) 0.7f else 0.32f),
        contentColor = if (enabled) scheme.onPrimary else scheme.onSurface.copy(alpha = 0.4f),
        minHeight = ButtonDefaults.MinHeight,
        contentPadding = ButtonDefaults.ContentPadding,
        enabled = enabled,
        content = content
    )
}

@Composable
fun AppFilledTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    if (!glassOn() || LocalHazeState.current == null) {
        FilledTonalButton(onClick = onClick, modifier = modifier, content = content)
        return
    }
    val scheme = MaterialTheme.colorScheme
    GlassPill(
        onClick = onClick,
        modifier = modifier,
        tint = scheme.surface.copy(alpha = 0.5f),
        contentColor = scheme.onSurface,
        minHeight = ButtonDefaults.MinHeight,
        contentPadding = ButtonDefaults.ContentPadding,
        content = content
    )
}

@Composable
fun AppOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    if (!glassOn() || LocalHazeState.current == null) {
        OutlinedButton(onClick = onClick, modifier = modifier, content = content)
        return
    }
    val scheme = MaterialTheme.colorScheme
    GlassPill(
        onClick = onClick,
        modifier = modifier,
        tint = scheme.surface.copy(alpha = 0.26f),
        contentColor = scheme.primary,
        minHeight = ButtonDefaults.MinHeight,
        contentPadding = ButtonDefaults.ContentPadding,
        content = content
    )
}

@Composable
fun AppTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    if (!glassOn() || LocalHazeState.current == null) {
        TextButton(onClick = onClick, modifier = modifier, enabled = enabled, content = content)
        return
    }
    val scheme = MaterialTheme.colorScheme
    GlassPill(
        onClick = onClick,
        modifier = modifier,
        tint = scheme.surface.copy(alpha = 0.2f),
        contentColor = if (enabled) scheme.primary else scheme.onSurface.copy(alpha = 0.4f),
        minHeight = ButtonDefaults.MinHeight,
        contentPadding = ButtonDefaults.TextButtonContentPadding,
        enabled = enabled,
        content = content
    )
}

@Composable
fun AppIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val state = LocalHazeState.current
    if (!glassOn() || state == null) {
        IconButton(onClick = onClick, modifier = modifier, enabled = enabled, content = content)
        return
    }
    val scheme = MaterialTheme.colorScheme
    val skin = rememberGlassSkin(Pill, scheme.surface.copy(alpha = 0.22f))
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(skin.shape)
            .hazeGlass(input = HazeInput.Sources(state), style = skin.style)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .glassPress(interaction),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(
            LocalContentColor provides if (enabled) scheme.onSurface else scheme.onSurface.copy(alpha = 0.4f)
        ) {
            content()
        }
    }
}

@Composable
fun AppFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!glassOn() || LocalHazeState.current == null) {
        FilterChip(selected = selected, onClick = onClick, label = label, modifier = modifier)
        return
    }
    val scheme = MaterialTheme.colorScheme
    GlassPill(
        onClick = onClick,
        modifier = modifier,
        tint = if (selected) scheme.primary.copy(alpha = 0.66f) else scheme.surface.copy(alpha = 0.26f),
        contentColor = if (selected) scheme.onPrimary else scheme.onSurface,
        minHeight = 34.dp,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 7.dp)
    ) {
        label()
    }
}

// ---------------------------------------------------------------- 开关

@Composable
fun AppSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val state = LocalHazeState.current
    if (!glassOn() || state == null) {
        Switch(checked = checked, onCheckedChange = onCheckedChange, modifier = modifier)
        return
    }
    val scheme = MaterialTheme.colorScheme
    val skin = rememberGlassSkin(
        Pill,
        if (checked) scheme.primary.copy(alpha = 0.7f) else scheme.surface.copy(alpha = 0.36f)
    )
    val progress by animateFloatAsState(if (checked) 1f else 0f, GlassSpring, label = "glassSwitch")
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(width = 54.dp, height = 34.dp)
            .clip(skin.shape)
            .hazeGlass(input = HazeInput.Sources(state), style = skin.style)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Switch
            ) { onCheckedChange(!checked) }
            .glassPress(interaction)
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = 3.dp + 20.dp * progress)
                .size(28.dp)
                .clip(CircleShape)
                .background(Color.White)
                .border(1.dp, Color.Black.copy(alpha = 0.06f), CircleShape)
        )
    }
}

// ---------------------------------------------------------------- 滑块

@Composable
fun AppSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f
) {
    val state = LocalHazeState.current
    if (!glassOn() || state == null) {
        Slider(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier,
            valueRange = valueRange
        )
        return
    }
    val scheme = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val trackSkin = rememberGlassSkin(Pill, scheme.surface.copy(alpha = 0.34f))
    val thumbSkin = rememberGlassSkin(Pill, scheme.surface.copy(alpha = 0.8f))
    var width by remember { mutableFloatStateOf(0f) }
    val span = (valueRange.endInclusive - valueRange.start).takeIf { it > 0f } ?: 1f
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    val thumb = 26.dp
    val thumbPx = with(density) { thumb.toPx() }

    fun valueAt(x: Float): Float {
        val usable = width - thumbPx
        if (usable <= 0f) return value
        return (valueRange.start + ((x - thumbPx / 2f) / usable).coerceIn(0f, 1f) * span)
            .coerceIn(valueRange.start, valueRange.endInclusive)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp)
            .onSizeChanged { width = it.width.toFloat() }
            .pointerInput(valueRange) {
                detectTapGestures { onValueChange(valueAt(it.x)) }
            }
            .pointerInput(valueRange) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    onValueChange(valueAt(change.position.x))
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(trackSkin.shape)
                .hazeGlass(input = HazeInput.Sources(state), style = trackSkin.style)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction.coerceAtLeast(0.001f))
                .height(12.dp)
                .clip(Pill)
                .background(scheme.primary.copy(alpha = 0.72f))
        )
        Box(
            modifier = Modifier
                .offset { IntOffset((fraction * (width - thumbPx)).roundToInt(), 0) }
                .size(thumb)
                .clip(thumbSkin.shape)
                .hazeGlass(input = HazeInput.Sources(state), style = thumbSkin.style)
                .border(1.dp, Color.White.copy(alpha = 0.5f), Pill)
        )
    }
}

// ---------------------------------------------------------------- 输入框

@Composable
fun AppOutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: @Composable (() -> Unit)? = null,
    placeholder: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    singleLine: Boolean = false,
    shape: Shape = RoundedCornerShape(18.dp),
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None
) {
    val state = LocalHazeState.current
    if (!glassOn() || state == null) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier,
            label = label,
            placeholder = placeholder,
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            singleLine = singleLine,
            shape = shape,
            keyboardOptions = keyboardOptions,
            visualTransformation = visualTransformation
        )
        return
    }
    val scheme = MaterialTheme.colorScheme
    val rounded = shape as? RoundedCornerShape ?: RoundedCornerShape(18.dp)
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val skin = rememberGlassSkin(
        rounded,
        if (focused) scheme.primary.copy(alpha = 0.24f) else scheme.surface.copy(alpha = 0.42f)
    )

    Column(modifier = modifier) {
        if (label != null) {
            CompositionLocalProvider(LocalContentColor provides scheme.onSurfaceVariant) {
                ProvideTextStyle(MaterialTheme.typography.labelMedium) { label() }
            }
            Spacer(Modifier.height(6.dp))
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(skin.shape)
                .hazeGlass(input = HazeInput.Sources(state), style = skin.style)
                .padding(horizontal = 16.dp, vertical = 13.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (leadingIcon != null) {
                    CompositionLocalProvider(LocalContentColor provides scheme.onSurfaceVariant) {
                        leadingIcon()
                    }
                    Spacer(Modifier.width(10.dp))
                }
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty() && placeholder != null) {
                        CompositionLocalProvider(
                            LocalContentColor provides scheme.onSurfaceVariant.copy(alpha = 0.72f)
                        ) {
                            ProvideTextStyle(MaterialTheme.typography.bodyLarge) { placeholder() }
                        }
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        singleLine = singleLine,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
                        cursorBrush = SolidColor(scheme.primary),
                        keyboardOptions = keyboardOptions,
                        visualTransformation = visualTransformation,
                        interactionSource = interaction,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (trailingIcon != null) {
                    Spacer(Modifier.width(6.dp))
                    CompositionLocalProvider(LocalContentColor provides scheme.onSurfaceVariant) {
                        trailingIcon()
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Surface

@Composable
fun AppSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RectangleShape,
    color: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = contentColorFor(color),
    tonalElevation: Dp = 0.dp,
    content: @Composable () -> Unit
) {
    val state = LocalHazeState.current
    val rounded = shape as? RoundedCornerShape
    if (!glassOn() || state == null || rounded == null) {
        Surface(
            modifier = modifier,
            shape = shape,
            color = color,
            contentColor = contentColor,
            tonalElevation = tonalElevation,
            content = content
        )
        return
    }
    val skin = rememberGlassSkin(rounded, glassTintOf(color))
    Box(
        modifier = modifier
            .clip(skin.shape)
            .hazeGlass(input = HazeInput.Sources(state), style = skin.style)
    ) {
        CompositionLocalProvider(LocalContentColor provides resolveContentColor(contentColor)) {
            content()
        }
    }
}

// ---------------------------------------------------------------- 顶栏

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTopBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    windowInsets: WindowInsets = TopAppBarDefaults.windowInsets,
    colors: TopAppBarColors = TopAppBarDefaults.topAppBarColors(),
    scrollBehavior: TopAppBarScrollBehavior? = null
) {
    val state = LocalHazeState.current
    if (!glassOn() || state == null) {
        TopAppBar(
            title = title,
            modifier = modifier,
            navigationIcon = navigationIcon,
            actions = actions,
            windowInsets = windowInsets,
            colors = colors,
            scrollBehavior = scrollBehavior
        )
        return
    }
    val scheme = MaterialTheme.colorScheme
    val skin = rememberGlassSkin(RoundedCornerShape(0.dp), scheme.surface.copy(alpha = 0.42f))
    Box(
        modifier = modifier
            .windowInsetsPadding(windowInsets)
            .clip(skin.shape)
            .hazeGlass(input = HazeInput.Sources(state), style = skin.style)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                CompositionLocalProvider(LocalContentColor provides scheme.onSurface) {
                    navigationIcon()
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 4.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                CompositionLocalProvider(LocalContentColor provides scheme.onSurface) {
                    ProvideTextStyle(MaterialTheme.typography.titleLarge) { title() }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                CompositionLocalProvider(LocalContentColor provides scheme.onSurface) {
                    actions()
                }
            }
        }
    }
}

// ---------------------------------------------------------------- 弹窗

// 弹窗在自己的窗口里，取不到 App 的折射源，所以画成半透明面板 + 发丝边，不做折射。
@Composable
fun AppAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null
) {
    if (!glassOn()) {
        AlertDialog(
            onDismissRequest = onDismissRequest,
            confirmButton = confirmButton,
            modifier = modifier,
            dismissButton = dismissButton,
            title = title,
            text = text
        )
        return
    }
    val scheme = MaterialTheme.colorScheme
    val panel = ContinuousRoundedCornerShape(28.dp)
    Dialog(onDismissRequest = onDismissRequest) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .clip(panel)
                .background(scheme.surface.copy(alpha = 0.88f))
                .border(1.dp, Color.White.copy(alpha = 0.24f), panel)
                .padding(24.dp)
        ) {
            Column {
                if (title != null) {
                    CompositionLocalProvider(LocalContentColor provides scheme.onSurface) {
                        ProvideTextStyle(MaterialTheme.typography.titleLarge) { title() }
                    }
                    Spacer(Modifier.height(12.dp))
                }
                if (text != null) {
                    CompositionLocalProvider(LocalContentColor provides scheme.onSurfaceVariant) {
                        ProvideTextStyle(MaterialTheme.typography.bodyMedium) { text() }
                    }
                }
                Spacer(Modifier.height(22.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (dismissButton != null) {
                        dismissButton()
                        Spacer(Modifier.width(8.dp))
                    }
                    confirmButton()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppModalBottomSheet(
    onDismissRequest: () -> Unit,
    sheetState: SheetState,
    content: @Composable ColumnScope.() -> Unit
) {
    if (!glassOn()) {
        ModalBottomSheet(
            onDismissRequest = onDismissRequest,
            sheetState = sheetState,
            content = content
        )
        return
    }
    val scheme = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        shape = ContinuousRoundedCornerShape(28.dp),
        containerColor = scheme.surface.copy(alpha = 0.86f),
        dragHandle = null,
        content = content
    )
}

// ---------------------------------------------------------------- 进度

@Composable
fun AppLinearProgressIndicator(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant
) {
    val state = LocalHazeState.current
    if (!glassOn() || state == null) {
        LinearProgressIndicator(
            progress = progress,
            modifier = modifier,
            color = color,
            trackColor = trackColor
        )
        return
    }
    val scheme = MaterialTheme.colorScheme
    val skin = rememberGlassSkin(Pill, scheme.surface.copy(alpha = 0.34f))
    val animated by animateFloatAsState(
        targetValue = progress().coerceIn(0f, 1f),
        animationSpec = GlassSpring,
        label = "glassProgress"
    )
    Box(modifier = modifier.height(10.dp), contentAlignment = Alignment.CenterStart) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(skin.shape)
                .hazeGlass(input = HazeInput.Sources(state), style = skin.style)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(animated.coerceAtLeast(0.001f))
                .height(10.dp)
                .clip(Pill)
                .background(color.copy(alpha = 0.8f))
        )
    }
}

@Composable
fun AppLinearProgressIndicator(modifier: Modifier = Modifier) {
    val state = LocalHazeState.current
    if (!glassOn() || state == null) {
        LinearProgressIndicator(modifier = modifier)
        return
    }
    val scheme = MaterialTheme.colorScheme
    val skin = rememberGlassSkin(Pill, scheme.surface.copy(alpha = 0.34f))
    var width by remember { mutableFloatStateOf(0f) }
    val head by rememberInfiniteTransition(label = "glassIndeterminate").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing)),
        label = "head"
    )
    val segment = 0.34f
    Box(
        modifier = modifier
            .height(10.dp)
            .onSizeChanged { width = it.width.toFloat() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(skin.shape)
                .hazeGlass(input = HazeInput.Sources(state), style = skin.style)
        )
        Box(
            modifier = Modifier
                .offset { IntOffset(((head * (1f + segment) - segment) * width).roundToInt(), 0) }
                .fillMaxWidth(segment)
                .height(10.dp)
                .clip(Pill)
                .background(scheme.primary.copy(alpha = 0.8f))
        )
    }
}

// ---------------------------------------------------------------- 底部导航

data class GlassNavItem(
    val icon: ImageVector,
    val label: String,
    val badge: String? = null
)

/**
 * 底部导航。玻璃模式下是浮在内容上方的玻璃胶囊，中间那枚"透镜"跟着手指走：
 * 拖动时贴着手走，松手弹到最近的一项，途中会被拉长，到位再缩回去。
 */
@Composable
fun AppNavigationBar(
    items: List<GlassNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val state = LocalHazeState.current
    if (!glassOn() || state == null) {
        NavigationBar(modifier = modifier) {
            items.forEachIndexed { index, item ->
                NavigationBarItem(
                    selected = index == selectedIndex,
                    onClick = { onSelect(index) },
                    icon = {
                        BadgedBox(
                            badge = {
                                item.badge?.let { Badge { Text(it) } }
                            }
                        ) {
                            Icon(item.icon, contentDescription = null)
                        }
                    },
                    label = { Text(item.label) }
                )
            }
        }
        return
    }

    val scheme = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val barSkin = rememberGlassSkin(Pill, scheme.surface.copy(alpha = 0.44f))
    val lensSkin = rememberGlassSkin(Pill, scheme.primary.copy(alpha = 0.52f))
    val lens = remember { Animatable(0f) }
    var barWidth by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    var snapped by remember { mutableStateOf(false) }

    val itemWidth = if (barWidth > 0f && items.isNotEmpty()) barWidth / items.size else 0f
    val target = itemWidth * (selectedIndex + 0.5f)
    val minCenter = itemWidth * 0.5f
    val maxCenter = (barWidth - itemWidth * 0.5f).coerceAtLeast(minCenter)

    LaunchedEffect(itemWidth, selectedIndex) {
        if (itemWidth <= 0f) return@LaunchedEffect
        if (!snapped) {
            lens.snapTo(target)
            snapped = true
        } else if (!dragging) {
            lens.animateTo(target, GlassSpring)
        }
    }

    // 透镜在途中的时候被拉长，到位缩回去；按住的时候整体涨一圈
    val baseWidth = (itemWidth - with(density) { 14.dp.toPx() }).coerceAtLeast(0f)
    val travel = if (dragging) 0f else abs(lens.value - target)
    val stretch = (travel * 0.55f).coerceAtMost(itemWidth * 0.6f) +
        if (dragging) with(density) { 16.dp.toPx() } else 0f
    val lensWidth = baseWidth + stretch

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .onSizeChanged { barWidth = it.width.toFloat() }
                .clip(barSkin.shape)
                .hazeGlass(input = HazeInput.Sources(state), style = barSkin.style)
                .pointerInput(itemWidth, barWidth) {
                    if (itemWidth <= 0f) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            dragging = true
                            scope.launch { lens.snapTo(offset.x.coerceIn(minCenter, maxCenter)) }
                        },
                        onHorizontalDrag = { change, amount ->
                            change.consume()
                            scope.launch {
                                lens.snapTo((lens.value + amount).coerceIn(minCenter, maxCenter))
                            }
                        },
                        onDragEnd = {
                            dragging = false
                            val index = (lens.value / itemWidth)
                                .toInt()
                                .coerceIn(0, items.lastIndex)
                            onSelect(index)
                            scope.launch { lens.animateTo(itemWidth * (index + 0.5f), GlassSpring) }
                        },
                        onDragCancel = {
                            dragging = false
                            scope.launch { lens.animateTo(target, GlassSpring) }
                        }
                    )
                }
        ) {
            Box(
                modifier = Modifier
                    .offset { IntOffset((lens.value - lensWidth / 2f).roundToInt(), 0) }
                    .width(with(density) { lensWidth.toDp() })
                    .fillMaxHeight()
                    .padding(vertical = 7.dp)
                    .clip(lensSkin.shape)
                    .hazeGlass(input = HazeInput.Sources(state), style = lensSkin.style)
            )
            Row(modifier = Modifier.fillMaxSize()) {
                items.forEachIndexed { index, item ->
                    val selected = index == selectedIndex
                    val scale by animateFloatAsState(
                        targetValue = if (selected) 1.18f else 1f,
                        animationSpec = GlassSpring,
                        label = "navIcon"
                    )
                    val interaction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(
                                interactionSource = interaction,
                                indication = null
                            ) { onSelect(index) },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.label,
                                    tint = if (selected) scheme.onSurface else scheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .size(24.dp)
                                        .graphicsLayer {
                                            scaleX = scale
                                            scaleY = scale
                                        }
                                )
                                item.badge?.let { badge ->
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .offset(x = 12.dp, y = (-7).dp)
                                            .clip(Pill)
                                            .background(scheme.error)
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                    ) {
                                        Text(
                                            text = badge,
                                            color = scheme.onError,
                                            fontSize = 10.sp,
                                            lineHeight = 12.sp
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = item.label,
                                fontSize = 11.sp,
                                lineHeight = 13.sp,
                                color = if (selected) scheme.onSurface else scheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
