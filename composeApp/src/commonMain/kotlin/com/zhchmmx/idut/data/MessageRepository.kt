package com.zhchmmx.idut.data

import com.zhchmmx.idut.http.Http
import com.zhchmmx.idut.json.JSONArray
import com.zhchmmx.idut.json.JSONObject
import com.zhchmmx.idut.json.JSONTokener
import com.zhchmmx.idut.platform.DeviceInfo
import com.zhchmmx.idut.util.Prefs
import com.zhchmmx.idut.util.formDecode
import com.zhchmmx.idut.util.formEncode
import com.zhchmmx.idut.util.randomHex

/**
 * 官方 iDUT 的消息端点轮询（自 Android 版 MessageRepository 移植）。
 *
 * 官方 APK 没有公开“收件箱分页列表”接口，只有 getMsgInfo / getMsgList 等端点。
 * 按官方 Whistle 的鉴权方式轮询这些端点，能拿到什么就展示什么；拿不到时
 * 保留本地缓存，避免消息页整页变空。
 *
 * KMP 分支说明：系统通知与后台轮询（WorkManager）暂不迁移，仅前台刷新。
 */
data class CampusMessage(
    val id: String,
    val title: String,
    val content: String,
    val source: String,
    val timeMillis: Long,
    val isRead: Boolean,
    val type: String,
    val sendUid: String? = null,
    val outgoing: Boolean = false,
    val remoteId: String? = null
)

data class MessageFeed(
    val messages: List<CampusMessage>,
    val unreadCount: Int,
    val fromCache: Boolean = false,
    val error: String? = null,
    val syncTrace: String? = null
)

class MessageAuthMissingException : Exception("需要先登录")
class MessageNetworkException : Exception("消息服务暂时不可用")

object MessageRepository {

    private const val BASE_URL = "https://service.m.dlut.edu.cn/whistlenew/index.php"
    private val prefs = Prefs("message_center_cache")

    private const val KEY_MESSAGES = "messages"
    private const val KEY_MESSAGES_ACCOUNT = "messages_account"
    private const val KEY_CLIENT_ID = "client_id"
    private const val KEY_CLIENT_REGISTERED = "client_registered"
    private const val KEY_CLIENT_ACCOUNT = "client_account"
    private const val KEY_INITIALIZED = "initialized"
    private const val KEY_LAST_TRACE = "last_trace"
    private const val KEY_FAILED_IDS = "failed_ids"
    private const val MAX_CACHE = 300

    suspend fun poll(): MessageFeed {
        val cached = loadCache()
        val trace = StringBuilder()
        val received = try {
            fetchAll(trace)
        } catch (e: MessageAuthMissingException) {
            trace.append("| 登录态缺失")
            return MessageFeed(
                messages = cached,
                unreadCount = cached.count { !it.isRead },
                fromCache = cached.isNotEmpty(),
                error = "登录后查看消息",
                syncTrace = saveTrace(trace)
            )
        } catch (e: Exception) {
            trace.append("| 异常 ").append(e::class.simpleName)
            return MessageFeed(
                messages = cached,
                unreadCount = cached.count { !it.isRead },
                fromCache = cached.isNotEmpty(),
                error = "暂时无法获取消息，请稍后重试",
                syncTrace = saveTrace(trace)
            )
        }
        // reSendMsgInfo 是一次性的：收件箱 = 本地已有 + 这次新到的，
        // 绝不能用这次的结果整体覆盖本地。
        val oldIds = cached.map { it.id }.toSet()
        val added = received.filter { it.id !in oldIds }
        val receivedIds = received.map { it.id }.toSet()
        val inbox = (received + cached.filter { it.id !in receivedIds })
            .sortedByDescending { it.timeMillis }
            .take(MAX_CACHE)
        trace.append(" => 新到 ").append(added.size).append(" 条，收件箱 ").append(inbox.size).append(" 条")

        val initialized = prefs.getBoolean(KEY_INITIALIZED, false)
        saveCache(inbox)
        if (!initialized) {
            prefs.edit().putBoolean(KEY_INITIALIZED, true).apply()
        }
        return MessageFeed(
            messages = inbox,
            unreadCount = inbox.count { !it.isRead },
            fromCache = false,
            syncTrace = saveTrace(trace)
        )
    }

