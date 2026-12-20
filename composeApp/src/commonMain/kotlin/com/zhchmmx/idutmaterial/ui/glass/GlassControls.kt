@file:OptIn(ExperimentalMaterial3Api::class)

package com.zhchmmx.idutmaterial.ui.glass

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults as M3ButtonDefaults
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.CardDefaults as M3CardDefaults
import androidx.compose.material3.Checkbox as M3Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextFieldDefaults as M3OutlinedTextFieldDefaults
import androidx.compose.material3.Card as M3Card
import androidx.compose.material3.AlertDialog as M3AlertDialog
import androidx.compose.material3.Button as M3Button
import androidx.compose.material3.CircularProgressIndicator as M3CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton as M3FilledTonalButton
import androidx.compose.material3.FilterChip as M3FilterChip
import androidx.compose.material3.HorizontalDivider as M3HorizontalDivider
import androidx.compose.material3.IconButton as M3IconButton
import androidx.compose.material3.LinearProgressIndicator as M3LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet as M3ModalBottomSheet
import androidx.compose.material3.OutlinedButton as M3OutlinedButton
import androidx.compose.material3.OutlinedTextField as M3OutlinedTextField
import androidx.compose.material3.Scaffold as M3Scaffold
import androidx.compose.material3.SheetState as M3SheetState
import androidx.compose.material3.Slider as M3Slider
import androidx.compose.material3.Surface as M3Surface
import androidx.compose.material3.Switch as M3Switch
import androidx.compose.material3.Text as M3Text
import androidx.compose.material3.TextButton as M3TextButton
import androidx.compose.material3.TopAppBar as M3TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState as rememberM3ModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tanh
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.styropyr0.prismal.PrismalBackdrop
import com.styropyr0.prismal.PrismalDefaultTintAlpha
import com.styropyr0.prismal.components.PrismalGlassButton
import com.styropyr0.prismal.components.PrismalGlassProgressBar
import com.styropyr0.prismal.components.PrismalGlassSlider
import com.styropyr0.prismal.components.PrismalGlassToggle
import com.styropyr0.prismal.PrismalGlassSurface
import com.styropyr0.prismal.depth.PrismalDepthShadow
import com.styropyr0.prismal.drawPrismalGlass
import com.styropyr0.prismal.drawPrismalGlassTint
import com.styropyr0.prismal.effects.applyPrismalGlassEffects
import com.styropyr0.prismal.interactive.PrismalPressRipple
import com.styropyr0.prismal.shapes.PrismalCapsule
import com.styropyr0.prismal.shapes.PrismalRoundedRectangle
import com.styropyr0.prismal.sources.prismalGlassLayer
import com.styropyr0.prismal.specular.PrismalSpecular
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.foundation.shape.GenericShape
import com.zhchmmx.idutmaterial.compat.edgeToEdgeDialogProperties

// ---------------------------------------------------------------------------
// 基础绘制：静态玻璃面板（输入框这类不带按压交互的容器用）
// ---------------------------------------------------------------------------

@Composable
fun Modifier.glassPanel(
    shape: Shape,
    backdrop: PrismalBackdrop = LocalGlassBackdrop.current,
    blur: Dp = 10.dp,
    refractionHeight: Dp = 14.dp,
    refractionAmount: Dp = 26.dp,
    tint: Color = Color.Unspecified,
    tintAlpha: Float = PrismalDefaultTintAlpha,
    saturation: Float = 1.5f,
    specular: PrismalSpecular? = PrismalSpecular.Default,
    depthShadow: PrismalDepthShadow? = PrismalDepthShadow.Default,
): Modifier {
    val density = LocalDensity.current
    return this.drawPrismalGlass(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            applyPrismalGlassEffects(
                density = density,
                adaptiveLuminance = false,
                luminance = 0.5f,
                blurRadiusPx = with(density) { blur.toPx() },
                refractionHeightPx = with(density) { refractionHeight.toPx() },
                refractionAmountPx = with(density) { refractionAmount.toPx() },
                saturation = saturation,
                useVibrancy = true,
            )
        },
        specular = if (specular != null) ({ specular }) else null,
        depthShadow = if (depthShadow != null) ({ depthShadow }) else null,
        onDrawSurface = if (tint.isSpecified) {
            { drawPrismalGlassTint(tint, tintAlpha) }
        } else {
            null
        },
    )
}

@Composable
private fun glassColors(): GlassColors? = LocalGlassColors.current

/** 弹窗 / 全屏编辑器这类独立窗口里用的扁平按钮（没有图层可采样）。 */
@Composable
private fun FlatButton(
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    shape: Shape,
    background: Color,
    contentColor: Color,
    contentPadding: PaddingValues,
    borderColor: Color? = null,
    content: @Composable RowScope.() -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium),
        label = "flatPress"
    )
    Row(
        modifier = modifier
            .heightIn(min = 42.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.5f
            }
            .clip(shape)
            .background(background)
            .then(if (borderColor != null) Modifier.border(1.dp, borderColor, shape) else Modifier)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .padding(contentPadding),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            content()
        }
    }
}

