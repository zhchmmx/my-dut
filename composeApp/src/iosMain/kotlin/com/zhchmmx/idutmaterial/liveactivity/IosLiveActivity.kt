package com.zhchmmx.idutmaterial.liveactivity

/**
 * 校园跑「实时活动」的 iOS 对应实现。
 *
 * Android 侧是前台服务 + 持续通知（CampusRunService）；iOS 的等价物是
 * ActivityKit Live Activity。ActivityKit 的 UI 必须在 Swift/SwiftUI 扩展里声明，
 * 因此 Kotlin 这里只负责把状态推给 Swift 桥（iosApp 注入 [bridge]），
 * 由 Swift 侧调用 ActivityKit 开始/更新/结束实时活动。
 */
object IosLiveActivity {

    /** Swift 侧注入的实时活动桥。未注入时（如未集成扩展）静默降级。 */
    var bridge: Bridge? = null

    interface Bridge {
        fun start()
        fun update(elapsedSeconds: Long, distanceMeters: Long)
        fun stop()
    }

    fun start() { bridge?.start() }

    fun update(elapsedSeconds: Long, distanceMeters: Long) {
        bridge?.update(elapsedSeconds, distanceMeters)
    }

    fun stop() { bridge?.stop() }
}