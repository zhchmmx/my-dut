package com.zhchmmx.idut.util

import kotlinx.datetime.Clock
import kotlin.random.Random

/** 当前墙钟毫秒（替代 System.currentTimeMillis）。 */
fun nowMillis(): Long = Clock.System.now().toEpochMilliseconds()

/**
 * java.net.URLEncoder.encode(s, "UTF-8") 的跨平台等价实现：
 * 字母数字与 ".-*_" 保留，空格转 '+'，其余按 UTF-8 逐字节 %XX（大写）。
 */
fun formEncode(value: String): String {
    val sb = StringBuilder()
    for (b in value.encodeToByteArray()) {
        val c = b.toInt().toChar()
        when {
            c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9' -> sb.append(c)
            c == '.' || c == '-' || c == '*' || c == '_' -> sb.append(c)
            c == ' ' -> sb.append('+')
            else -> {
                sb.append('%')
                val v = b.toInt() and 0xff
                sb.append("0123456789ABCDEF"[v ushr 4])
                sb.append("0123456789ABCDEF"[v and 0x0f])
            }
        }
    }
    return sb.toString()
}

/** whistle 签名用的编码：空格用 %20，与官方 URLEncodedUtils 输出一致。 */
fun whistleEncode(value: String): String = formEncode(value).replace("+", "%20")

/** java.net.URLDecoder.decode(s, "UTF-8") 的跨平台等价实现。 */
fun formDecode(value: String): String {
    val bytes = ArrayList<Byte>(value.length)
    var i = 0
    while (i < value.length) {
        val c = value[i]
        when {
            c == '+' -> {
                bytes.add(' '.code.toByte()); i += 1
            }
            c == '%' && i + 2 < value.length -> {
                val hex = value.substring(i + 1, i + 3)
                val v = hex.toIntOrNull(16)
                if (hex.length == 2 && v != null) {
                    bytes.add(v.toByte()); i += 3
                } else {
                    bytes.add(c.code.toByte()); i += 1
                }
            }
            else -> {
                // 非 ASCII 字符按 UTF-8 原样保留
                val ch = c.toString()
                ch.encodeToByteArray().forEach { bytes.add(it) }
                i += 1
            }
        }
    }
    return bytes.toByteArray().decodeToString()
}

/** 随机小写十六进制串（替代 UUID.randomUUID().toString().replace("-", "")）。 */
fun randomHex(length: Int = 32): String {
    val digits = "0123456789abcdef"
    return buildString(length) {
        repeat(length) { append(digits[Random.nextInt(16)]) }
    }
}

private data class ParsedUrl(
    val scheme: String,
    val authority: String,
    val path: String
)

private fun parseUrl(url: String): ParsedUrl {
    val schemeEnd = url.indexOf("://")
    val scheme = if (schemeEnd >= 0) url.substring(0, schemeEnd) else "https"
    val rest = if (schemeEnd >= 0) url.substring(schemeEnd + 3) else url
    val pathStart = rest.indexOf('/')
    val authority = if (pathStart >= 0) rest.substring(0, pathStart) else rest
    val path = if (pathStart >= 0) rest.substring(pathStart) else "/"
    return ParsedUrl(scheme, authority, path)
}

fun urlHost(url: String): String = parseUrl(url).authority.substringBefore(':')

/** java.net.URL(base, location) 的等价实现：解析相对跳转。 */
fun resolveUrl(base: String, location: String): String {
    val trimmed = location.trim()
    if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) return trimmed
    val b = parseUrl(base)
    if (trimmed.startsWith("//")) return "${b.scheme}:$trimmed"
    val origin = "${b.scheme}://${b.authority}"
    if (trimmed.startsWith("/")) return origin + trimmed
    if (trimmed.startsWith("?")) return origin + b.path.substringBefore('?') + trimmed
    if (trimmed.startsWith("#")) return origin + b.path.substringBefore('#') + trimmed
    if (trimmed.isEmpty()) return base

    // 相对路径：基于 base 的目录做段合并，处理 ../ 与 ./
    val baseDir = b.path.substringBeforeLast('/', "")
    val segments = ArrayList<String>()
    for (seg in (baseDir + "/" + trimmed).split('/')) {
        when (seg) {
            "", "." -> {}
            ".." -> if (segments.isNotEmpty()) segments.removeAt(segments.size - 1)
            else -> segments.add(seg)
        }
    }
    return origin + "/" + segments.joinToString("/")
}
/** java.net.URI 的常用部件（scheme/host/port/rawPath/rawQuery/rawFragment），跨平台。 */
data class UrlParts(
    val scheme: String,
    val host: String,
    val port: Int,
    val rawPath: String,
    val rawQuery: String?,
    val rawFragment: String?
)

fun parseUrlParts(url: String): UrlParts {
    val schemeEnd = url.indexOf("://")
    val scheme = if (schemeEnd >= 0) url.substring(0, schemeEnd) else "https"
    var rest = if (schemeEnd >= 0) url.substring(schemeEnd + 3) else url
    var fragment: String? = null
    val hashIdx = rest.indexOf('#')
    if (hashIdx >= 0) { fragment = rest.substring(hashIdx + 1); rest = rest.substring(0, hashIdx) }
    var query: String? = null
    val qIdx = rest.indexOf('?')
    if (qIdx >= 0) { query = rest.substring(qIdx + 1); rest = rest.substring(0, qIdx) }
    val pathStart = rest.indexOf('/')
    val authority = if (pathStart >= 0) rest.substring(0, pathStart) else rest
    val path = if (pathStart >= 0) rest.substring(pathStart) else ""
    val host = authority.substringBefore(':')
    val port = authority.substringAfter(':', "").toIntOrNull() ?: -1
    return UrlParts(scheme, host, port, path, query, fragment)
}
