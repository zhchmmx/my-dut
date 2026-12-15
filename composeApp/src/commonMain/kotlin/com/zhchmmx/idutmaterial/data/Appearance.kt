package com.zhchmmx.idutmaterial.data

import com.zhchmmx.idutmaterial.compat.applicationContext
import com.zhchmmx.idutmaterial.compat.getSharedPreferences

import com.zhchmmx.idutmaterial.compat.PlatformContext as Context
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import com.zhchmmx.idutmaterial.compat.CacheFiles
import com.zhchmmx.idutmaterial.compat.prepareBackgroundImage

enum class ThemeMode(val label: String) {
    SYSTEM("跟随系统"),
    LIGHT("亮色"),
    DARK("暗色")
}

/** 强调色。WALLPAPER 表示走系统的壁纸取色（Android 12+）。 */
enum class AccentColor(val label: String, val argb: Long) {
    WALLPAPER("跟随壁纸", 0L),
    DUT_BLUE("大工蓝", 0xFF0056A6),
    TEAL("青", 0xFF00695C),
    GREEN("绿", 0xFF2E7D32),
    PURPLE("紫", 0xFF6750A4),
    ORANGE("橙", 0xFFA85B00),
    ROSE("玫红", 0xFFB3265B),
    CUSTOM("自定义", 0L)
}

/** 界面外壳风格。MATERIAL 走原来的 Material 3 组件，LIQUID_GLASS 走 Haze 玻璃外壳。 */
enum class UiStyle(val label: String) {
    MATERIAL("Material"),
    LIQUID_GLASS("液态玻璃")
}

enum class BackgroundStyle(val label: String) {
    NONE("无"),
    PATTERN("花纹"),
    IMAGE("图片")
}

enum class PatternStyle(val label: String) {
    MAGNOLIA("玉兰"),
    DUT("大工")
}

data class Appearance(
    val mode: ThemeMode = ThemeMode.SYSTEM,
    val uiStyle: UiStyle = UiStyle.MATERIAL,
    val accent: AccentColor = AccentColor.WALLPAPER,
    val style: BackgroundStyle = BackgroundStyle.NONE,
    val pattern: PatternStyle = PatternStyle.MAGNOLIA,
    /** 自定义强调色的 ARGB，AccentColor.CUSTOM 时生效 */
    val customAccent: Long = 0xFF0056A6,
    val imagePath: String? = null,
    /** 0..100 */
    val opacity: Int = 26,
    /** 0.3..3，1 表示刚好铺满整屏 */
    val imageScale: Float = 1f,
    /** 图片模糊半径，单位 dp，0 表示不模糊 */
    val blurRadius: Int = 0,
    /** 图片拖动位置，-1..1，表示可用边距的比例 */
    val imageOffsetX: Float = 0f,
    val imageOffsetY: Float = 0f
)

/**
 * 外观设置。全 App 共用一个状态，改完立即重组，不用重启 Activity。
 */
object AppearanceStore {

    private const val PREFS = "appearance"
    private const val KEY_MODE = "theme_mode"
    private const val KEY_UI_STYLE = "ui_style"
    private const val KEY_ACCENT = "accent"
    private const val KEY_STYLE = "bg_style"
    private const val KEY_PATTERN = "bg_pattern"
    private const val KEY_CUSTOM_ACCENT = "accent_custom"
    private const val KEY_IMAGE = "bg_image"
    private const val KEY_OPACITY = "bg_opacity"
    private const val KEY_SCALE = "bg_scale"
    private const val KEY_BLUR = "bg_blur"
    private const val KEY_BLUR_RADIUS = "bg_blur_radius"
    private const val KEY_OFFSET_X = "bg_offset_x"
    private const val KEY_OFFSET_Y = "bg_offset_y"

    private val state = mutableStateOf(Appearance())
    private var loaded = false

    fun state(context: Context): State<Appearance> {
        ensure(context)
        return state
    }

    fun current(context: Context): Appearance {
        ensure(context)
        return state.value
    }

    fun update(context: Context, block: (Appearance) -> Appearance) {
        ensure(context)
        val next = block(state.value)
        state.value = next
        persist(context, next)
    }

    private fun ensure(context: Context) {
        if (loaded) return
        loaded = true
        state.value = read(context.applicationContext)
    }