// ---------------------------------------------------------------------------
// Surface
// ---------------------------------------------------------------------------

/**
 * 需要「长按」的玻璃容器：库的 PrismalGlassSurface 只支持点击，
 * 这里用库公开的 PrismalPressRipple + drawPrismalGlass 自己拼一个，
 * 按压放大、跟手视差、高光涟漪都还是库的效果，点击和长按交给 combinedClickable。
 */
@Composable
private fun GlassPressSurface(
    modifier: Modifier,
    shape: Shape,
    tint: Color,
    tintAlpha: Float,
    onClick: (() -> Unit)?,
    onLongClick: (() -> Unit)?,
    enabled: Boolean,
    content: @Composable BoxScope.() -> Unit
) {
    val density = LocalDensity.current
    val backdrop = LocalGlassBackdrop.current
    val scope = rememberCoroutineScope()
    val ripple = remember(scope) { PrismalPressRipple(animationScope = scope) }
    val pressLiftPx = with(density) { 4.dp.toPx() }
    Box(
        modifier = modifier
            .drawPrismalGlass(
                backdrop = backdrop,
                shape = { shape },
                effects = {
                    applyPrismalGlassEffects(
                        density = density,
                        adaptiveLuminance = false,
                        luminance = 0.5f,
                        blurRadiusPx = with(density) { 11.dp.toPx() },
                        refractionHeightPx = with(density) { 13.dp.toPx() },
                        refractionAmountPx = with(density) { 22.dp.toPx() },
                        saturation = 1.5f,
                        useVibrancy = true
                    )
                },
                layerBlock = {
                    val width = size.width
                    val height = size.height
                    val progress = ripple.pressProgress
                    val scale = lerp(1f, 1f + pressLiftPx / size.height, progress)
                    val maxOffset = size.minDimension
                    val offset = ripple.offset
                    translationX = maxOffset * tanh(0.05f * offset.x / maxOffset)
                    translationY = maxOffset * tanh(0.05f * offset.y / maxOffset)
                    val maxDragScale = pressLiftPx / size.height
                    val angle = atan2(offset.y, offset.x)
                    scaleX = scale +
                        maxDragScale * abs(cos(angle) * offset.x / size.maxDimension) *
                        (width / height).coerceAtMost(1f)
                    scaleY = scale +
                        maxDragScale * abs(sin(angle) * offset.y / size.maxDimension) *
                        (height / width).coerceAtMost(1f)
                },
                onDrawSurface = { drawPrismalGlassTint(tint, tintAlpha) }
            )
            .then(ripple.modifier)
            .then(ripple.gestureModifier)
            .combinedClickable(
                enabled = enabled,
                onClick = { onClick?.invoke() },
                onLongClick = onLongClick
            )
    ) {
        content()
    }
}

