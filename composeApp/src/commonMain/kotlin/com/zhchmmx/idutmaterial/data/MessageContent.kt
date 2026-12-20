package com.zhchmmx.idutmaterial.data

import com.zhchmmx.idut.json.JSONArray
import com.zhchmmx.idut.json.JSONObject
import com.zhchmmx.idutmaterial.ui.HtmlCompat

/** 学校下发的结构化正文里的一块内容。 */
data class MessageBlock(
    val title: String = "",
    val description: String = "",
    val picUrl: String = "",
    val url: String = ""
)

/** 通知栏展示用的标题与正文，复用消息列表同一套 JSON 解码与 HTML 转纯文本逻辑。 */
data class MessageNoticeText(
    val title: String,
    val body: String
)

/**
 * 消息正文有两种形态：
 * 1. 正常文本 / HTML；
 * 2. 一段 JSON 数组字符串，例如
 *    `[{"title":"…","description":"","picurl":"","url":"https://api.m.dlut.edu.cn/oauth/authorize?…"}]`
 *
 * 第二种现在会被原样显示成一堆 `{"` 和 `\`，所以这里先把它解成结构化内容，
 * 界面上按标题、正文、图片、原文按钮渲染。解不出来就返回空列表，调用方回退原文。
 */
object MessageContent {

    private val TITLE_KEYS = listOf("title", "name", "subject")
    private val DESC_KEYS = listOf("description", "desc", "content", "summary", "text")
    private val PIC_KEYS = listOf("picurl", "pic_url", "picUrl", "image", "imageUrl", "img", "cover")
    private val URL_KEYS = listOf("url", "link", "href", "redirectUrl")

    fun parse(raw: String): List<MessageBlock> {
        val text = raw.trim()
        if (text.isEmpty()) return emptyList()
        // 只有以 [ 或 { 开头的才可能是结构化正文，普通中文/英文正文直接跳过。
        if (!text.startsWith("[") && !text.startsWith("{")) return emptyList()
        return runCatching {
            val blocks = when (text.first()) {
                '[' -> JSONArray(text).let { array ->
                    (0 until array.length()).mapNotNull { index ->
                        array.optJSONObject(index)?.let(::toBlock)
                    }
                }

                else -> listOfNotNull(JSONObject(text).let(::toBlock))
            }
            blocks.filter { it.hasAnything() }
        }.getOrDefault(emptyList())
    }

    /** 第一条带原文链接的地址。 */
    fun primaryUrl(raw: String): String =
        parse(raw).firstOrNull { it.url.isNotBlank() }?.url.orEmpty()

    private fun toBlock(json: JSONObject): MessageBlock = MessageBlock(
        title = pick(json, TITLE_KEYS),
        description = pick(json, DESC_KEYS),
        picUrl = pick(json, PIC_KEYS),
        url = pick(json, URL_KEYS)
    )

    private fun pick(json: JSONObject, keys: List<String>): String {
        for (key in keys) {
            val value = json.optString(key).trim()
            if (value.isNotEmpty() && value != "null") return value
        }
        return ""
    }

    private fun MessageBlock.hasAnything(): Boolean =
        title.isNotBlank() || description.isNotBlank() ||
            picUrl.isNotBlank() || url.isNotBlank()
}

fun messageNotificationText(message: CampusMessage): MessageNoticeText {
    val blocks = MessageContent.parse(message.content)
    var body = when {
        blocks.isNotEmpty() -> blocks.firstOrNull { it.description.isNotBlank() }?.description.orEmpty()
        else -> message.content
    }
    body = plainNotificationText(body)
    if (body.isBlank() && blocks.isNotEmpty()) body = "点击查看通知详情"
    if (body.startsWith("{") || body.startsWith("[")) {
        val nested = MessageContent.parse(body).firstOrNull()
        body = plainNotificationText(nested?.description.orEmpty().ifBlank { nested?.title.orEmpty() })
            .ifBlank { "点击查看通知详情" }
    }
    if (body.isBlank()) body = "你有一条新的校园消息"

    val titleBlocks = MessageContent.parse(message.title)
    val rawTitle = if (titleBlocks.isNotEmpty()) {
        titleBlocks.firstOrNull { it.title.isNotBlank() }?.title.orEmpty()
    } else {
        message.title
    }
    val title = plainNotificationText(rawTitle)
        .let { if (it.startsWith("{") || it.startsWith("[")) "" else it }
        .ifBlank { "新消息" }
        .take(80)
    return MessageNoticeText(title = title, body = body.take(500))
}

private fun plainNotificationText(raw: String): String {
    if (raw.isBlank()) return ""
    return runCatching { HtmlCompat.toPlainText(raw) }
        .getOrDefault(raw)
        .replace("\u00A0", " ")
        .replace(Regex("\\s+"), " ")
        .trim()
}
