package com.zhchmmx.idutmaterial.data

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.Toast
import com.zhchmmx.idutmaterial.compat.WebHost

actual object DebugOverlay {
private const val TAG_VIEW = "idut_diag_button"

    actual fun attach(activity: WebHost) {
        if (!Diagnostics.enabled(activity)) return
        val name = activity.javaClass.simpleName
        // 扫码页整页是相机取景，挂按钮没意义。
        if (name.contains("Scan") || name.contains("Camera")) return
        val root = activity.window?.decorView as? android.view.ViewGroup ?: return
        if (root.findViewWithTag<View>(TAG_VIEW) != null) return

        val density = activity.resources.displayMetrics.density
        val button = android.widget.TextView(activity).apply {
            tag = TAG_VIEW
            text = "诊断"
            setTextColor(Color.WHITE)
            textSize = 13f
            gravity = Gravity.CENTER
            setPadding((14 * density).toInt(), 0, (14 * density).toInt(), 0)
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = 24 * density
                setColor(Color.parseColor("#1565C0"))
            }
            elevation = 8 * density
            alpha = 1f
            setOnClickListener {
                WebDiagnostics.refreshThen {
                    val text = Diagnostics.snapshot(activity, activity)
                    activity.getSystemService(ClipboardManager::class.java)
                        .setPrimaryClip(ClipData.newPlainText("My大工诊断", text))
                    Toast.makeText(activity, "诊断信息已复制", Toast.LENGTH_SHORT).show()
                }
            }
        }
        val lp = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            (44 * density).toInt()
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.END
            setMargins(0, 0, (16 * density).toInt(), (96 * density).toInt())
        }
        root.addView(button, lp)
    }
}
