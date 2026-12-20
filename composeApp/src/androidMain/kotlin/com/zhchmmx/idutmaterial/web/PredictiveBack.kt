package com.zhchmmx.idutmaterial.web

import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.activity.BackEventCompat

/**
 * 网页页面的预测式返回反馈：手势拖动时让整页跟着进度轻微位移、缩小和变淡，
 * 松手取消时回弹，确认返回时立刻复位（随后 WebView 自己回退历史）。
 */
internal fun View.applyPredictiveBackProgress(progress: Float, swipeEdge: Int) {
    val fraction = progress.coerceIn(0f, 1f)
    animate().cancel()
    val direction = if (swipeEdge == BackEventCompat.EDGE_LEFT) 1f else -1f
    translationX = direction * fraction * 28f * resources.displayMetrics.density
    val scale = 1f - 0.06f * fraction
    scaleX = scale
    scaleY = scale
    alpha = 1f - 0.10f * fraction
}

internal fun View.resetPredictiveBack(animated: Boolean) {
    if (!animated) {
        animate().cancel()
        translationX = 0f
        scaleX = 1f
        scaleY = 1f
        alpha = 1f
        return
    }
    animate()
        .translationX(0f)
        .scaleX(1f)
        .scaleY(1f)
        .alpha(1f)
        .setDuration(180L)
        .setInterpolator(DecelerateInterpolator())
        .start()
}
