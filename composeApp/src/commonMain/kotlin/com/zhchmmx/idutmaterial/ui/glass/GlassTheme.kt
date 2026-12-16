package com.zhchmmx.idutmaterial.ui.glass

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import com.styropyr0.prismal.PrismalBackdrop
import com.styropyr0.prismal.sources.emptyGlassSource

/** 液态玻璃主题的语义色板。为 null（即 LocalGlassColors.current == null）时表示当前是 Material 模式。 */
@Immutable
data class GlassColors(
    val isDark: Boolean,
    val label: Color,
    val secondaryLabel: Color,
    val separator: Color,
    val accent: Color,
    val onAccent: Color,
    /** 玻璃面板的基底染色（浅色模式为白，深色模式为黑） */
    val glassTint: Color,
    val glassTintAlpha: Float,
    /** 弹窗/底部面板这类独立窗口里用的近不透明磨砂底色 */
    val dialogColor: Color,
    val sheetColor: Color,
    val fieldTintAlpha: Float,
    val systemBarColor: Int,
)

val LocalGlassColors = compositionLocalOf<GlassColors?> { null }

val LocalGlassBackdrop = staticCompositionLocalOf<PrismalBackdrop> { emptyGlassSource() }

/** 玻璃控件在 Dialog/Sheet 等独立窗口里拿不到主窗口图层时的兜底背景源。 */
val LocalGlassDialogBackdrop = staticCompositionLocalOf<PrismalBackdrop> { emptyGlassSource() }

/** 图标按钮是否去掉玻璃底（输入框里的前后置图标用）。 */
val LocalGlassIconButtonPlain = staticCompositionLocalOf { false }

/** 在 Dialog / Sheet 这类独立窗口里，控件改用不依赖主窗口图层的扁平静态样式。 */
val LocalGlassFlat = staticCompositionLocalOf { false }

fun glassColorsFor(dark: Boolean, accent: Color): GlassColors {
    val resolvedAccent = if (dark) {
        // 深色模式下把强调色提亮一些，避免在暗底上发灰
        lerpColor(accent, Color.White, 0.28f)
    } else {
        accent
    }
    val onAccent = if (resolvedAccent.luminance() > 0.62f) Color(0xFF0B1220) else Color.White
    return if (dark) GlassColors(
        isDark = true,
        label = Color(0xFFF3F5FA),
        secondaryLabel = Color(0xFFB3BBC9),
        separator = Color.White.copy(alpha = 0.14f),
        accent = resolvedAccent,
        onAccent = onAccent,
        glassTint = Color.Black,
        glassTintAlpha = 0.20f,
        dialogColor = Color(0xFF1A1D24).copy(alpha = 0.95f),
        sheetColor = Color(0xFF161920).copy(alpha = 0.96f),
        fieldTintAlpha = 0.22f,
        systemBarColor = lerpColor(Color(0xFF07080C), accent, 0.14f).toArgb()
    ) else GlassColors(
        isDark = false,
        label = Color(0xFF0F131B),
        secondaryLabel = Color(0xFF5B6474),
        separator = Color.Black.copy(alpha = 0.10f),
        accent = resolvedAccent,
        onAccent = onAccent,
        glassTint = Color.White,
        glassTintAlpha = 0.26f,
        dialogColor = Color(0xFFF7F8FC).copy(alpha = 0.96f),
        sheetColor = Color(0xFFF8F9FD).copy(alpha = 0.97f),
        fieldTintAlpha = 0.34f,
        systemBarColor = lerpColor(Color(0xFFF3F5FA), accent, 0.10f).toArgb()
    )
}

/**
 * 玻璃模式下底部浮动 Tab 栏占掉的高度：列表内容要滚到它下面去（底栏是透明的），
 * 但滚到头时最后一行必须落在底栏上方、还能点到，所以给列表底部留这么多。
 * Material 模式下返回 0（那一层由 Scaffold 的 bottomBar 负责）。
 */
@Composable
fun glassBottomBarInset(): Dp {
    if (LocalGlassColors.current == null) return 0.dp
    val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return nav + 88.dp
}

internal fun lerpColor(a: Color, b: Color, t: Float): Color = Color(
    red = a.red + (b.red - a.red) * t,
    green = a.green + (b.green - a.green) * t,
    blue = a.blue + (b.blue - a.blue) * t,
    alpha = a.alpha + (b.alpha - a.alpha) * t
)

