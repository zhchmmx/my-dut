package com.zhchmmx.idutmaterial.compat

import com.zhchmmx.idut.json.JSONObject
import com.zhchmmx.idut.platform.CookieBridge
import com.zhchmmx.idut.util.Prefs
import com.zhchmmx.idut.util.formDecode
import com.zhchmmx.idut.util.formEncode
import com.zhchmmx.idut.util.nowMillis
import kotlin.io.encoding.Base64 as KBase64
import kotlin.io.encoding.ExperimentalEncodingApi

/** android.content.SharedPreferences 的替身，底层 multiplatform-settings。 */
interface SharedPreferences {
    fun getString(key: String, def: String?): String?
    fun getInt(key: String, def: Int): Int
    fun getLong(key: String, def: Long): Long
    fun getBoolean(key: String, def: Boolean): Boolean
    fun getFloat(key: String, def: Float): Float
    fun contains(key: String): Boolean
    fun edit(): Editor
    interface Editor {
        fun putString(key: String, value: String?): Editor
        fun putInt(key: String, value: Int): Editor
        fun putLong(key: String, value: Long): Editor
        fun putBoolean(key: String, value: Boolean): Editor
        fun putFloat(key: String, value: Float): Editor
        fun remove(key: String): Editor
        fun clear(): Editor
        fun apply()
        fun commit(): Boolean
    }
}

private class PrefsBacked(private val prefs: Prefs) : SharedPreferences {
    override fun getString(key: String, def: String?): String? = prefs.getString(key, def)
    override fun getInt(key: String, def: Int): Int = prefs.getLong(key, def.toLong()).toInt()
    override fun getLong(key: String, def: Long): Long = prefs.getLong(key, def)
    override fun getBoolean(key: String, def: Boolean): Boolean = prefs.getBoolean(key, def)
    override fun getFloat(key: String, def: Float): Float =
        prefs.getString(key, null)?.toFloatOrNull() ?: def
    override fun contains(key: String): Boolean = prefs.getString(key, null) != null
    override fun edit(): SharedPreferences.Editor = EditorImpl()
    private inner class EditorImpl : SharedPreferences.Editor {
        private val e = prefs.edit()
        override fun putString(key: String, value: String?) = mutate { e.putString(key, value) }
        override fun putInt(key: String, value: Int) = mutate { e.putLong(key, value.toLong()) }
        override fun putLong(key: String, value: Long) = mutate { e.putLong(key, value) }
        override fun putBoolean(key: String, value: Boolean) = mutate { e.putBoolean(key, value) }
        override fun putFloat(key: String, value: Float) = mutate { e.putString(key, value.toString()) }
        override fun remove(key: String) = mutate { e.remove(key) }
        override fun clear() = mutate { e.clear() }
        override fun apply() { e.apply() }
        override fun commit(): Boolean { e.apply(); return true }
        private fun mutate(block: () -> Unit): SharedPreferences.Editor { block(); return this }
    }
}

fun PlatformContext.getSharedPreferences(name: String, mode: Int): SharedPreferences =
    PrefsBacked(Prefs(name))

/** android.webkit.CookieManager 的替身（同步读走内存镜像，写异步落平台）。 */
object CookieManager {
    private var instance: CookieManager? = null
    fun getInstance(): CookieManager = this
    fun setAcceptCookie(accept: Boolean) { CookieBridge.setAcceptCookie() }
    fun setCookie(url: String, value: String) { CookieBridge.setCookie(url, value) }
    fun getCookie(url: String): String? = CookieBridge.getCookie(url)
    fun removeAllCookies(callback: ((Boolean) -> Unit)? = null) {
        // 原版在 IO 线程调用；这里同步清镜像，平台侧异步清理。
        com.zhchmmx.idut.platform.CookieCleanup.request()
        callback?.invoke(true)
    }
    fun flush() { CookieBridge.flushAsync() }
}

/** android.util.Base64 替身。 */
object Base64 {
    const val DEFAULT = 0
    const val NO_WRAP = 2
    const val URL_SAFE = 8
    const val NO_PADDING = 1

