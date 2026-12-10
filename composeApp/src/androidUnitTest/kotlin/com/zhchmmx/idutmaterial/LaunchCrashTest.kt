package com.zhchmmx.idutmaterial

import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.zhchmmx.idut.platform.AndroidContextHolder
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode

/**
 * 真启动回归：用 manifest 里真实的 IDUTApp + MainActivity 走完整生命周期，
 * 复现「真机打开即闪退」。截图测试用的是裸 ComponentActivity，覆盖不到这条路径。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class LaunchCrashTest {

    @Test
    fun realLaunch() {
        doLaunch()
    }

    @Test
    @Config(sdk = [35])
    fun realLaunch35() {
        doLaunch()
    }

    private fun doLaunch() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        println("APPLICATION_CLASS=" + app.javaClass.name)
        AndroidContextHolder.appContext = app
        com.russhwolf.settings.SettingsInitializer().create(app)

        val controller = Robolectric.buildActivity(MainActivity::class.java)
        controller.setup()
        shadowOf(Looper.getMainLooper()).idle()
        Thread.sleep(2000)
        shadowOf(Looper.getMainLooper()).idle()
        println("LAUNCH_OK activity=" + controller.get().javaClass.name)
    }
}