@Composable
fun Surface(
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    color: Color = Color.Unspecified,
    contentColor: Color = Color.Unspecified,
    tonalElevation: Dp = 0.dp,
    shadowElevation: Dp = 0.dp,
    border: androidx.compose.foundation.BorderStroke? = null,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val gc = glassColors()
    if (gc == null) {
        val resolvedShape = shape ?: androidx.compose.ui.graphics.RectangleShape
        val m3Color = if (color.isSpecified) color else MaterialTheme.colorScheme.surface
        val m3Content = if (contentColor.isSpecified) {
            contentColor
        } else {
            contentColorFor(m3Color).takeIf { it.isSpecified } ?: LocalContentColor.current
        }
        if (onLongClick != null) {
            M3Surface(
                modifier = modifier.combinedClickable(
                    enabled = enabled,
                    onClick = { onClick?.invoke() },
                    onLongClick = onLongClick
                ),
                shape = resolvedShape,
                color = m3Color,
                contentColor = m3Content,
                tonalElevation = tonalElevation,
                shadowElevation = shadowElevation,
                border = border
            ) { content() }
        } else if (onClick != null) {
            M3Surface(
                onClick = onClick,
                modifier = modifier,
                enabled = enabled,
                shape = resolvedShape,
                color = m3Color,
                contentColor = m3Content,
                tonalElevation = tonalElevation,
                shadowElevation = shadowElevation,
                border = border
            ) { content() }
        } else {
            M3Surface(
                modifier = modifier,
                shape = resolvedShape,
                color = m3Color,
                contentColor = m3Content,
                tonalElevation = tonalElevation,
                shadowElevation = shadowElevation,
                border = border
            ) { content() }
        }
        return
    }
    val resolvedShape: Shape = shape ?: RoundedCornerShape(20.dp)
    val clickModifier = when {
        onLongClick != null -> Modifier.combinedClickable(
            enabled = enabled,
            onClick = { onClick?.invoke() },
            onLongClick = onLongClick
        )
        onClick != null -> Modifier.clickable(enabled = enabled, onClick = onClick)
        else -> Modifier
    }
    if (shape == null && color.isSpecified && color.alpha >= 0.99f) {
        // 全屏纯色 Surface（比如背景编辑器）属于独立窗口场景：直接铺纯色，内部控件切成扁平样式。
        Box(modifier = modifier.then(clickModifier).background(color)) {
            CompositionLocalProvider(
                LocalGlassFlat provides true,
                LocalContentColor provides if (contentColor.isSpecified) contentColor else gc.label
            ) { content() }
        }
        return
    }
    if (LocalGlassFlat.current) {
        val flatBg = if (color.isSpecified) color else gc.dialogColor
        Box(
            modifier = modifier
                .then(clickModifier)
                .clip(resolvedShape)
                .background(flatBg)
                .then(if (border != null) Modifier.border(border.width, border.brush, resolvedShape) else Modifier)
        ) {
            CompositionLocalProvider(
                LocalContentColor provides if (contentColor.isSpecified) contentColor else gc.label
            ) { content() }
        }
        return
    }
    val density = LocalDensity.current
    val tint = if (color.isSpecified) color else gc.glassTint
    val alpha = when {
        !color.isSpecified -> gc.glassTintAlpha * 0.85f
        color.alpha >= 0.99f -> 0.34f
        else -> (0.10f + color.alpha * 0.75f).coerceIn(0.06f, 0.42f)
    }
    val textColor = if (contentColor.isSpecified) contentColor else gc.label
    val body: @Composable BoxScope.() -> Unit = {
        Box {
            CompositionLocalProvider(LocalContentColor provides textColor) {
                content()
            }
        }
    }
    if (onLongClick != null) {
        GlassPressSurface(
            modifier = modifier.then(
                if (border != null) Modifier.border(border.width, border.brush, resolvedShape) else Modifier
            ),
            shape = resolvedShape,
            tint = tint,
            tintAlpha = alpha,
            onClick = onClick,
            onLongClick = onLongClick,
            enabled = enabled,
            content = body
        )
        return
    }
    PrismalGlassSurface(
        backdrop = LocalGlassBackdrop.current,
        modifier = modifier.then(
            if (border != null) Modifier.border(border.width, border.brush, resolvedShape) else Modifier
        ),
        shape = { resolvedShape },
        onClick = if (onClick != null) ({ if (enabled) onClick() }) else null,
        blurRadius = 11.dp,
        tint = tint,
        tintAlpha = alpha,
        refractionHeightPx = with(density) { 13.dp.toPx() },
        refractionAmountPx = with(density) { 22.dp.toPx() }
    ) {
        Box {
            CompositionLocalProvider(LocalContentColor provides textColor) {
                content()
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Card
// ---------------------------------------------------------------------------

@Immutable
data class CardColors(
    val containerColor: Color,
    val contentColor: Color
)

@Immutable
data class CardElevation(val defaultElevation: Dp)

object CardDefaults {
    @Composable
    fun cardColors(
        containerColor: Color = Color.Unspecified,
        contentColor: Color = Color.Unspecified
    ): CardColors {
        val gc = glassColors()
        if (gc == null) {
            val m3 = M3CardDefaults.cardColors()
            return CardColors(
                containerColor = if (containerColor.isSpecified) containerColor else m3.containerColor,
                contentColor = if (contentColor.isSpecified) contentColor else m3.contentColor
            )
        }
        return CardColors(containerColor = containerColor, contentColor = contentColor)
    }

    fun cardElevation(defaultElevation: Dp = 0.dp): CardElevation = CardElevation(defaultElevation)
}

@Composable
fun Card(
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    colors: CardColors = CardDefaults.cardColors(),
    elevation: CardElevation = CardDefaults.cardElevation(),
    border: androidx.compose.foundation.BorderStroke? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val gc = glassColors()
    if (gc == null) {
        M3Card(
            modifier = modifier,
            shape = shape ?: M3CardDefaults.shape,
            colors = M3CardDefaults.cardColors(
                containerColor = colors.containerColor,
                contentColor = colors.contentColor
            ),
            elevation = M3CardDefaults.cardElevation(defaultElevation = elevation.defaultElevation),
            border = border,
            content = content
        )
        return
    }
    val resolvedShape: Shape = shape ?: PrismalRoundedRectangle(24.dp)
    val container = colors.containerColor
    val density = LocalDensity.current
    val tint = if (container.isSpecified) container else gc.glassTint
    val alpha = when {
        !container.isSpecified -> gc.glassTintAlpha
        container.alpha >= 0.99f -> 0.30f
        else -> (0.10f + container.alpha * 0.8f).coerceIn(0.06f, 0.36f)
    }
    PrismalGlassSurface(
        backdrop = LocalGlassBackdrop.current,
        modifier = modifier.then(
            if (border != null) Modifier.border(border.width, border.brush, resolvedShape) else Modifier
        ),
        shape = { resolvedShape },
        blurRadius = 14.dp,
        tint = tint,
        tintAlpha = alpha,
        refractionHeightPx = with(density) { 16.dp.toPx() },
        refractionAmountPx = with(density) { 30.dp.toPx() }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            CompositionLocalProvider(
                LocalContentColor provides if (colors.contentColor.isSpecified) colors.contentColor else gc.label
            ) {
                content()
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Button 系列：全部走 PrismalGlassButton（按压放大 + 拖拽视差 + 高光涟漪 + 抬起）
// ---------------------------------------------------------------------------

@Composable
fun Button(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape? = null,
    contentPadding: PaddingValues? = null,
    content: @Composable RowScope.() -> Unit
) {
    val gc = glassColors()
    if (gc == null) {
        M3Button(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            shape = shape ?: M3ButtonDefaults.shape,
            contentPadding = contentPadding ?: M3ButtonDefaults.ContentPadding,
            content = content
        )
        return
    }
    val resolvedShape: Shape = shape ?: PrismalCapsule()
    val resolvedPadding = contentPadding ?: PaddingValues(horizontal = 22.dp, vertical = 0.dp)
    val contentColor = if (enabled) gc.onAccent else gc.onAccent.copy(alpha = 0.6f)
    if (LocalGlassFlat.current) {
        FlatButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            shape = resolvedShape,
            background = if (enabled) gc.accent else gc.accent.copy(alpha = 0.5f),
            contentColor = contentColor,
            contentPadding = resolvedPadding,
            content = content
        )
        return
    }
    PrismalGlassButton(
        onClick = { if (enabled) onClick() },
        backdrop = LocalGlassBackdrop.current,
        modifier = modifier
            .heightIn(min = 46.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.55f },
        isInteractive = enabled,
        height = null,
        tint = gc.accent,
        tintAlpha = 0.80f,
        shape = { resolvedShape },
        blurRadius = 10.dp,
        refractionHeight = 12.dp,
        refractionAmount = 24.dp,
        saturation = 1.6f,
        pressLift = 4.dp,
        contentPadding = resolvedPadding,
        depthShadow = { PrismalDepthShadow(radius = 18.dp, color = gc.accent.copy(alpha = 0.30f)) },
        content = {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                content()
            }
        }
    )
}

@Composable
fun OutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape? = null,
    contentPadding: PaddingValues? = null,
    content: @Composable RowScope.() -> Unit
) {
    val gc = glassColors()
    if (gc == null) {
        M3OutlinedButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            shape = shape ?: M3ButtonDefaults.shape,
            contentPadding = contentPadding ?: M3ButtonDefaults.ContentPadding,
            content = content
        )
        return
    }
    val resolvedShape: Shape = shape ?: PrismalCapsule()
    val resolvedPadding = contentPadding ?: PaddingValues(horizontal = 20.dp, vertical = 0.dp)
    val contentColor = if (enabled) gc.accent else gc.secondaryLabel.copy(alpha = 0.5f)
    if (LocalGlassFlat.current) {
        FlatButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            shape = resolvedShape,
            background = gc.accent.copy(alpha = 0.12f),
            contentColor = contentColor,
            contentPadding = resolvedPadding,
            borderColor = gc.accent.copy(alpha = 0.45f),
            content = content
        )
        return
    }
    val density = LocalDensity.current
    PrismalGlassButton(
        onClick = { if (enabled) onClick() },
        backdrop = LocalGlassBackdrop.current,
        modifier = modifier
            .heightIn(min = 44.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.55f },
        isInteractive = enabled,
        height = null,
        shape = { resolvedShape },
        blurRadius = 9.dp,
        refractionHeight = 10.dp,
        refractionAmount = 18.dp,
        pressLift = 3.dp,
        contentPadding = resolvedPadding,
        depthShadow = null,
        content = {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                content()
            }
        }
    )
}

@Composable
fun FilledTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape? = null,
    contentPadding: PaddingValues? = null,
    content: @Composable RowScope.() -> Unit
) {
    val gc = glassColors()
    if (gc == null) {
        M3FilledTonalButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            shape = shape ?: M3ButtonDefaults.shape,
            contentPadding = contentPadding ?: M3ButtonDefaults.ContentPadding,
            content = content
        )
        return
    }
    val resolvedShape: Shape = shape ?: PrismalCapsule()
    val resolvedPadding = contentPadding ?: PaddingValues(horizontal = 20.dp, vertical = 0.dp)
    val contentColor = if (enabled) gc.accent else gc.secondaryLabel.copy(alpha = 0.5f)
    if (LocalGlassFlat.current) {
        FlatButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            shape = resolvedShape,
            background = gc.accent.copy(alpha = 0.18f),
            contentColor = contentColor,
            contentPadding = resolvedPadding,
            content = content
        )
        return
    }
    PrismalGlassButton(
        onClick = { if (enabled) onClick() },
        backdrop = LocalGlassBackdrop.current,
        modifier = modifier
            .heightIn(min = 44.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.55f },
        isInteractive = enabled,
        height = null,
        tint = gc.accent,
        tintAlpha = 0.36f,
        shape = { resolvedShape },
        blurRadius = 10.dp,
        refractionHeight = 10.dp,
        refractionAmount = 18.dp,
        pressLift = 3.dp,
        contentPadding = resolvedPadding,
        depthShadow = null,
        content = {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                content()
            }
        }
    )
}

