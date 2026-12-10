package com.zhchmmx.idutmaterial.liveactivity

import platform.Foundation.NSNotificationCenter

/**
 * 校园跑「实时活动」的 iOS 对应实现。
 *
 * Android 侧是前台服务 + 持续通知（CampusRunService）；iOS 的等价物是
 * ActivityKit Live Activity。ActivityKit 的 UI 必须在 Swift/SwiftUI 扩展里声明，
 * 因此 Kotlin 这里只通过 NotificationCenter 把开始/更新/结束事件交给 Swift 桥。
 */
object IosLiveActivity {

    private const val START = "CampusRunLiveActivityStart"
    private const val UPDATE = "CampusRunLiveActivityUpdate"
    private const val STOP = "CampusRunLiveActivityStop"

    fun start() {
        NSNotificationCenter.defaultCenter.postNotificationName(
            START,
            `object` = null,
            userInfo = null
        )
    }

    fun update(
        distanceMeters: Int,
        goalMeters: Int,
        isRunning: Boolean,
        isCompleted: Boolean,
        status: String
    ) {
        NSNotificationCenter.defaultCenter.postNotificationName(
            UPDATE,
            `object` = null,
            userInfo = mapOf<Any?, Any?>(
                "distanceMeters" to distanceMeters,
                "goalMeters" to goalMeters,
                "isRunning" to isRunning,
                "isCompleted" to isCompleted,
                "status" to status
            )
        )
    }

    fun stop() {
        NSNotificationCenter.defaultCenter.postNotificationName(
            STOP,
            `object` = null,
            userInfo = null
        )
    }
}
