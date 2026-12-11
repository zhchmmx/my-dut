package com.zhchmmx.idutmaterial.data

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.LocalLibrary
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.School
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * 默认加进服务列表和首页常用服务的学校原版服务。
 *
 * - [keywords]：学校「全部服务」列表里可能出现的名字，先按全等找，再按包含找；
 *   命中任意一个就算匹配上。匹配不到就说明学校列表里没有这个入口，不会硬塞。
 * - [icon]：「使用优化图标」打开时显示的图标，关掉就回到学校下发的原版图标。
 * - [legacyId]：改版前自建模块的 id，用来把首页常用服务里的旧入口换成原版入口。
 */
data class DefaultOfficialService(
    val keywords: List<String>,
    val icon: ImageVector,
    val legacyId: String? = null
) {

    fun matches(name: String): Boolean = pick(name) != null

    /** 先全等、再包含，和原来默认入口的匹配规则一致。 */
    private fun pick(name: String): String? {
        val normalized = normalize(name)
        if (normalized.isBlank()) return null
        keywords.firstOrNull { normalize(it) == normalized }?.let { return it }
        return keywords.firstOrNull { normalized.contains(normalize(it)) }
    }

    /** 从学校列表里挑出这个服务的条目；条目必须带 http 地址。 */
    fun pickEntry(entries: List<OfficialAppEntry>): OfficialAppEntry? {
        for (keyword in keywords) {
            val wanted = normalize(keyword)
            entries.firstOrNull { normalize(it.name) == wanted && it.url.trim().startsWith("http") }
                ?.let { return it }
        }
        for (keyword in keywords) {
            val wanted = normalize(keyword)
            entries.firstOrNull { normalize(it.name).contains(wanted) && it.url.trim().startsWith("http") }
                ?.let { return it }
        }
        return null
    }

    companion object {
        fun normalize(value: String): String =
            value.replace(" ", "")
                .replace("（", "(")
                .replace("）", ")")
                .trim()
    }
}

val DEFAULT_OFFICIAL_SERVICES: List<DefaultOfficialService> = listOf(
    DefaultOfficialService(listOf("智慧学工"), Icons.Outlined.Groups),
    DefaultOfficialService(listOf("图书借阅"), Icons.Outlined.MenuBook),
    DefaultOfficialService(listOf("活动报名"), Icons.Outlined.EventAvailable),
    DefaultOfficialService(listOf("智慧图书馆"), Icons.Outlined.LocalLibrary),
    DefaultOfficialService(listOf("办事大厅"), Icons.Outlined.AccountBalance),
    // 原来是自建模块，现在和上面五个一样走学校「全部服务」里的原版入口。
    DefaultOfficialService(listOf("成绩查询", "成绩"), Icons.Outlined.Assessment, legacyId = "score"),
    DefaultOfficialService(
        listOf("大工教务", "教务系统", "教务"),
        Icons.Outlined.School,
        legacyId = "jxgl"
    )
)