@Composable
fun TextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues? = null,
    content: @Composable RowScope.() -> Unit
) {
    val gc = glassColors()
    if (gc == null) {
        M3TextButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            contentPadding = contentPadding ?: M3ButtonDefaults.TextButtonContentPadding,
            content = content
        )
        return
    }
    val resolvedPadding = contentPadding ?: PaddingValues(horizontal = 12.dp, vertical = 6.dp)
    val contentColor = if (enabled) gc.accent else gc.secondaryLabel.copy(alpha = 0.45f)
    if (LocalGlassFlat.current) {
        FlatButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            shape = PrismalCapsule(),
            background = Color.Transparent,
            contentColor = contentColor,
            contentPadding = resolvedPadding,
            content = content
        )
        return
    }
    PrismalGlassButton(
        onClick = { if (enabled) onClick() },
        backdrop = LocalGlassBackdrop.current,
        modifier = modifier
            .heightIn(min = 38.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.5f },
        isInteractive = enabled,
        height = null,
        shape = { PrismalCapsule() },
        blurRadius = 7.dp,
        refractionHeight = 7.dp,
        refractionAmount = 12.dp,
        pressLift = 2.dp,
        contentPadding = resolvedPadding,
        depthShadow = null,
        content = {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                content()
            }
        }
    )
}