    private fun read(context: Context): Appearance {
        val prefs = context.getSharedPreferences(PREFS, 0)
        fun <T : Enum<T>> enumOf(raw: String?, values: Array<T>, fallback: T): T =
            values.firstOrNull { it.name == raw } ?: fallback
        val image = prefs.getString(KEY_IMAGE, null)?.takeIf { CacheFiles.exists(it) }
        val rawAccent = enumOf(
            prefs.getString(KEY_ACCENT, null),
            AccentColor.entries.toTypedArray(),
            AccentColor.WALLPAPER
        )
        return Appearance(
            mode = enumOf(prefs.getString(KEY_MODE, null), ThemeMode.entries.toTypedArray(), ThemeMode.SYSTEM),
            uiStyle = enumOf(prefs.getString(KEY_UI_STYLE, null), UiStyle.entries.toTypedArray(), UiStyle.MATERIAL),
            accent = if (!com.zhchmmx.idutmaterial.compat.supportsWallpaperAccent &&
                rawAccent == AccentColor.WALLPAPER
            ) {
                AccentColor.DUT_BLUE
            } else {
                rawAccent
            },
            style = enumOf(prefs.getString(KEY_STYLE, null), BackgroundStyle.entries.toTypedArray(), BackgroundStyle.NONE),
            pattern = enumOf(prefs.getString(KEY_PATTERN, null), PatternStyle.entries.toTypedArray(), PatternStyle.MAGNOLIA),
            customAccent = prefs.getLong(KEY_CUSTOM_ACCENT, 0xFF0056A6),
            imagePath = image,
            opacity = prefs.getInt(KEY_OPACITY, 26).coerceIn(0, 100),
            imageScale = prefs.getFloat(KEY_SCALE, 1f).coerceIn(0.3f, 3f),
            blurRadius = prefs.getInt(
                KEY_BLUR_RADIUS,
                if (prefs.getBoolean(KEY_BLUR, false)) 22 else 0
            ).coerceIn(0, 30),
            imageOffsetX = prefs.getFloat(KEY_OFFSET_X, 0f).coerceIn(-3f, 3f),
            imageOffsetY = prefs.getFloat(KEY_OFFSET_Y, 0f).coerceIn(-3f, 3f)
        )
    }

    private fun persist(context: Context, value: Appearance) {
        context.getSharedPreferences(PREFS, 0).edit()
            .putString(KEY_MODE, value.mode.name)
            .putString(KEY_UI_STYLE, value.uiStyle.name)
            .putString(KEY_ACCENT, value.accent.name)
            .putString(KEY_STYLE, value.style.name)
            .putString(KEY_PATTERN, value.pattern.name)
            .putLong(KEY_CUSTOM_ACCENT, value.customAccent)
            .putString(KEY_IMAGE, value.imagePath)
            .putInt(KEY_OPACITY, value.opacity)
            .putFloat(KEY_SCALE, value.imageScale)
            .putInt(KEY_BLUR_RADIUS, value.blurRadius)
            .putFloat(KEY_OFFSET_X, value.imageOffsetX)
            .putFloat(KEY_OFFSET_Y, value.imageOffsetY)
            .apply()
    }
}

/** 自定义背景图：统一压到 1600px 内、转 JPEG 存私有目录，避免大图吃内存。 */
object BackgroundImageStore {

    private const val MAX_EDGE = 1600

    /**
     * 每次存一个新文件名。之前固定叫 background.jpg，换图后路径没变，
     * Compose 里按 path 缓存的 Bitmap 就不会重新解码，界面上还是旧图。
     */
    fun save(context: Context, bytes: ByteArray): String? {
        return runCatching {
            val prepared = prepareBackgroundImage(bytes, MAX_EDGE) ?: return null
            val name = "background_${com.zhchmmx.idut.util.nowMillis()}.jpg"
            CacheFiles.write(name, prepared)
            // 只留最新这张，历史文件顺手删掉
            CacheFiles.listNames("background").forEach { old ->
                if (old != name) CacheFiles.delete(old)
            }
            name
        }.getOrNull()
    }

    fun clear(context: Context) {
        runCatching {
            CacheFiles.listNames("background").forEach { CacheFiles.delete(it) }
        }
    }
}