    private fun saveTrace(trace: StringBuilder): String {
        val text = trace.toString()
        prefs.edit().putString(KEY_LAST_TRACE, text).apply()
        if (Diagnostics.enabled()) Diagnostics.log("消息同步$text")
        return text
    }

    fun cached(): List<CampusMessage> = loadCache()

    fun markRead(id: String) {
        val current = loadCache()
        if (current.none { it.id == id }) return
        saveCache(current.map { if (it.id == id) it.copy(isRead = true) else it })
    }

    /**
     * 消息列表接口有时只给标题/时间，正文要再用 msg_id 拉一次详情。
     */
    suspend fun fetchDetail(message: CampusMessage): CampusMessage? {
        val remoteId = message.remoteId
            ?: message.id.takeIf { it.isNotBlank() && !it.contains("_") }
            ?: return null
        val skey = AuthManager.skey().orEmpty()
        if (skey.isBlank()) throw MessageAuthMissingException()
        val detail = fetchMessage(skey, remoteId) ?: return null
        val merged = detail.copy(
            id = message.id,
            remoteId = remoteId,
            title = detail.title.ifBlank { message.title },
            source = detail.source.ifBlank { message.source },
            timeMillis = if (detail.timeMillis > 0L) detail.timeMillis else message.timeMillis
        )
        val current = loadCache()
        if (current.any { it.id == message.id }) {
            saveCache(current.map { if (it.id == message.id) merged else it })
        }
        return merged
    }

    fun clearCache() {
        prefs.edit()
            .remove(KEY_MESSAGES)
            .remove(KEY_MESSAGES_ACCOUNT)
            .remove(KEY_INITIALIZED)
            .apply()
    }

    /** 只拉“收到的消息”；官方“我发出的通知”不属于收件箱。 */
    private suspend fun fetchAll(trace: StringBuilder? = null): List<CampusMessage> {
        val skey = AuthManager.skey().orEmpty()
        if (skey.isBlank()) throw MessageAuthMissingException()

        val clientId = ensureClientId(skey, trace)
        val pendingIds = (loadFailedIds() + fetchPendingIds(skey, clientId, trace))
            .distinct()
        trace.add(" 待收ID ${pendingIds.size}")
        val stillFailed = mutableListOf<String>()
        val selfId = AuthManager.userId().orEmpty()
        val received = mutableListOf<CampusMessage>()
        for (id in pendingIds.take(30)) {
            val message = runCatching { fetchMessage(skey, id, trace) }.getOrNull()
            if (message == null) {
                // 这次没拉到正文的 ID 记下来，下一轮补拉。
                stillFailed += id
                continue
            }
            if (!message.outgoing && (selfId.isBlank() || message.sendUid != selfId)) received += message
        }
        saveFailedIds(stillFailed)
        trace.add(" 正文成功 ${pendingIds.take(30).size - stillFailed.size}")
        return received.distinctBy { it.id }
    }

    private fun loadFailedIds(): List<String> =
        prefs.getString(KEY_FAILED_IDS, null).orEmpty().split('|')
            .filter { it.isNotBlank() }
            .takeLast(50)

    private fun saveFailedIds(ids: List<String>) {
        prefs.edit().putString(KEY_FAILED_IDS, ids.takeLast(50).joinToString("|")).apply()
    }

    /**
     * 官方 Getui 收到推送后调用 m=orginfo&a=reSendMsgInfo&client_id=... 拿待收
     * 消息 ID，再逐条 getMsgInfo 拉正文。这里用持久化设备标识注册成消息客户端。
     */
    private suspend fun ensureClientId(skey: String, trace: StringBuilder? = null): String {
        val existing = prefs.getString(KEY_CLIENT_ID, null)?.takeIf { it.isNotBlank() }
        val clientId = existing ?: randomHex(32)
        if (existing == null) {
            prefs.edit().putString(KEY_CLIENT_ID, clientId).apply()
        }
        val student = AuthManager.studentNumber().orEmpty()
            .ifBlank { AuthManager.userId().orEmpty() }
        if (student.isBlank()) return clientId
        if (prefs.getBoolean(KEY_CLIENT_REGISTERED, false) &&
            prefs.getString(KEY_CLIENT_ACCOUNT, "").orEmpty() == student
        ) {
            return clientId
        }
        val query = "m=user&a=setClientId" +
            "&client_id=" + enc(clientId) +
            "&client_id_ex=" + enc(clientId) +
            "&os_type=android"
        trace.add(" | setClientId")
        val root = runCatching { requestJson(query, skey, trace) }.getOrNull()
        if (root != null) {
            prefs.edit()
                .putBoolean(KEY_CLIENT_REGISTERED, true)
                .putString(KEY_CLIENT_ACCOUNT, student)
                .apply()
        }
        return clientId
    }

