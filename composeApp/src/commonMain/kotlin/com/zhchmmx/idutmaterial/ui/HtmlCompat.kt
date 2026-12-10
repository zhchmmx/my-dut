package com.zhchmmx.idutmaterial.ui

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight

/**
 * 跨平台 HTML 子集解析（替代 android.text.Html / AnnotatedString.fromHtml）。
 * 只处理消息/通知正文里实际出现的标签：a/b/strong/i/em/br/p/div/span，其余标签剥离。
 */
object HtmlCompat {

    fun decodeEntities(s: String): String {
        if (!s.contains('&')) return s
        val sb = StringBuilder()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '&') {
                val semi = s.indexOf(';', i + 1)
                if (semi in (i + 2)..(i + 10)) {
                    val ent = s.substring(i + 1, semi)
                    val rep = when (ent) {
                        "amp" -> "&"; "lt" -> "<"; "gt" -> ">"; "quot" -> "\""; "apos" -> "'"
                        "nbsp" -> " "
                        else -> if (ent.startsWith("#")) {
                            val code = if (ent.startsWith("#x") || ent.startsWith("#X"))
                                ent.substring(2).toIntOrNull(16) else ent.substring(1).toIntOrNull()
                            code?.toChar()?.toString()
                        } else null
                    }
                    if (rep != null) { sb.append(rep); i = semi + 1; continue }
                }
            }
            sb.append(c); i++
        }
        return sb.toString()
    }

    /** 纯文本：br/p 转换行，其余标签剥离，实体解码。 */
    fun toPlainText(html: String): String {
        var s = html
        s = s.replace(Regex("(?i)<br\\s*/?>"), "\n")
        s = s.replace(Regex("(?i)</p>"), "\n")
        s = s.replace(Regex("(?i)</div>"), "\n")
        s = s.replace(Regex("(?i)<[^>]*>"), "")
        s = decodeEntities(s)
        return s.replace(" ", " ")
    }

    /** 保留 <a href> 链接与 b/i 样式的 AnnotatedString。 */
    fun toAnnotatedString(
        html: String,
        linkStyles: TextLinkStyles,
        onLink: (String) -> Unit
    ): AnnotatedString {
        val builder = AnnotatedString.Builder()
        val linkStarts = ArrayList<Pair<Int, String>>()
        val boldDepth = ArrayList<Int>()
        val italicDepth = ArrayList<Int>()
        var i = 0
        while (i < html.length) {
            val c = html[i]
            if (c == '<') {
                val end = html.indexOf('>', i + 1)
                if (end < 0) { builder.append(decodeEntities(html.substring(i))); break }
                val tagRaw = html.substring(i + 1, end)
                val closing = tagRaw.startsWith("/")
                val tagBody = if (closing) tagRaw.substring(1) else tagRaw
                val name = tagBody.takeWhile { it.isLetterOrDigit() }.lowercase()
                when (name) {
                    "a" -> {
                        if (closing) {
                            if (linkStarts.isNotEmpty()) {
                                val (start, url) = linkStarts.removeAt(linkStarts.size - 1)
                                if (builder.length > start) {
                                    builder.addLink(
                                        LinkAnnotation.Url(url, linkStyles) { onLink(url) },
                                        start, builder.length
                                    )
                                }
                            }
                        } else {
                            val href = Regex("(?i)href\\s*=\\s*[\"']([^\"']*)[\"']").find(tagBody)?.groupValues?.get(1)
                            linkStarts.add(builder.length to decodeEntities(href ?: ""))
                        }
                    }
                    "b", "strong" -> {
                        if (closing) { if (boldDepth.isNotEmpty()) builder.pop(boldDepth.removeAt(boldDepth.size - 1)) }
                        else boldDepth.add(builder.pushStyle(SpanStyle(fontWeight = FontWeight.Bold)))
                    }
                    "i", "em" -> {
                        if (closing) { if (italicDepth.isNotEmpty()) builder.pop(italicDepth.removeAt(italicDepth.size - 1)) }
                        else italicDepth.add(builder.pushStyle(SpanStyle(fontStyle = FontStyle.Italic)))
                    }
                    "br" -> builder.append('\n')
                    "p", "div" -> if (closing) builder.append('\n')
                    else -> {}
                }
                i = end + 1
            } else {
                val next = html.indexOf('<', i)
                val stop = if (next < 0) html.length else next
                builder.append(decodeEntities(html.substring(i, stop)))
                i = stop
            }
        }
        return builder.toAnnotatedString()
    }
}