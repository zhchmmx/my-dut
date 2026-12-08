package com.zhchmmx.idut.platform

import android.annotation.SuppressLint
import android.app.Activity
import android.os.Build
import android.view.Gravity
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import android.widget.FrameLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.lang.ref.WeakReference
import java.security.KeyFactory
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import kotlin.coroutines.resume
import android.util.Base64 as AndroidBase64

actual object DeviceInfo {
    actual val osVersion: String get() = Build.VERSION.RELEASE.orEmpty()
    actual val model: String get() = Build.MODEL.orEmpty()
}

/** Application / 当前 Activity 引用，供隐藏 WebView 与存储使用。 */
@SuppressLint("StaticFieldLeak")
object AndroidContextHolder {
    lateinit var appContext: android.content.Context
    private var activityRef: WeakReference<Activity>? = null

    fun setActivity(activity: Activity?) {
        activityRef = activity?.let { WeakReference(it) }
    }

    fun activity(): Activity? = activityRef?.get()
}

actual object CookieBridge {

    private fun manager(): CookieManager = CookieManager.getInstance()

    actual fun setAcceptCookie() {
        manager().setAcceptCookie(true)
    }

    actual fun setCookie(url: String, value: String) {
        manager().setCookie(url, value)
    }

    actual fun getCookie(url: String): String? = manager().getCookie(url)

    actual suspend fun flush() {
        manager().flush()
    }

    actual suspend fun clearAll() {
        suspendCancellableCoroutine { cont ->
            manager().removeAllCookies {
                manager().flush()
                cont.resume(Unit)
            }
        }
    }

    actual suspend fun syncFromPlatform() {
        // Android 直接读 CookieManager，无需镜像同步。
    }
}

actual object RsaCipher {

    /** 与 APK 内硬编码的 RSA 公钥一致（X.509 SubjectPublicKeyInfo）。 */
    private const val RSA_PUBLIC_KEY =
        "MIGfMA0GCSqGSIb3DQEBAQUAA4GNADCBiQKBgQC56WdUBaNlw4hSWqmccMHk/1u1L4KGch60ewyB0TdLD80hNfuoP8ddXv" +
            "+Ql5de5fmMrlHoX9+fSlCsO7J0/fcDl2GjpgpgBT1wdEPBis4sGmAGzAJ+prIJxjXVmpJFl3ldzqzqA2LGGS/nASPZP" +
            "/z9zhKDv1Z2BFj62RjNSgXIkQIDAQAB"

    actual fun encryptPkcs1(data: ByteArray): ByteArray {
        val keyBytes = AndroidBase64.decode(RSA_PUBLIC_KEY, AndroidBase64.DEFAULT)
        val publicKey = KeyFactory.getInstance("RSA")
            .generatePublic(X509EncodedKeySpec(keyBytes))
        val cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding")
        cipher.init(Cipher.ENCRYPT_MODE, publicKey)
        return cipher.doFinal(data)
    }
}

actual class HiddenWebEngine internal constructor(
    private val view: WebView,
    private val attachedTo: Activity?
) {
    actual suspend fun load(url: String) = withContext(Dispatchers.Main) {
        view.loadUrl(url)
    }

    actual suspend fun evalJs(script: String): String? = withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { cont ->
            view.evaluateJavascript(script) { raw ->
                cont.resume(raw)
            }
        }
    }

    actual suspend fun currentUrl(): String? = withContext(Dispatchers.Main) { view.url }

    actual suspend fun destroy() = withContext(Dispatchers.Main) {
        view.stopLoading()
        (view.parent as? ViewGroup)?.removeView(view)
        view.destroy()
    }
}

@SuppressLint("SetJavaScriptEnabled")
actual suspend fun createHiddenWebEngine(userAgent: String): HiddenWebEngine =
    withContext(Dispatchers.Main) {
        val activity = AndroidContextHolder.activity()
        val context = activity ?: AndroidContextHolder.appContext
        val view = WebView(context)
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(view, true)
        }
        with(view.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            cacheMode = WebSettings.LOAD_DEFAULT
            userAgentString = userAgent
            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            loadWithOverviewMode = true
            useWideViewPort = true
        }
        view.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        view.alpha = 0.01f
        view.isClickable = false
        view.isFocusable = false

        if (activity != null) {
            // 与原工程一致：移出屏幕但挂在 Activity 上，保证页面正常渲染与执行 JS。
            val density = activity.resources.displayMetrics.density
            val width = (360 * density).toInt()
            val height = (640 * density).toInt()
            val params = FrameLayout.LayoutParams(width, height).apply {
                gravity = Gravity.TOP or Gravity.START
                leftMargin = -width
            }
            activity.addContentView(view, params)
            view.translationX = -10000f
        }
        HiddenWebEngine(view, activity)
    }