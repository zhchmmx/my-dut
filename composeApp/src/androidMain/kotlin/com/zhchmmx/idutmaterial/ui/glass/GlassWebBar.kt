package com.zhchmmx.idutmaterial.ui.glass

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.view.Gravity
import android.view.Menu
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.styropyr0.prismal.PrismalBackdrop
import com.styropyr0.prismal.components.PrismalGlassButton
import com.styropyr0.prismal.components.PrismalGlassMenuItem
import com.styropyr0.prismal.depth.PrismalDepthShadow
import com.styropyr0.prismal.drawPrismalGlass
import com.styropyr0.prismal.effects.applyPrismalGlassEffects
import com.styropyr0.prismal.shapes.PrismalCapsule
import com.styropyr0.prismal.shapes.PrismalRoundedRectangle
import com.styropyr0.prismal.sources.prismalGlassLayer
import com.styropyr0.prismal.sources.rememberPrismalGlassLayer
import com.zhchmmx.idutmaterial.compat.ProvideAppDarkTheme
import com.zhchmmx.idutmaterial.data.AccentColor
import com.zhchmmx.idutmaterial.data.AppearanceStore
import com.zhchmmx.idutmaterial.data.ThemeMode

/** 网页页右上角三点菜单里的一项。 */
data class GlassWebMenuItem(val id: Int, val title: String)

private val DutBlueFallback = Color(0xFF0056A6)

@Composable
private fun rememberGlassColors(): GlassColors {
    val context = LocalContext.current
    val appearance = AppearanceStore.state(context).value
    val dark = when (appearance.mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val accent = when (appearance.accent) {
        AccentColor.CUSTOM -> Color(appearance.customAccent)
        AccentColor.WALLPAPER -> DutBlueFallback
        else -> Color(appearance.accent.argb)
    }
    return glassColorsFor(dark, accent)
}

/** 非 Compose 环境（Activity 里设窗口/背景色）用的玻璃色板，亮暗按应用自己的主题模式算。 */
fun glassColorsForContext(context: Context): GlassColors {
    val appearance = AppearanceStore.current(context)
    val dark = when (appearance.mode) {
        ThemeMode.SYSTEM -> (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val accent = when (appearance.accent) {
        AccentColor.CUSTOM -> Color(appearance.customAccent)
        AccentColor.WALLPAPER -> DutBlueFallback
        else -> Color(appearance.accent.argb)
    }
    return glassColorsFor(dark, accent)
}

/** 网页页顶栏后面那块底色（氛围底图的主底色），按应用主题亮暗取。 */
fun glassWebBackgroundColor(context: Context): Int {
    val gc = glassColorsForContext(context)
    return glassAmbientBaseColor(gc.isDark, gc.accent).toArgb()
}

@Composable
private fun GlassCircleButton(
    onClick: () -> Unit,
    backdrop: PrismalBackdrop,
    tint: Color,
    tintAlpha: Float,
    content: @Composable () -> Unit
) {
    PrismalGlassButton(
        onClick = onClick,
        backdrop = backdrop,
        modifier = Modifier.sizeIn(minWidth = 44.dp, minHeight = 44.dp),
        height = null,
        tint = tint,
        tintAlpha = tintAlpha,
        shape = { PrismalCapsule() },
        blurRadius = 9.dp,
        refractionHeight = 10.dp,
        refractionAmount = 18.dp,
        pressLift = 3.dp,
        contentPadding = PaddingValues(0.dp),
        horizontalArrangement = Arrangement.Center,
        depthShadow = { PrismalDepthShadow(radius = 12.dp, color = Color.Black.copy(alpha = 0.10f)) },
        content = { content() }
    )
}

/**
 * 悬浮玻璃顶栏：左边一个独立圆形返回按钮，中间标题，右边一个独立圆形三点按钮。
 *
 * 玻璃控件必须和「被采样的图层」是兄弟关系，不能放进图层里面——
 * 否则玻璃会去采样一个正在录制中的图层，直接崩。
 */
@Composable
private fun GlassWebBarContent(
    title: String,
    onBack: () -> Unit,
    onMore: () -> Unit
) {
    val gc = rememberGlassColors()
    val layer = rememberPrismalGlassLayer()
    ProvideAppDarkTheme(gc.isDark) {
    Box(modifier = Modifier.fillMaxWidth()) {
        // 只录背景：顶部渐隐遮罩 + 一点强调色光晕，玻璃按钮折射的就是这层。
        Box(modifier = Modifier.matchParentSize().prismalGlassLayer(layer)) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            0f to gc.glassTint.copy(alpha = 0.74f),
                            0.72f to gc.glassTint.copy(alpha = 0.46f),
                            1f to gc.glassTint.copy(alpha = 0f)
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(gc.accent.copy(alpha = 0.20f), Color.Transparent),
                            center = Offset(120f, 0f),
                            radius = 520f
                        )
                    )
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassCircleButton(
                onClick = onBack,
                backdrop = layer,
                tint = gc.glassTint,
                tintAlpha = gc.glassTintAlpha
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "返回",
                    tint = gc.label
                )
            }
            Text(
                text = title,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                color = gc.label,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            GlassCircleButton(
                onClick = onMore,
                backdrop = layer,
                tint = gc.glassTint,
                tintAlpha = gc.glassTintAlpha
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "更多",
                    tint = gc.label
                )
            }
        }
    }
    }
}

