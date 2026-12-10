package com.zhchmmx.idutmaterial

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.test.core.app.ApplicationProvider
import com.zhchmmx.idut.platform.AndroidContextHolder
import com.zhchmmx.idutmaterial.ui.AppRoot
import com.zhchmmx.idutmaterial.ui.Navigator
import com.zhchmmx.idutmaterial.ui.theme.IdutTheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import java.io.File
import java.io.FileOutputStream

/**
 * 用 Robolectric 把原版迁过来的首页/消息/服务/我的渲染成 PNG，
 * 供人工核对「界面与原版一模一样」。只在本地自查跑，不进 CI 必跑项。
 *
 * 不走 compose-test 的 waitForIdle（原版有 30s/60s 轮询 delay，会永远等不到 idle），
 * 直接 idle 主 Looper 后把 decorView 画进 Bitmap。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class HomeScreenshotTest {

    private fun capture(tab: Int, name: String) {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        AndroidContextHolder.appContext = app
        // Robolectric 不会自动跑 androidx.startup，手动初始化 multiplatform-settings 的 Context。
        com.russhwolf.settings.SettingsInitializer().create(app)

        val controller = Robolectric.buildActivity(ComponentActivity::class.java)
        val activity = controller.get()
        AndroidContextHolder.setActivity(activity)
        controller.setup()
        activity.setContent {
            IdutTheme(dynamicColor = false) {
                AppRoot(navigator = Navigator(activity), startTab = tab)
            }
        }
        shadowOf(Looper.getMainLooper()).idle()
        Thread.sleep(3000)
        shadowOf(Looper.getMainLooper()).idle()

        val view = activity.window.decorView
        if (view.width == 0 || view.height == 0) {
            val dm = activity.resources.displayMetrics
            view.measure(
                View.MeasureSpec.makeMeasureSpec(dm.widthPixels, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(dm.heightPixels, View.MeasureSpec.EXACTLY)
            )
            view.layout(0, 0, view.measuredWidth, view.measuredHeight)
        }
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        val out = File("build/screenshots/$name.png")
        out.parentFile?.mkdirs()
        FileOutputStream(out).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        controller.pause().stop().destroy()
    }

    @Test
    fun captureTabs() {
        capture(0, "home")
        capture(1, "messages")
        capture(2, "services")
        capture(3, "profile")
    }
}