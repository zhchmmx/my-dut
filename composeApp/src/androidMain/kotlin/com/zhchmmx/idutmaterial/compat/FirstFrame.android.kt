package com.zhchmmx.idutmaterial.compat

import android.view.Choreographer
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * 等两帧：第一帧是当前正在走的这一帧，第二帧回调时首帧已经绘制到屏幕上。
 * 超时 1.5s 兜底，避免无窗口场景（如后台启动）永远挂住。
 */
actual suspend fun awaitFirstFrame() {
    suspendCancellableCoroutine { cont ->
        val choreographer = Choreographer.getInstance()
        var disposed = false
        var frames = 0
        val frameCallback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (disposed) return
                frames++
                if (frames < 2) {
                    choreographer.postFrameCallback(this)
                } else if (cont.isActive) {
                    cont.resume(Unit)
                }
            }
        }
        choreographer.postFrameCallback(frameCallback)

        val timeout = android.os.Handler(android.os.Looper.getMainLooper())
        val timeoutRunnable = Runnable {
            if (!disposed && cont.isActive) cont.resume(Unit)
        }
        timeout.postDelayed(timeoutRunnable, 1500L)

        cont.invokeOnCancellation {
            disposed = true
            choreographer.removeFrameCallback(frameCallback)
            timeout.removeCallbacks(timeoutRunnable)
        }
    }
}