/** 三点菜单：盖在网页上的全屏覆盖层，面板从右上角按钮位置放大弹出。 */
@Composable
private fun GlassWebMenuOverlay(
    token: Int,
    items: List<GlassWebMenuItem>,
    onDismiss: () -> Unit,
    onPick: (Int) -> Unit
) {
    // 每次打开都换一个 token，让入场动画的状态重置，否则只有第一次有动画。
    key(token) {
        GlassWebMenuOverlayBody(items = items, onDismiss = onDismiss, onPick = onPick)
    }
}

@Composable
private fun GlassWebMenuOverlayBody(
    items: List<GlassWebMenuItem>,
    onDismiss: () -> Unit,
    onPick: (Int) -> Unit
) {
    val gc = rememberGlassColors()
    val density = LocalDensity.current
    val layer = rememberPrismalGlassLayer()
    ProvideAppDarkTheme(gc.isDark) {
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val scale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.55f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow),
        label = "menuIn"
    )
    val alpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(140),
        label = "menuAlpha"
    )
    val shape = PrismalRoundedRectangle(26.dp)
    Box(modifier = Modifier.fillMaxSize()) {
        // 只录背景：压暗 + 面板位置的一点光晕。玻璃面板和它必须是兄弟。
        Box(modifier = Modifier.matchParentSize().prismalGlassLayer(layer)) {
            Box(modifier = Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.20f)))
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 96.dp, end = 24.dp)
                    .size(360.dp)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(gc.accent.copy(alpha = 0.42f), Color.Transparent)
                        )
                    )
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 58.dp, end = 12.dp)
                .widthIn(min = 200.dp, max = 280.dp)
                .graphicsLayer {
                    transformOrigin = TransformOrigin(1f, 0f)
                    scaleX = scale
                    scaleY = scale
                    this.alpha = alpha
                }
                .drawPrismalGlass(
                    backdrop = layer,
                    shape = { shape },
                    effects = {
                        applyPrismalGlassEffects(
                            density = density,
                            adaptiveLuminance = false,
                            luminance = 0.5f,
                            blurRadiusPx = with(density) { 20.dp.toPx() },
                            refractionHeightPx = with(density) { 16.dp.toPx() },
                            refractionAmountPx = with(density) { 30.dp.toPx() },
                            useVibrancy = true
                        )
                    },
                    onDrawSurface = { drawRect(gc.dialogColor.copy(alpha = 0.55f)) }
                )
                .padding(vertical = 8.dp)
        ) {
            items.forEach { item ->
                PrismalGlassMenuItem(
                    text = item.title,
                    onClick = { onPick(item.id) },
                    textColor = gc.label
                )
            }
        }
    }
    }
}

/**
 * 给 View 体系的网页页（WebActivity / SportsWebActivity）挂上悬浮玻璃顶栏。
 * 顶栏是一个只占顶部一条的 ComposeView；三点菜单打开时才显示一个全屏 ComposeView 覆盖层。
 */
class GlassWebBarHost(
    activity: Activity,
    private val onBack: () -> Unit,
    private val onMenuItem: (Int) -> Unit
) {
    private val barView = ComposeView(activity)
    private val menuView = ComposeView(activity)
    private var title by mutableStateOf("")
    private var items by mutableStateOf<List<GlassWebMenuItem>>(emptyList())
    private var openToken by mutableIntStateOf(0)

    fun attach(container: ViewGroup) {
        barView.setContent {
            GlassWebBarContent(title = title, onBack = onBack, onMore = ::openMenu)
        }
        container.addView(
            barView,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP
            )
        )
        container.addView(
            menuView,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        menuView.visibility = View.GONE
    }

    fun updateTitle(value: String) {
        title = value
    }

    fun syncMenu(menu: Menu) {
        items = (0 until menu.size()).mapNotNull { index ->
            val item = menu.getItem(index)
            GlassWebMenuItem(item.itemId, item.title?.toString().orEmpty())
        }
    }

    private fun openMenu() {
        if (items.isEmpty()) return
        openToken += 1
        menuView.setContent {
            GlassWebMenuOverlay(
                token = openToken,
                items = items,
                onDismiss = { menuView.visibility = View.GONE },
                onPick = { id ->
                    menuView.visibility = View.GONE
                    onMenuItem(id)
                }
            )
        }
        menuView.visibility = View.VISIBLE
    }
}