@Composable
fun IconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val gc = glassColors()
    if (gc == null) {
        M3IconButton(onClick = onClick, modifier = modifier, enabled = enabled, content = content)
        return
    }
    val plain = LocalGlassIconButtonPlain.current
    val contentColor = if (enabled) gc.label else gc.secondaryLabel.copy(alpha = 0.45f)
    if (plain || LocalGlassFlat.current) {
        Box(
            modifier = modifier
                .sizeIn(minWidth = 40.dp, minHeight = 40.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                content()
            }
        }
        return
    }
    PrismalGlassButton(
        onClick = { if (enabled) onClick() },
        backdrop = LocalGlassBackdrop.current,
        modifier = modifier
            .sizeIn(minWidth = 44.dp, minHeight = 44.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.5f },
        isInteractive = enabled,
        height = null,
        shape = { PrismalCapsule() },
        blurRadius = 9.dp,
        refractionHeight = 10.dp,
        refractionAmount = 18.dp,
        pressLift = 3.dp,
        contentPadding = PaddingValues(0.dp),
        horizontalArrangement = Arrangement.Center,
        depthShadow = { PrismalDepthShadow(radius = 12.dp, color = Color.Black.copy(alpha = 0.10f)) },
        content = {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                content()
            }
        }
    )
}

// ---------------------------------------------------------------------------
// Checkbox / Switch / Slider / FilterChip
// ---------------------------------------------------------------------------

@Composable
fun Checkbox(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val gc = glassColors()
    if (gc == null) {
        M3Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = modifier,
            enabled = enabled
        )
        return
    }

    val interactive = enabled && onCheckedChange != null
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && interactive) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "checkboxPress"
    )
    val checkScale by animateFloatAsState(
        targetValue = if (checked) 1f else 0.55f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "checkboxCheck"
    )
    val checkAlpha by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = tween(120),
        label = "checkboxCheckAlpha"
    )
    val density = LocalDensity.current
    val circleShape = PrismalCapsule()
    val ringColor = if (checked) gc.onAccent.copy(alpha = 0.38f) else gc.label.copy(alpha = 0.22f)

    Box(
        modifier = modifier
            .size(44.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .toggleable(
                value = checked,
                onValueChange = { onCheckedChange?.invoke(it) },
                enabled = interactive,
                role = Role.Checkbox,
                interactionSource = interactionSource,
                indication = null
            ),
        contentAlignment = Alignment.Center
    ) {
        if (LocalGlassFlat.current) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .graphicsLayer {
                        scaleX = pressScale
                        scaleY = pressScale
                    }
                    .clip(circleShape)
                    .background(if (checked) gc.accent else gc.glassTint.copy(alpha = 0.48f))
                    .border(1.dp, ringColor, circleShape),
                contentAlignment = Alignment.Center
            ) {
                CheckboxMark(
                    color = gc.onAccent,
                    scale = checkScale,
                    alpha = checkAlpha
                )
            }
        } else {
            PrismalGlassSurface(
                backdrop = LocalGlassBackdrop.current,
                modifier = Modifier
                    .size(26.dp)
                    .graphicsLayer {
                        scaleX = pressScale
                        scaleY = pressScale
                    }
                    .border(1.dp, ringColor, circleShape),
                shape = { circleShape },
                blurRadius = 8.dp,
                tint = if (checked) gc.accent else gc.glassTint,
                tintAlpha = if (checked) 0.78f else (gc.glassTintAlpha + 0.12f).coerceAtMost(0.5f),
                refractionHeightPx = with(density) { 8.dp.toPx() },
                refractionAmountPx = with(density) { 14.dp.toPx() }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    CheckboxMark(
                        color = gc.onAccent,
                        scale = checkScale,
                        alpha = checkAlpha
                    )
                }
            }
        }
    }
}

@Composable
private fun CheckboxMark(
    color: Color,
    scale: Float,
    alpha: Float
) {
    Icon(
        imageVector = Icons.Outlined.Check,
        contentDescription = null,
        tint = color,
        modifier = Modifier
            .size(16.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
            }
    )
}