    @OptIn(ExperimentalEncodingApi::class)
    fun encodeToString(input: ByteArray, flags: Int): String {
        val urlSafe = flags and URL_SAFE != 0
        val pad = flags and NO_PADDING == 0
        val b64 = if (urlSafe) KBase64.UrlSafe else KBase64.Default
        val enc = if (pad) b64 else b64.withPadding(KBase64.PaddingOption.ABSENT)
        return enc.encode(input)
    }

    @OptIn(ExperimentalEncodingApi::class)
    fun decode(str: String, flags: Int): ByteArray {
        val urlSafe = flags and URL_SAFE != 0
        val b64 = if (urlSafe) KBase64.UrlSafe else KBase64.Mime
        return b64.decode(str)
    }

    fun encode(input: ByteArray, flags: Int): ByteArray = encodeToString(input, flags).encodeToByteArray()
}

object Log {
    fun d(tag: String, msg: String): Int { logDebug(tag, msg); return 0 }
    fun i(tag: String, msg: String): Int { logDebug(tag, msg); return 0 }
    fun w(tag: String, msg: String): Int { logDebug(tag, msg); return 0 }
    fun e(tag: String, msg: String): Int { logDebug(tag, msg); return 0 }
    fun e(tag: String, msg: String, tr: Throwable): Int { logDebug(tag, msg + " " + tr.message); return 0 }
}

class UUID private constructor(private val value: String) {
    override fun toString(): String = value
    companion object {
        fun randomUUID(): UUID = UUID(uuidString())
        fun nameUUIDFromBytes(bytes: ByteArray): UUID {
            val d = com.zhchmmx.idut.util.Sha256.digest(bytes)
            d[6] = ((d[6].toInt() and 0x0f) or 0x30).toByte()
            d[8] = ((d[8].toInt() and 0x3f) or 0x80).toByte()
            val h = d.copyOf(16).toHexLocal()
            return UUID("${h.substring(0,8)}-${h.substring(8,12)}-${h.substring(12,16)}-${h.substring(16,20)}-${h.substring(20,32)}")
        }
        fun fromString(value: String): UUID = UUID(value)
    }
}

object SystemClock {
    fun elapsedRealtime(): Long = com.zhchmmx.idutmaterial.compat.elapsedRealtime()
}

object URLEncoder {
    fun encode(value: String, charset: String): String = formEncode(value)
    fun encode(value: String): String = formEncode(value)
}

object URLDecoder {
    fun decode(value: String, charset: String): String = formDecode(value)
    fun decode(value: String): String = formDecode(value)
}

expect object Build {
    object VERSION {
        val SDK_INT: Int
        val RELEASE: String
    }
    val MODEL: String
}

/**
 * 简单 LruCache 替身（官方图标/消息横幅内存缓存）。
 *
 * 图片加载在 Dispatchers.Default 上并发执行，get/put 会同时访问同一个
 * LinkedHashMap；LinkedHashMap 不是线程安全的，并发 remove/put/keys.first()
 * 会出现迭代器越界（Kotlin/Native 上直接 abort）。这里用平台锁串行化。
 */
class LruCache<K : Any, V : Any>(private val maxSize: Int) {
    private val map = LinkedHashMap<K, V>()
    private val lock = PlatformLock()

    fun get(key: K): V? {
        lock.lock()
        return try {
            val v = map.remove(key) ?: return null
            map[key] = v
            v
        } finally {
            lock.unlock()
        }
    }

    fun put(key: K, value: V): V? {
        lock.lock()
        return try {
            val old = map.remove(key)
            map[key] = value
            while (map.size > maxSize) {
                val eldest = map.keys.firstOrNull() ?: break
                map.remove(eldest)
            }
            old
        } finally {
            lock.unlock()
        }
    }

    fun evictAll() {
        lock.lock()
        try {
            map.clear()
        } finally {
            lock.unlock()
        }
    }
}

/** JSONObject 便捷构造（org.json 语义已在 json 层复刻）。 */
fun jsonObjectOf(vararg pairs: Pair<String, Any?>): JSONObject {
    val o = JSONObject()
    pairs.forEach { (k, v) -> o.put(k, v) }
    return o
}