/** 把颜色绕色相环转一个角度（0..360），用来从强调色派生氛围光斑的辅色。 */
private fun hueShift(color: Color, degrees: Float): Color {
    val r = color.red
    val g = color.green
    val b = color.blue
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val delta = max - min
    val v = max
    val s = if (max <= 0f) 0f else delta / max
    var h = when {
        delta <= 0f -> 0f
        max == r -> 60f * (((g - b) / delta) % 6f)
        max == g -> 60f * (((b - r) / delta) + 2f)
        else -> 60f * (((r - g) / delta) + 4f)
    }
    if (h < 0f) h += 360f
    h = (h + degrees) % 360f
    if (h < 0f) h += 360f
    return Color.hsv(
        hue = h,
        saturation = (s * 0.92f + 0.08f).coerceIn(0f, 1f),
        value = (v * 0.94f + 0.06f).coerceIn(0f, 1f),
        alpha = color.alpha
    )
}

/** 氛围底图的主底色：亮色是带一点强调色的近白，深色是带一点强调色的近黑。 */
fun glassAmbientBaseColor(dark: Boolean, accent: Color): Color =
    if (dark) lerpColor(Color(0xFF07080C), accent, 0.12f) else lerpColor(Color(0xFFF5F7FB), accent, 0.10f)

/**
 * 液态玻璃模式的氛围底图：柔和渐变 + 几个彩色光斑。
 * 玻璃控件折射的就是这一层（以及用户自己配的花纹/壁纸），所以光斑要铺得有层次。
 * 所有颜色都由强调色派生，换主题色时整张底图跟着变，不会残留固定的紫/蓝/粉。
 */
@Composable
fun GlassAmbientBackground(modifier: Modifier = Modifier, dark: Boolean, accent: Color) {
    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (dark) {
            val base = glassAmbientBaseColor(true, accent)
            val baseMid = lerpColor(Color(0xFF0B0D14), accent, 0.20f)
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(base, baseMid, lerpColor(Color(0xFF08090E), accent, 0.08f)),
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                )
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.46f), accent.copy(alpha = 0.10f), Color.Transparent),
                    center = Offset(w * 0.10f, h * 0.10f),
                    radius = w * 1.05f
                )
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(hueShift(accent, 28f).copy(alpha = 0.34f), Color.Transparent),
                    center = Offset(w * 0.88f, h * 0.30f),
                    radius = w * 0.78f
                )
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(lerpColor(accent, Color.White, 0.30f).copy(alpha = 0.24f), Color.Transparent),
                    center = Offset(w * 0.24f, h * 0.74f),
                    radius = w * 0.80f
                )
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(hueShift(accent, -24f).copy(alpha = 0.20f), Color.Transparent),
                    center = Offset(w * 0.86f, h * 0.94f),
                    radius = w * 0.72f
                )
            )
        } else {
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        glassAmbientBaseColor(false, accent),
                        lerpColor(Color(0xFFF7F5FC), accent, 0.07f),
                        lerpColor(Color(0xFFF2F8FB), accent, 0.10f)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                )
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.38f), accent.copy(alpha = 0.08f), Color.Transparent),
                    center = Offset(w * 0.08f, h * 0.10f),
                    radius = w * 1.05f
                )
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(hueShift(accent, 28f).copy(alpha = 0.40f), Color.Transparent),
                    center = Offset(w * 0.90f, h * 0.28f),
                    radius = w * 0.78f
                )
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(lerpColor(accent, Color.White, 0.42f).copy(alpha = 0.42f), Color.Transparent),
                    center = Offset(w * 0.20f, h * 0.72f),
                    radius = w * 0.80f
                )
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(hueShift(accent, -26f).copy(alpha = 0.32f), Color.Transparent),
                    center = Offset(w * 0.88f, h * 0.92f),
                    radius = w * 0.74f
                )
            )
        }
    }
}


/** 玻璃模式下全局关掉 Material 水波纹：控件按压交给缩放/高光反馈。 */
object GlassNoIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        object : Modifier.Node(), DrawModifierNode {
            override fun ContentDrawScope.draw() {
                drawContent()
            }
        }

    override fun equals(other: Any?): Boolean = other === this

    override fun hashCode(): Int = 0
}