@Composable
fun Switch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val gc = glassColors()
    if (gc == null || LocalGlassFlat.current) {
        M3Switch(checked = checked, onCheckedChange = onCheckedChange, modifier = modifier, enabled = enabled)
        return
    }
    PrismalGlassToggle(
        selected = { checked },
        onSelect = { if (enabled) onCheckedChange?.invoke(it) },
        backdrop = LocalGlassBackdrop.current,
        modifier = modifier.graphicsLayer { alpha = if (enabled) 1f else 0.5f }
    )
}

@Composable
fun Slider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f
) {
    val gc = glassColors()
    if (gc == null || LocalGlassFlat.current) {
        M3Slider(value = value, onValueChange = onValueChange, modifier = modifier, enabled = enabled, valueRange = valueRange)
        return
    }
    PrismalGlassSlider(
        value = { value },
        onValueChange = { if (enabled) onValueChange(it) },
        valueRange = valueRange,
        visibilityThreshold = ((valueRange.endInclusive - valueRange.start) / 100f).coerceAtLeast(0.001f),
        backdrop = LocalGlassBackdrop.current,
        modifier = modifier.graphicsLayer { alpha = if (enabled) 1f else 0.5f }
    )
}

@Composable
fun FilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val gc = glassColors()
    if (gc == null) {
        M3FilterChip(selected = selected, onClick = onClick, label = label, modifier = modifier, enabled = enabled)
        return
    }
    val contentColor = if (selected) gc.onAccent else gc.label
    if (LocalGlassFlat.current) {
        FlatButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            shape = PrismalCapsule(),
            background = if (selected) gc.accent else gc.label.copy(alpha = 0.08f),
            contentColor = contentColor,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            content = { label() }
        )
        return
    }
    PrismalGlassButton(
        onClick = { if (enabled) onClick() },
        backdrop = LocalGlassBackdrop.current,
        modifier = modifier
            .heightIn(min = 34.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.5f },
        isInteractive = enabled,
        height = null,
        tint = if (selected) gc.accent else Color.Unspecified,
        tintAlpha = if (selected) 0.70f else 0f,
        shape = { PrismalCapsule() },
        blurRadius = 8.dp,
        refractionHeight = 8.dp,
        refractionAmount = 14.dp,
        pressLift = 2.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        depthShadow = if (selected) {
            { PrismalDepthShadow(radius = 12.dp, color = gc.accent.copy(alpha = 0.28f)) }
        } else {
            null
        },
        content = {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                label()
            }
        }
    )
}

// ---------------------------------------------------------------------------
// 输入框
// ---------------------------------------------------------------------------

