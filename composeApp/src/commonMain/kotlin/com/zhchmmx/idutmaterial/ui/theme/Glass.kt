@file:OptIn(ExperimentalHazeApi::class)

package com.zhchmmx.idutmaterial.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CardElevation
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.zhchmmx.idutmaterial.data.UiStyle
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.glass.ContinuousRoundedCornerShape
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.hazeGlass
import dev.chrisbanes.haze.hazeSource

/**
 * 双主题外壳。
 *
 * 一套色板、两套外壳：Material 模式原样落到 Material 3 组件（和 1.9.2 像素一致），
 * 液态玻璃模式落到 Haze 2 的 Glass。页面代码不改，只是把 `Card(` 换成 `AppCard(`、
 * 把 `TopAppBar(` 换成 `AppTopBar(`，所以可以只迁一部分页面。
 */

/** 当前界面外壳风格。由 [IdutTheme] 提供。 */
val LocalUiStyle = compositionLocalOf { UiStyle.MATERIAL }

/** 全 App 共用一个 Haze 状态；没有它（不在 IdutTheme 里）就自动退回 Material 外壳。 */
val LocalHazeState = staticCompositionLocalOf<HazeState?> { null }

@Composable
fun glassOn(): Boolean = LocalUiStyle.current == UiStyle.LIQUID_GLASS

/** 玻璃表面的形状 + 样式。样式按 identity 比较，必须 remember。 */
private class GlassSkin(val style: GlassStyle, val shape: Shape)

/**
 * @param rounded 布局用的圆角；玻璃会把同样的半径换成 iOS 那种连续圆角。
 * @param tintColor 玻璃的着色。给一个半透明的主题色，既透出背景又保证文字能看清。
 */
@Composable
private fun rememberGlassSkin(
    rounded: RoundedCornerShape,
    tintColor: Color,
    clear: Boolean = false
): GlassSkin {
    val glassShape = remember(rounded) {
        ContinuousRoundedCornerShape(
            rounded.topStart,
            rounded.topEnd,
            rounded.bottomEnd,
            rounded.bottomStart,
            1f
        )
    }
    val style = remember(glassShape, tintColor, clear) {
        val base = if (clear) GlassStyle.clear else GlassStyle.regular
        base.then {
            shape(glassShape)
            tint(tintColor)
        }
    }
    return remember(glassShape, style) { GlassSkin(style, glassShape) }
}

/** 玻璃模式下卡片的着色：沿用调用方给的容器色，但压成半透明，保住色相又不挡背景。 */
private fun glassTintOf(containerColor: Color): Color =
    containerColor.copy(alpha = (containerColor.alpha * 0.5f).coerceIn(0.12f, 0.5f))

/**
 * Card 的外壳版本，签名和 Material 3 的 `Card` 对齐，替换调用点即可。
 * Material 模式下行为与原来完全一致。
 */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    shape: Shape = CardDefaults.shape,
    colors: CardColors = CardDefaults.cardColors(),
    elevation: CardElevation = CardDefaults.cardElevation(),
    border: BorderStroke? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val state = LocalHazeState.current
    if (!glassOn() || state == null) {
        Card(
            modifier = modifier,
            shape = shape,
            colors = colors,
            elevation = elevation,
            border = border,
            content = content
        )
        return
    }
    val rounded = shape as? RoundedCornerShape ?: RoundedCornerShape(16.dp)
    val skin = rememberGlassSkin(rounded, glassTintOf(colors.containerColor))
    Box(
        modifier = modifier
            .clip(skin.shape)
            .hazeGlass(input = HazeInput.Sources(state), style = skin.style)
    ) {
        CompositionLocalProvider(LocalContentColor provides colors.contentColor) {
            Column(content = content)
        }
    }
}

/** TopAppBar 的外壳版本。玻璃模式下底色透明，背后的内容会透过玻璃折射出来。 */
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
    val skin = rememberGlassSkin(
        RoundedCornerShape(0.dp),
        MaterialTheme.colorScheme.surface.copy(alpha = 0.42f)
    )
    Box(
        modifier = modifier
            .clip(skin.shape)
            .hazeGlass(input = HazeInput.Sources(state), style = skin.style)
    ) {
        TopAppBar(
            title = title,
            navigationIcon = navigationIcon,
            actions = actions,
            windowInsets = windowInsets,
            scrollBehavior = scrollBehavior,
            // 底色透明才看得见玻璃；文字颜色沿用调用方给的
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                scrolledContainerColor = Color.Transparent,
                titleContentColor = colors.titleContentColor,
                navigationIconContentColor = colors.navigationIconContentColor,
                actionIconContentColor = colors.actionIconContentColor
            )
        )
    }
}

/** 底部导航栏的外壳版本。 */
@Composable
fun AppNavigationBar(
    modifier: Modifier = Modifier,
    containerColor: Color = NavigationBarDefaults.containerColor,
    content: @Composable RowScope.() -> Unit
) {
    val state = LocalHazeState.current
    if (!glassOn() || state == null) {
        NavigationBar(modifier = modifier, containerColor = containerColor, content = content)
        return
    }
    val skin = rememberGlassSkin(
        RoundedCornerShape(0.dp),
        MaterialTheme.colorScheme.surface.copy(alpha = 0.38f)
    )
    Box(
        modifier = modifier
            .clip(skin.shape)
            .hazeGlass(input = HazeInput.Sources(state), style = skin.style)
    ) {
        NavigationBar(containerColor = Color.Transparent, content = content)
    }
}

/**
 * 玻璃模式下的底图：按当前主题色铺一层柔和渐变。
 * 玻璃要有东西可折射才好看，用户没设壁纸时也保证每个页面都有底。
 */
@Composable
internal fun GlassBackdrop(scheme: ColorScheme, dark: Boolean) {
    val base = scheme.background
    fun mix(color: Color, amount: Float): Color =
        lerp(base, color, if (dark) amount * 1.6f else amount)

    val stops = listOf(
        mix(scheme.primary, 0.34f),
        mix(scheme.secondary, 0.12f),
        base,
        mix(scheme.tertiary, 0.30f)
    )
    val glowA = mix(scheme.primary, 0.55f).copy(alpha = if (dark) 0.5f else 0.42f)
    val glowB = mix(scheme.tertiary, 0.55f).copy(alpha = if (dark) 0.45f else 0.36f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    brush = Brush.linearGradient(
                        colors = stops,
                        start = Offset.Zero,
                        end = Offset(size.width, size.height)
                    )
                )
                val radius = size.minDimension * 0.85f
                val centerA = Offset(size.width * 0.88f, size.height * 0.1f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glowA, Color.Transparent),
                        center = centerA,
                        radius = radius
                    ),
                    radius = radius,
                    center = centerA
                )
                val centerB = Offset(size.width * 0.08f, size.height * 0.82f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glowB, Color.Transparent),
                        center = centerB,
                        radius = radius
                    ),
                    radius = radius,
                    center = centerB
                )
            }
    )
}

/**
 * Scaffold / Surface 的底色。玻璃模式下必须透明，否则会把主题那层渐变底图盖掉。
 * 配套要显式给 contentColor：contentColorFor(透明) 是 Unspecified，文字会变成黑色。
 */
@Composable
fun appWindowColor(): Color =
    if (glassOn()) Color.Transparent else MaterialTheme.colorScheme.background

/** 把一层内容登记成折射源。zIndex 小的先被玻璃看到。 */
@Composable
internal fun Modifier.glassSource(level: Float): Modifier {
    val state = LocalHazeState.current ?: return this
    if (!glassOn()) return this
    return this.hazeSource(state, zIndex = level)
}
