package com.zhchmmx.idutmaterial.data

import com.zhchmmx.idutmaterial.compat.applicationContext
import com.zhchmmx.idutmaterial.compat.getSharedPreferences

import com.zhchmmx.idutmaterial.compat.PlatformContext as Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Language
import androidx.compose.ui.graphics.vector.ImageVector
import com.zhchmmx.idut.json.JSONArray
import com.zhchmmx.idut.json.JSONObject
import com.zhchmmx.idutmaterial.compat.UUID

/**
 * 从“全部服务”页手工加入服务列表的原版入口。
 *
 * 这里保存的是入口快照：名称、网页地址、官方类型和图标地址。
 * 它和 ModuleCatalog 的本地模块分开存放，只有用户主动添加后才会出现在服务列表里。
 */
object OfficialServiceStore {

    private const val PREFS = "official_service_entries"
    private const val KEY_ENTRIES = "entries"

    /**
     * 原版条目的 id 固定带这个前缀。读出来时必须满足这个前缀、且不能撞上自建模块的 id，
     * 否则说明是脏数据，直接丢弃——绝不允许一条原版条目冒充自建服务，也绝不允许
     * 自建服务的 id 从这里读出来被当成原版。
     */
    private const val ID_PREFIX = "official_"

    fun load(context: Context): List<CampusModule> {
        val raw = prefs(context).getString(KEY_ENTRIES, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val id = item.optString("id").trim()
                val name = item.optString("name").trim()
                val url = item.optString("url").trim()
                if (id.isBlank() || name.isBlank() || !url.startsWith("http")) return@mapNotNull null
                if (!id.startsWith(ID_PREFIX)) return@mapNotNull null
                if (ModuleCatalog.byId(id) != null) return@mapNotNull null
                CampusModule(
                    id = id,
                    name = name,
                    description = item.optString("description")
                        .ifBlank { "原版服务入口" },
                    url = url,
                    category = ModuleCategory.CAMPUS,
                    icon = fallbackIcon(item.optString("type")),
                    note = "原版",
                    iconUrl = item.optString("icon_url").takeIf { it.isNotBlank() },
                    officialType = item.optString("type").takeIf { it.isNotBlank() },
                    officialAppId = item.optString("app_id").takeIf { it.isNotBlank() },
                    origin = ModuleOrigin.OFFICIAL
                )
            }
        }.getOrDefault(emptyList())
    }

    fun addedIds(context: Context): Set<String> = load(context).map { it.id }.toSet()

    fun remove(context: Context, id: String): Boolean {
        val current = load(context)
        if (current.none { it.id == id }) return false
        save(context, current.filterNot { it.id == id })
        return true
    }

    fun add(context: Context, entry: OfficialAppEntry): Boolean {
        val url = entry.url.trim()
        if (!url.startsWith("http")) return false
        val current = load(context)
        val id = idFor(entry)
        if (current.any { it.id == id }) return false
        val next = current + CampusModule(
            id = id,
            name = entry.name,
            description = entry.description.ifBlank { "原版服务入口" },
            url = url,
            category = ModuleCategory.CAMPUS,
            icon = fallbackIcon(entry.type),
            note = "原版",
            iconUrl = entry.icon,
            officialType = entry.type.takeIf { it.isNotBlank() },
            officialAppId = entry.appId.takeIf { it.isNotBlank() },
            origin = ModuleOrigin.OFFICIAL
        )
        save(context, next)
        return true
    }

    fun idFor(entry: OfficialAppEntry): String {
        val seed = entry.appId
            .ifBlank { entry.url }
            .ifBlank { entry.name }
        return ID_PREFIX + UUID.nameUUIDFromBytes(seed.encodeToByteArray())
    }

    private fun save(context: Context, modules: List<CampusModule>) {
        val array = JSONArray()
        modules.forEach { module ->
            array.put(
                JSONObject()
                    .put("id", module.id)
                    .put("name", module.name)
                    .put("description", module.description)
                    .put("url", module.url)
                    .put("type", module.officialType)
                    .put("app_id", module.officialAppId)
                    .put("icon_url", module.iconUrl)
                    .put("origin", module.origin.name)
            )
        }
        prefs(context).edit().putString(KEY_ENTRIES, array.toString()).apply()
    }

    private fun fallbackIcon(type: String): ImageVector {
        return if (type.equals("native", ignoreCase = true)) {
            Icons.Outlined.Apps
        } else {
            Icons.Outlined.Language
        }
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, 0)
}