@Composable
fun OutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle? = null,
    label: (@Composable () -> Unit)? = null,
    placeholder: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    shape: Shape? = null
) {
    val gc = glassColors()
    if (gc == null) {
        M3OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier,
            enabled = enabled,
            readOnly = readOnly,
            textStyle = textStyle ?: LocalTextStyle.current,
            label = label,
            placeholder = placeholder,
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            singleLine = singleLine,
            shape = shape ?: M3OutlinedTextFieldDefaults.shape
        )
        return
    }
    val resolvedShape: Shape = shape ?: PrismalRoundedRectangle(22.dp)
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .glassPanel(
                shape = resolvedShape,
                tint = gc.glassTint,
                tintAlpha = gc.fieldTintAlpha,
                blur = 12.dp,
                refractionHeight = 12.dp,
                refractionAmount = 20.dp,
                depthShadow = null,
                specular = PrismalSpecular(width = 1.dp, alpha = 0.9f)
            )
            .border(1.dp, gc.separator, resolvedShape)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            if (label != null) {
                CompositionLocalProvider(
                    LocalContentColor provides gc.secondaryLabel,
                    LocalTextStyle provides MaterialTheme.typography.labelMedium
                ) { label() }
                Spacer(Modifier.height(2.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (leadingIcon != null) {
                    CompositionLocalProvider(LocalContentColor provides gc.secondaryLabel) {
                        Box(
                            modifier = Modifier.padding(end = 6.dp).size(22.dp),
                            contentAlignment = Alignment.Center
                        ) { leadingIcon() }
                    }
                }
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty() && placeholder != null) {
                        CompositionLocalProvider(LocalContentColor provides gc.secondaryLabel.copy(alpha = 0.75f)) {
                            placeholder()
                        }
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = enabled,
                        readOnly = readOnly,
                        textStyle = (textStyle ?: MaterialTheme.typography.bodyLarge).copy(color = gc.label),
                        singleLine = singleLine,
                        visualTransformation = visualTransformation,
                        keyboardOptions = keyboardOptions,
                        keyboardActions = keyboardActions,
                        cursorBrush = SolidColor(gc.accent),
                        interactionSource = interaction
                    )
                }
                if (trailingIcon != null) {
                    CompositionLocalProvider(
                        LocalGlassIconButtonPlain provides true,
                        LocalContentColor provides gc.secondaryLabel
                    ) {
                        Box(modifier = Modifier.padding(start = 4.dp), contentAlignment = Alignment.Center) {
                            trailingIcon()
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 分割线 / 进度指示器
// ---------------------------------------------------------------------------

@Composable
fun HorizontalDivider(
    modifier: Modifier = Modifier,
    thickness: Dp = 1.dp,
    color: Color = Color.Unspecified
) {
    val gc = glassColors()
    if (gc == null) {
        M3HorizontalDivider(
            modifier = modifier,
            thickness = thickness,
            color = if (color.isSpecified) color else MaterialTheme.colorScheme.outlineVariant
        )
        return
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height((thickness * 0.7f).coerceAtLeast(0.5.dp))
            .background(if (color.isSpecified) color.copy(alpha = 0.5f) else gc.separator)
    )
}

@Composable
fun LinearProgressIndicator(
    progress: (() -> Float)? = null,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    trackColor: Color = Color.Unspecified
) {
    val gc = glassColors()
    if (gc == null) {
        if (progress != null) {
            M3LinearProgressIndicator(progress = progress, modifier = modifier, color = color, trackColor = trackColor)
        } else {
            M3LinearProgressIndicator(modifier = modifier, color = color, trackColor = trackColor)
        }
        return
    }
    PrismalGlassProgressBar(
        progress = { progress?.invoke() ?: 0f },
        backdrop = LocalGlassBackdrop.current,
        modifier = modifier,
        indeterminate = progress == null
    )
}

@Composable
fun CircularProgressIndicator(
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    strokeWidth: Dp = 4.dp,
    trackColor: Color = Color.Unspecified
) {
    val gc = glassColors()
    if (gc == null) {
        M3CircularProgressIndicator(
            modifier = modifier,
            color = color,
            strokeWidth = strokeWidth,
            trackColor = trackColor
        )
        return
    }
    val resolved = if (color.isSpecified) color else gc.accent
    val transition = rememberInfiniteTransition(label = "glassSpinner")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "glassSpinnerAngle"
    )
    Canvas(modifier = modifier.size(36.dp)) {
        val stroke = strokeWidth.toPx().coerceAtMost(size.minDimension / 3f)
        rotate(angle) {
            drawArc(
                color = resolved,
                startAngle = -90f,
                sweepAngle = 280f,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
                topLeft = Offset(stroke / 2f, stroke / 2f),
                size = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke)
            )
        }
    }
}

// ---------------------------------------------------------------------------
// TopAppBar：左边一个独立圆形玻璃返回按钮，中间标题，右边独立玻璃操作按钮
// ---------------------------------------------------------------------------

@Composable
fun TopAppBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {}
) {
    val gc = glassColors()
    if (gc == null) {
        M3TopAppBar(title = title, modifier = modifier, navigationIcon = navigationIcon, actions = actions)
        return
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.sizeIn(minWidth = 44.dp, minHeight = 44.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            CompositionLocalProvider(LocalContentColor provides gc.label) {
                navigationIcon()
            }
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            CompositionLocalProvider(
                LocalContentColor provides gc.label,
                LocalTextStyle provides MaterialTheme.typography.titleLarge.copy(
                    fontSize = 18.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                )
            ) {
                title()
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            content = actions
        )
    }
}

// ---------------------------------------------------------------------------
// Scaffold：只负责排版，不铺任何不透明底色
// ---------------------------------------------------------------------------

@Composable
fun Scaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    containerColor: Color = Color.Unspecified,
    contentColor: Color = Color.Unspecified,
    content: @Composable (PaddingValues) -> Unit
) {
    val gc = glassColors()
    if (gc == null) {
        M3Scaffold(
            modifier = modifier,
            topBar = topBar,
            bottomBar = bottomBar,
            containerColor = if (containerColor.isSpecified) containerColor else MaterialTheme.colorScheme.background,
            contentColor = if (contentColor.isSpecified) {
                contentColor
            } else {
                contentColorFor(if (containerColor.isSpecified) containerColor else MaterialTheme.colorScheme.background)
                    .takeIf { it.isSpecified } ?: LocalContentColor.current
            },
            content = content
        )
        return
    }
    // 顶栏和内容区本来就是上下排的，内容区不需要再额外让出顶栏高度。
    Column(modifier = modifier.fillMaxSize().navigationBarsPadding()) {
        topBar()
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            CompositionLocalProvider(
                LocalContentColor provides if (contentColor.isSpecified) contentColor else gc.label
            ) {
                content(PaddingValues(0.dp))
            }
        }
        bottomBar()
    }
}

// ---------------------------------------------------------------------------
// 弹窗 / 底部面板：全屏 Dialog，面板本身是采样主窗口图层的真玻璃，按钮用扁平样式
// ---------------------------------------------------------------------------

private val FullScreenDialogProperties = edgeToEdgeDialogProperties()

@Composable
private fun GlassScrim(alpha: Float, onDismiss: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = alpha))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
    )
}

