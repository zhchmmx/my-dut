@file:OptIn(ExperimentalHazeApi::class)

package com.zhchmmx.idutmaterial.ui.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.SheetState
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zhchmmx.idutmaterial.data.UiStyle
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.glass.hazeGlass

/**
 * 控件的玻璃外壳。
 *
 * 思路和 [AppCard] 一样：Material 模式原样落到 Material 3 组件，玻璃模式自己画一层玻璃，
 * 再把组件自带的容器色换成透明。小控件用 Clear 风格（更透、边缘一圈折射），
 * 大面用 Regular（更散、字更清楚）。
 *
 * 这里所有外壳都不注册折射源，只消费底图和页面内容那两层，
 * 所以控件不会把自己折射进去。
 */

private val Pill = RoundedCornerShape(percent = 50)

/** 玻璃胶囊：按钮、标签这类小控件共用。 */
@Composable
private fun GlassPill(
    onClick: () -> Unit,
    modifier: Modifier,
    tint: Color,
    contentColor: Color,
    clear: Boolean,
    minHeight: Dp,
    contentPadding: PaddingValues,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val state = LocalHazeState.current ?: return
    val skin = rememberGlassSkin(Pill, tint, clear)
    Box(
        modifier = modifier
            .clip(skin.shape)
            .hazeGlass(input = HazeInput.Sources(state), style = skin.style)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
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

// ---------------------------------------------------------------- 按钮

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
        tint = scheme.primary.copy(alpha = if (enabled) 0.66f else 0.3f),
        contentColor = if (enabled) scheme.onPrimary else scheme.onSurface.copy(alpha = 0.38f),
        clear = false,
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
        tint = scheme.secondaryContainer.copy(alpha = 0.5f),
        contentColor = scheme.onSecondaryContainer,
        clear = false,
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
        tint = scheme.surface.copy(alpha = 0.2f),
        contentColor = scheme.primary,
        clear = false,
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
        tint = scheme.surface.copy(alpha = 0.16f),
        contentColor = if (enabled) scheme.primary else scheme.onSurface.copy(alpha = 0.38f),
        clear = false,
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
    if (!glassOn() || LocalHazeState.current == null) {
        IconButton(onClick = onClick, modifier = modifier, enabled = enabled, content = content)
        return
    }
    val scheme = MaterialTheme.colorScheme
    val state = LocalHazeState.current ?: return
    val skin = rememberGlassSkin(Pill, scheme.surface.copy(alpha = 0.18f), clear = false)
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(skin.shape)
            .hazeGlass(input = HazeInput.Sources(state), style = skin.style)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(
            LocalContentColor provides if (enabled) scheme.onSurface else scheme.onSurface.copy(alpha = 0.38f)
        ) {
            content()
        }
    }
}

// ---------------------------------------------------------------- 标签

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
        tint = if (selected) scheme.primary.copy(alpha = 0.6f) else scheme.surface.copy(alpha = 0.22f),
        contentColor = if (selected) scheme.onPrimary else scheme.onSurface,
        clear = false,
        minHeight = 32.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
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
        if (checked) scheme.primary.copy(alpha = 0.62f) else scheme.surface.copy(alpha = 0.34f)
    )
    val progress by animateFloatAsState(if (checked) 1f else 0f, label = "glassSwitch")
    Box(
        modifier = modifier
            .size(width = 52.dp, height = 32.dp)
            .clip(skin.shape)
            .hazeGlass(input = HazeInput.Sources(state), style = skin.style)
            .clickable(role = Role.Switch) { onCheckedChange(!checked) }
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = 2.dp + 20.dp * progress)
                .size(28.dp)
                .clip(CircleShape)
                .background(Color.White)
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
    val skin = rememberGlassSkin(Pill, scheme.surface.copy(alpha = 0.3f), clear = false)
    Box(
        modifier = modifier
            .clip(skin.shape)
            .hazeGlass(input = HazeInput.Sources(state), style = skin.style)
            .padding(horizontal = 12.dp)
    ) {
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = scheme.primary,
                activeTrackColor = scheme.primary.copy(alpha = 0.72f),
                inactiveTrackColor = scheme.onSurface.copy(alpha = 0.2f)
            )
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
    shape: Shape = OutlinedTextFieldDefaults.shape,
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
    val rounded = shape as? RoundedCornerShape ?: RoundedCornerShape(14.dp)
    val skin = rememberGlassSkin(rounded, scheme.surface.copy(alpha = 0.36f))
    Box(
        modifier = modifier
            .clip(skin.shape)
            .hazeGlass(input = HazeInput.Sources(state), style = skin.style)
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = label,
            placeholder = placeholder,
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            singleLine = singleLine,
            shape = shape,
            keyboardOptions = keyboardOptions,
            visualTransformation = visualTransformation,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                focusedBorderColor = Color.Transparent,
                unfocusedBorderColor = Color.Transparent,
                cursorColor = scheme.primary,
                focusedLabelColor = scheme.primary,
                unfocusedLabelColor = scheme.onSurfaceVariant
            )
        )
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
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            content()
        }
    }
}

// ---------------------------------------------------------------- 弹窗

// 弹窗在自己的窗口里，取不到 App 的折射源，所以只能做半透明，不是真折射。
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
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        modifier = modifier,
        dismissButton = dismissButton,
        title = title,
        text = text,
        containerColor = scheme.surface.copy(alpha = 0.82f)
    )
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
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
            content = { content() }
        )
        return
    }
    val scheme = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = scheme.surface.copy(alpha = 0.82f),
        content = { content() }
    )
}

// ---------------------------------------------------------------- 底部导航

/**
 * 底部导航。玻璃模式下换成 iOS 26 那种浮在内容上方的玻璃胶囊，
 * 仍然占 Scaffold 的 bottomBar 槽位，所以页面布局不用改。
 */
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
    val skin = rememberGlassSkin(Pill, MaterialTheme.colorScheme.surface.copy(alpha = 0.42f))
    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(skin.shape)
                .hazeGlass(input = HazeInput.Sources(state), style = skin.style)
                .padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            content()
        }
    }
}

@Composable
fun RowScope.AppNavigationBarItem(
    selected: Boolean,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!glassOn() || LocalHazeState.current == null) {
        NavigationBarItem(
            selected = selected,
            onClick = onClick,
            icon = icon,
            label = label,
            modifier = modifier
        )
        return
    }
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .weight(1f)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .clip(Pill)
                .background(if (selected) scheme.primary.copy(alpha = 0.34f) else Color.Transparent)
                .padding(horizontal = 16.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            CompositionLocalProvider(
                LocalContentColor provides if (selected) scheme.onSurface else scheme.onSurfaceVariant
            ) {
                icon()
            }
        }
        Spacer(Modifier.height(3.dp))
        CompositionLocalProvider(
            LocalContentColor provides if (selected) scheme.onSurface else scheme.onSurfaceVariant
        ) {
            ProvideTextStyle(MaterialTheme.typography.labelMedium) {
                label()
            }
        }
    }
}