    private suspend fun fetchPendingIds(
        skey: String,
        clientId: String,
        trace: StringBuilder? = null
    ): List<String> {
        val query = "m=orginfo&a=reSendMsgInfo" +
            "&client_id=" + enc(clientId) +
            "&is_load_idphoto=1"
        trace.add(" | reSendMsgInfo(client=${clientId.take(6)}…)")
        val root = requestJson(query, skey, trace) ?: return emptyList()
        val data = root.optJSONObject("data") ?: root
        trace.add(" data键=${data.keys().asSequence().take(12).joinToString(",")}")
        val ids = mutableListOf<String>()
        for (key in listOf("msg_id", "app_msg_id", "conver_msg_id")) {
            val array = data.optJSONArray(key) ?: continue
            for (i in 0 until array.length()) {
                array.optString(i).takeIf { it.isNotBlank() }?.let { ids += it }
            }
        }
        return ids.distinct()
    }

    private suspend fun fetchMessage(
        skey: String,
        msgId: String,
        trace: StringBuilder? = null
    ): CampusMessage? {
        val query = "m=orginfo&a=getMsgInfo&msg_id=" + enc(msgId)
        val root = requestJson(query, skey, trace) ?: return null
        val messages = parseMessages(root)
        return messages.firstOrNull { it.remoteId == msgId || it.id == msgId }
            ?: messages.firstOrNull()
    }

    private suspend fun requestJson(
        query: String,
        skey: String,
        trace: StringBuilder? = null
    ): JSONObject? {
        val url = buildUrl(query)

        val headers = LinkedHashMap<String, String>()
        headers["Accept"] = "application/json"
        headers["User-Agent"] = "Android/${DeviceInfo.osVersion}"
        headers["Cookie"] = "whistlekey=$skey"
        headers["trideskey"] = skey
        headers.putAll(WhistleSigner.headers(url.substringAfter('?')))

        fun note(text: String) {
            trace.add(" $text")
        }

        val result = Http.request(url = url, method = "GET", headers = headers)
        val code = result.code
        note("http=$code")
        if (code in 300..399 || code == 401 || code == 403) {
            throw MessageAuthMissingException()
        }
        if (code !in 200..299) return null
        val text = result.body
        if (text.isBlank()) return null
        if (text.trimStart().startsWith("<")) {
            note("返回HTML")
            throw MessageAuthMissingException()
        }
        val root = runCatching { JSONObject(text) }.getOrNull()
        if (root == null) {
            note("非JSON:" + text.take(60).replace('\n', ' '))
            return null
        }
        WhistleSigner.updateServerTime(root)
        if (root.optInt("ret", 0) != 0 || root.optInt("errcode", 0) != 0) {
            note(
                "ret=" + root.optInt("ret", 0) +
                    " errcode=" + root.optInt("errcode", 0) +
                    " msg=" + root.optString("msg").take(60) +
                    " data=" + dataType(root.opt("data"))
            )
            return null
        }
        note("ok data=" + dataType(root.opt("data")))
        return root
    }

    private fun dataType(value: Any?): String = when (value) {
        null -> "无"
        is JSONObject -> "对象" + value.keys().asSequence().take(10).joinToString(",", "{", "}")
        is JSONArray -> "数组[" + value.length() + "]"
        else -> value::class.simpleName.orEmpty()
    }

    private fun buildUrl(query: String): String {
        val extra = buildString {
            append("school=dlut")
            append("&device_type=android")
            append("&platform=android")
            append("&uid=0")
            append("&app_version=3.3.12")
            val userId = AuthManager.userId().orEmpty()
            if (userId.isNotBlank()) append("&aid=").append(enc(userId))
            append("&city_id=10")
            append("&identity=").append(enc(AuthManager.identity().orEmpty().ifBlank { "student" }))
            val student = AuthManager.studentNumber().orEmpty()
            if (student.isNotBlank()) append("&student_number=").append(enc(student))
            AuthManager.verify()?.takeIf { it.isNotBlank() }?.let {
                append("&verify=").append(enc(it))
            }
        }
        return "$BASE_URL?$query&$extra"
    }

