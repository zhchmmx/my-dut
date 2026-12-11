package com.zhchmmx.idutmaterial.data

import com.zhchmmx.idutmaterial.compat.PlatformContext
import com.zhchmmx.idutmaterial.compat.getSharedPreferences

/**
 * 自建“智慧学工 / 图书借阅 / 活动报名 / 智慧图书馆 / 办事大厅”五个入口已经删掉，
 * 改成学校“全部服务”里的同名原版入口。
 *
 * 只在第一次拿到学校服务列表时自动补一次；用户之后手动删掉，不再反复加回来。
 * Android 和 iOS 共用这一份逻辑，避免两端各写一套默认入口。
 */
object OfficialServiceBootstrap {

    private const val PREFS = "official_service_bootstrap"
    private const val KEY_DONE = "done_v1"
    private const val KEY_HOME_DONE = "home_done_v1"

    private val targets = listOf(
        "智慧学工",
        "图书借阅",
        "活动报名",
        "智慧图书馆",
        "办事大厅"
    )

    /** 启动时先用本地缓存补，不阻塞首屏；缓存里没有就等“全部服务”拉取成功后再补。 */
    fun seedFromCache(context: PlatformContext): Int =
        seed(context, OfficialAppRepository.cachedEntries(context), markDone = false)

    /**
     * @param markDone 只有拿到服务端最新完整列表时才置位；启动时用旧缓存补的，
     *                 不锁定，等下一次联网拉全后再补漏掉的入口。
     * @return 本次有变化的入口数量（服务列表或首页常用服务），调用方据此刷新界面。
     */
    fun seed(
        context: PlatformContext,
        entries: List<OfficialAppEntry>,
        markDone: Boolean = true
    ): Int {
        var added = 0
        if (entries.isNotEmpty()) {
            val prefs = context.getSharedPreferences(PREFS, 0)
            if (!prefs.getBoolean(KEY_DONE, false)) {
                for (target in targets) {
                    val entry = entries.firstOrNull { candidate ->
                        candidate.url.trim().startsWith("http") &&
                            normalize(candidate.name) == normalize(target)
                    } ?: entries.firstOrNull { candidate ->
                        candidate.url.trim().startsWith("http") &&
                            normalize(candidate.name).contains(normalize(target))
                    } ?: continue
                    if (OfficialServiceStore.add(context, entry)) added += 1
                }
                // 只要服务端真的返回过完整列表，就认为默认入口已经处理过。
                // 以后学校新增同名入口时，用户可以在“全部服务”里自己加入。
                if (markDone) prefs.edit().putBoolean(KEY_DONE, true).apply()
            }
        }
        // 首页常用服务单独补一次：老版本已经把入口加进服务列表了，
        // 上面这段不会再加，必须从服务列表里读出来补。
        if (seedHomeShortcuts(context) > 0) added += 1
        return added
    }

    /**
     * 把默认入口补进首页常用服务，只补一次。
     * 服务列表里还没有这些入口时先不置位，等下一次补完服务列表再补首页。
     */
    fun seedHomeShortcuts(context: PlatformContext): Int {
        val prefs = context.getSharedPreferences(PREFS, 0)
        if (prefs.getBoolean(KEY_HOME_DONE, false)) return 0
        val ids = OfficialServiceStore.load(context)
            .filter { module ->
                val name = normalize(module.name)
                targets.any { target ->
                    val wanted = normalize(target)
                    name == wanted || name.contains(wanted)
                }
            }
            .map { it.id }
        if (ids.isEmpty()) return 0
        HomeShortcutStore.append(context, ids)
        prefs.edit().putBoolean(KEY_HOME_DONE, true).apply()
        return 1
    }

    private fun normalize(value: String): String =
        value.replace(" ", "")
            .replace("（", "(")
            .replace("）", ")")
            .trim()
}