@Composable
fun AlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null
) {
    val gc = glassColors()
    if (gc == null) {
        M3AlertDialog(
            onDismissRequest = onDismissRequest,
            confirmButton = confirmButton,
            modifier = modifier,
            dismissButton = dismissButton,
            title = title,
            text = text
        )
        return
    }
    val backdrop = LocalGlassBackdrop.current
    val density = LocalDensity.current
    Dialog(onDismissRequest = onDismissRequest, properties = FullScreenDialogProperties) {
        var entered by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { entered = true }
        val scale by animateFloatAsState(
            targetValue = if (entered) 1f else 1.12f,
            animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow),
            label = "dialogIn"
        )
        val alpha by animateFloatAsState(
            targetValue = if (entered) 1f else 0f,
            animationSpec = tween(160),
            label = "dialogAlpha"
        )
        val shape = PrismalRoundedRectangle(34.dp)
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            GlassScrim(0.28f * alpha, onDismissRequest)
            Column(
                modifier = modifier
                    .widthIn(max = 340.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        this.alpha = alpha
                    }
                    .drawPrismalGlass(
                        backdrop = backdrop,
                        shape = { shape },
                        effects = {
                            applyPrismalGlassEffects(
                                density = density,
                                adaptiveLuminance = false,
                                luminance = 0.5f,
                                blurRadiusPx = with(density) { 22.dp.toPx() },
                                refractionHeightPx = with(density) { 18.dp.toPx() },
                                refractionAmountPx = with(density) { 34.dp.toPx() },
                                useVibrancy = true
                            )
                        },
                        onDrawSurface = { drawRect(gc.dialogColor.copy(alpha = 0.55f)) }
                    )
                    .padding(horizontal = 22.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CompositionLocalProvider(LocalGlassFlat provides true) {
                    if (title != null) {
                        CompositionLocalProvider(
                            LocalContentColor provides gc.label,
                            LocalTextStyle provides MaterialTheme.typography.titleLarge.copy(
                                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                            )
                        ) {
                            Box(contentAlignment = Alignment.Center) { title() }
                        }
                    }
                    if (text != null) {
                        Spacer(Modifier.height(10.dp))
                        CompositionLocalProvider(
                            LocalContentColor provides gc.secondaryLabel,
                            LocalTextStyle provides MaterialTheme.typography.bodyMedium
                        ) {
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                                text()
                            }
                        }
                    }
                    Spacer(Modifier.height(22.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (dismissButton != null) {
                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                dismissButton()
                            }
                        }
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            confirmButton()
                        }
                    }
                }
            }
        }
    }
}

class AppModalBottomSheetState internal constructor(
    internal val m3: M3SheetState?
)

@Composable
fun rememberModalBottomSheetState(skipPartiallyExpanded: Boolean = false): AppModalBottomSheetState {
    val gc = glassColors()
    if (gc == null) {
        val s = rememberM3ModalBottomSheetState(skipPartiallyExpanded = skipPartiallyExpanded)
        return remember(s) { AppModalBottomSheetState(s) }
    }
    return remember { AppModalBottomSheetState(null) }
}

@Composable
fun ModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: AppModalBottomSheetState = rememberModalBottomSheetState(),
    content: @Composable ColumnScope.() -> Unit
) {
    val gc = glassColors()
    if (gc == null) {
        M3ModalBottomSheet(
            onDismissRequest = onDismissRequest,
            modifier = modifier,
            sheetState = sheetState.m3 ?: rememberM3ModalBottomSheetState(),
            content = content
        )
        return
    }
    val backdrop = LocalGlassBackdrop.current
    val density = LocalDensity.current
    Dialog(onDismissRequest = onDismissRequest, properties = FullScreenDialogProperties) {
        var entered by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { entered = true }
        val offset by animateFloatAsState(
            targetValue = if (entered) 0f else 1f,
            animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
            label = "sheetIn"
        )
        val alpha by animateFloatAsState(
            targetValue = if (entered) 1f else 0f,
            animationSpec = tween(180),
            label = "sheetAlpha"
        )
        val shape = RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp)
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            GlassScrim(0.30f * alpha, onDismissRequest)
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        translationY = offset * size.height
                        this.alpha = alpha
                    }
                    .drawPrismalGlass(
                        backdrop = backdrop,
                        shape = { shape },
                        effects = {
                            applyPrismalGlassEffects(
                                density = density,
                                adaptiveLuminance = false,
                                luminance = 0.5f,
                                blurRadiusPx = with(density) { 24.dp.toPx() },
                                refractionHeightPx = with(density) { 18.dp.toPx() },
                                refractionAmountPx = with(density) { 34.dp.toPx() },
                                useVibrancy = true
                            )
                        },
                        onDrawSurface = { drawRect(gc.sheetColor.copy(alpha = 0.55f)) }
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 8.dp, bottom = 4.dp)
                        .align(Alignment.CenterHorizontally)
                        .size(width = 38.dp, height = 5.dp)
                        .clip(PrismalCapsule())
                        .background(gc.label.copy(alpha = 0.22f))
                )
                CompositionLocalProvider(
                    LocalContentColor provides gc.label,
                    LocalGlassFlat provides true
                ) {
                    content()
                }
            }
        }
    }
}