    private fun parseMessages(root: JSONObject): List<CampusMessage> {
        val data = root.opt("data")
        val arrays = mutableListOf<JSONArray>()
        fun collect(value: Any?) {
            when (value) {
                is JSONArray -> arrays += value
                is JSONObject -> {
                    val keys = listOf(
                        "msg_info", "msgInfo", "list_data", "listData", "list",
                        "messages", "message_list", "notice_list", "noticeList", "rows"
                    )
                    for (key in keys) {
                        val child = value.opt(key)
                        if (child is JSONArray) arrays += child
                        if (child is JSONObject) collect(child)
                    }
                    val nestedData = value.opt("data")
                    if (nestedData != null) collect(nestedData)
                }
            }
        }
        collect(data)
        if (arrays.isEmpty()) collect(root)

        val result = mutableListOf<CampusMessage>()
        for (array in arrays) {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val message = parseMessage(obj) ?: continue
                result += message
            }
        }
        if (result.isEmpty()) {
            val obj = data as? JSONObject ?: root
            parseMessage(obj)?.let { result += it }
        }
        return result
    }

    private fun parseMessage(obj: JSONObject): CampusMessage? {
        val id = obj.optString("msg_id")
            .ifBlank { obj.optString("msgId") }
            .ifBlank { obj.optString("id") }
        val title = decode(obj.optString("title").ifBlank { obj.optString("msg_title") })
            .ifBlank { "新消息" }
        val content = extractContent(obj)
        if (id.isBlank() && title.isBlank() && content.isBlank()) return null

        val source = obj.optJSONObject("app_info")?.optString("app_name")
            ?.takeIf { it.isNotBlank() }
            ?: obj.optString("app_name").takeIf { it.isNotBlank() }
            ?: obj.optJSONObject("user_info")?.optString("name")?.takeIf { it.isNotBlank() }
            ?: "学校消息"
        val type = typeLabel(obj.optInt("msg_type", obj.optInt("msgType", 0)))
        val sendUid = obj.optString("send_uid").takeIf { it.isNotBlank() && it != "null" }
        val sendFlag = obj.optInt("is_send_flag", obj.optInt("isSendFlag", 0))
        val outgoing = sendFlag == 1
        val time = listOf(
            obj.optLong("send_time", 0L),
            obj.optLong("create_time", 0L),
            obj.optLong("recv_time", 0L),
            obj.optLong("time", 0L),
            obj.optLong("timestamp", 0L)
        ).maxOrNull()?.let { normalizeTime(it) } ?: 0L
        val readRaw = obj.opt("is_read") ?: obj.opt("isRead")
        val isRead = when (readRaw) {
            is Boolean -> readRaw
            is Number -> readRaw.toInt() != 0
            is String -> readRaw == "1" || readRaw.equals("true", true)
            else -> false
        }
        val fallbackId = "${title}_${time}_${source}_${content.take(24)}"
            .replace(Regex("\\s+"), "_")
            .take(80)
        return CampusMessage(
            id = id.ifBlank { fallbackId },
            title = title,
            content = content,
            source = source,
            timeMillis = time,
            isRead = isRead,
            type = type,
            sendUid = sendUid,
            outgoing = outgoing,
            remoteId = id.takeIf { it.isNotBlank() }
        )
    }

    /**
     * 官方消息详情使用 NoticeContentBean：msg_content 可能只是摘要，
     * 完整正文在 message / rich_message / et_link / img_path。统一拼成可读文本。
     */
    private fun extractContent(obj: JSONObject): String {
        var result = ""
        fun add(value: String?) {
            val text = decode(value.orEmpty()).trim()
            if (text.isBlank() || text == "null") return
            if (result.isBlank()) {
                result = text
            } else if (!result.contains(text)) {
                result = result.trimEnd() + "\n" + text
            }
        }

        val directKeys = listOf(
            "msg_content", "content", "message", "msg_html", "content_html",
            "rich_content", "richContent", "body", "text", "summary"
        )
        directKeys.forEach { key ->
            val value = obj.opt(key)
            if (value is String) add(value)
        }

        val nestedKeys = listOf(
            "notice_content", "noticeContent", "content_info", "contentInfo",
            "msg_info", "msgInfo", "data", "message_info", "messageInfo"
        )
        nestedKeys.forEach { key ->
            val child = obj.opt(key)
            if (child is JSONObject) {
                add(extractContent(child))
            }
        }

        val arrayKeys = listOf(
            "message", "rich_message", "richMessage", "et_link", "img_path", "imgPath"
        )
        arrayKeys.forEach { key ->
            val array = obj.optJSONArray(key) ?: return@forEach
            val items = (0 until array.length()).mapNotNull { index ->
                array.optString(index).takeIf { it.isNotBlank() }
            }
            if (items.isNotEmpty()) add(items.joinToString("\n"))
        }

        val files = obj.optJSONArray("file") ?: obj.optJSONArray("files")
        if (files != null) {
            val items = (0 until files.length()).mapNotNull { index ->
                val file = files.optJSONObject(index) ?: return@mapNotNull null
                val name = file.optString("file_name")
                    .ifBlank { file.optString("name") }
                    .trim()
                val url = file.optString("url")
                    .ifBlank { file.optString("file_url") }
                    .trim()
                listOf(name.takeIf { it.isNotBlank() }, url.takeIf { it.isNotBlank() })
                    .filterNotNull()
                    .joinToString(" ")
                    .takeIf { it.isNotBlank() }
            }
            if (items.isNotEmpty()) add(items.joinToString("\n"))
        }

        val raw = result.trim()
        if (raw.startsWith("{") || raw.startsWith("[")) {
            runCatching {
                val parsed = JSONTokener(raw).nextValue()
                if (parsed is JSONObject) return extractContent(parsed)
            }
        }
        return raw
    }

    private fun normalizeTime(value: Long): Long {
        if (value <= 0L) return 0L
        return if (value < 1_000_000_000_000L) value * 1000L else value
    }

    private fun decode(value: String): String {
        if (value.isBlank() || value == "null") return ""
        return runCatching { formDecode(value) }.getOrDefault(value)
    }

    private fun typeLabel(type: Int): String = when (type) {
        0 -> "通知"
        1 -> "私信"
        2 -> "应用消息"
        4 -> "校内消息"
        100 -> "系统消息"
        else -> "消息"
    }

    private fun enc(value: String): String = formEncode(value)

    private fun loadCache(): List<CampusMessage> {
        val account = accountId()
        if (account.isBlank() ||
            prefs.getString(KEY_MESSAGES_ACCOUNT, "").orEmpty() != account
        ) {
            return emptyList()
        }
        val raw = prefs.getString(KEY_MESSAGES, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { i ->
                val obj = array.optJSONObject(i) ?: return@mapNotNull null
                CampusMessage(
                    id = obj.optString("id"),
                    title = obj.optString("title"),
                    content = obj.optString("content"),
                    source = obj.optString("source"),
                    timeMillis = obj.optLong("time", 0L),
                    isRead = obj.optBoolean("read", false),
                    type = obj.optString("type"),
                    sendUid = obj.optString("sendUid").takeIf { it.isNotBlank() },
                    outgoing = obj.optBoolean("outgoing", false),
                    remoteId = obj.optString("remoteId").takeIf { it.isNotBlank() }
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun saveCache(messages: List<CampusMessage>) {
        val array = JSONArray()
        messages.forEach { message ->
            array.put(JSONObject().apply {
                put("id", message.id)
                put("title", message.title)
                put("content", message.content)
                put("source", message.source)
                put("time", message.timeMillis)
                put("read", message.isRead)
                put("type", message.type)
                put("sendUid", message.sendUid.orEmpty())
                put("outgoing", message.outgoing)
                put("remoteId", message.remoteId.orEmpty())
            })
        }
        prefs.edit()
            .putString(KEY_MESSAGES, array.toString())
            .putString(KEY_MESSAGES_ACCOUNT, accountId())
            .apply()
    }

    private fun accountId(): String =
        AuthManager.studentNumber().orEmpty()
            .ifBlank { AuthManager.userId().orEmpty() }
            .trim()
}

private fun StringBuilder?.add(text: String) {
    this?.append(text)
}