internal fun compatNowMillis(): Long = nowMillis()
/** android.graphics.Color 的 HSV 工具替身（纯数学，双端一致）。 */
object AndroidColor {
    fun colorToHSV(color: Int, hsv: FloatArray) {
        val r = ((color shr 16) and 0xff) / 255f
        val g = ((color shr 8) and 0xff) / 255f
        val b = (color and 0xff) / 255f
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        val delta = max - min
        val h = when {
            delta == 0f -> 0f
            max == r -> 60f * (((g - b) / delta) % 6f)
            max == g -> 60f * ((b - r) / delta + 2f)
            else -> 60f * ((r - g) / delta + 4f)
        }
        hsv[0] = if (h < 0) h + 360f else h
        hsv[1] = if (max == 0f) 0f else delta / max
        hsv[2] = max
    }

    fun HSVToColor(hsv: FloatArray): Int {
        val h = hsv[0] % 360f
        val s = hsv[1].coerceIn(0f, 1f)
        val v = hsv[2].coerceIn(0f, 1f)
        val c = v * s
        val x = c * (1 - kotlin.math.abs((h / 60f) % 2 - 1))
        val m = v - c
        val (r, g, b) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        fun q(f: Float) = ((f + m) * 255f + 0.5f).toInt().coerceIn(0, 255)
        return (0xff shl 24) or (q(r) shl 16) or (q(g) shl 8) or q(b)
    }
}

/** android.net.Uri 的只读替身（诊断脱敏用）。 */
class Uri private constructor(
    val scheme: String?,
    val host: String?,
    val path: String?,
    val fragment: String?,
    private val query: String?
) {
    val queryParameterNames: Set<String>
        get() = query?.split('&')?.mapNotNull {
            it.substringBefore('=').takeIf { k -> k.isNotBlank() }
        }?.toSet() ?: emptySet()

    companion object {
        fun parse(url: String): Uri {
            val scheme = url.substringBefore("://", "").takeIf { url.contains("://") }
            val rest = url.substringAfter("://", url)
            val authority = rest.substringBefore('/').substringBefore('?').substringBefore('#')
            val host = authority.substringBefore('@').substringAfterLast('@').substringBefore(':')
            val afterAuthority = rest.substringAfter(authority, "")
            val fragment = afterAuthority.substringAfter('#', "").takeIf { afterAuthority.contains('#') }
            val pathAndQuery = afterAuthority.substringBefore('#')
            val path = pathAndQuery.substringBefore('?').takeIf { it.isNotEmpty() }
            val query = pathAndQuery.substringAfter('?', "").takeIf { pathAndQuery.contains('?') }
            return Uri(scheme, host.takeIf { it.isNotBlank() }, path, fragment, query)
        }
    }
}

private fun ByteArray.toHexLocal(): String {
    val digits = "0123456789abcdef"
    val sb = StringBuilder(size * 2)
    for (b in this) { val v = b.toInt() and 0xff; sb.append(digits[v ushr 4]).append(digits[v and 0x0f]) }
    return sb.toString()
}

/** java.io.File 的替身：落在平台沙箱缓存目录（CacheFiles），只覆盖原工程用到的 API。 */
class File internal constructor(internal val fileName: String) {
    constructor(parent: String, child: String) : this(child)
    fun exists(): Boolean = CacheFiles.exists(fileName)
    fun delete(): Boolean { CacheFiles.delete(fileName); return true }
    fun readText(): String =
        CacheFiles.read(fileName)?.decodeToString() ?: throw NoSuchElementException(fileName)
    fun writeText(text: String) {
        CacheFiles.write(fileName, text.encodeToByteArray())
    }
    fun renameTo(target: File): Boolean {
        val bytes = CacheFiles.read(fileName) ?: return false
        CacheFiles.write(target.fileName, bytes)
        CacheFiles.delete(fileName)
        return true
    }
}

val PlatformContext.filesDir: String get() = ""
