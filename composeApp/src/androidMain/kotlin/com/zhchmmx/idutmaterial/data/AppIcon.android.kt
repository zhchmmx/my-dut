package com.zhchmmx.idutmaterial.data

import android.content.ComponentName
import android.content.pm.PackageManager
import com.zhchmmx.idutmaterial.MainActivity
import com.zhchmmx.idutmaterial.compat.PlatformContext

actual object AppIconService {
    private const val PREFS = "idut_app_icon"
    private const val KEY_CHOICE = "choice"

    private fun aliasName(choice: AppIconChoice): String =
        "Launcher${choice.style.pascalKey()}${choice.color.pascalKey()}"

    private fun aliasComponent(context: PlatformContext, choice: AppIconChoice): ComponentName {
        // 别名类名按 manifest 的 namespace 展开；调试包 applicationId 带 .debug 后缀，
        // 不能直接用 context.packageName 拼接类名。
        val classPackage = MainActivity::class.java.name.substringBeforeLast('.')
        return ComponentName(
            context.packageName,
            "$classPackage.${aliasName(choice)}"
        )
    }

    private fun choiceFromKey(key: String?): AppIconChoice? {
        if (key.isNullOrBlank()) return null
        val style = AppIconStyle.entries.firstOrNull { key.startsWith(it.key + "_") } ?: return null
        val color = AppIconColor.entries.firstOrNull { key == style.key + "_" + it.key } ?: return null
        return AppIconChoice(style, color)
    }

    actual fun current(context: PlatformContext): AppIconChoice {
        val pm = context.packageManager
        // 优先看当前真正启用的启动别名，清数据后也能对上桌面图标。
        for (style in AppIconStyle.entries) {
            for (color in AppIconColor.entries) {
                val choice = AppIconChoice(style, color)
                val component = aliasComponent(context, choice)
                if (pm.getComponentEnabledSetting(component) ==
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                ) {
                    return choice
                }
            }
        }
        val saved = context.getSharedPreferences(PREFS, 0).getString(KEY_CHOICE, null)
        return choiceFromKey(saved) ?: AppIconChoice()
    }

    actual fun apply(
        context: PlatformContext,
        choice: AppIconChoice,
        onResult: (Boolean) -> Unit
    ) {
        try {
            val pm = context.packageManager
            // 先启用目标图标，再关闭其他别名，避免桌面短暂出现无图标状态。
            val targetComponent = aliasComponent(context, choice)
            pm.setComponentEnabledSetting(
                targetComponent,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
            for (style in AppIconStyle.entries) {
                for (color in AppIconColor.entries) {
                    val item = AppIconChoice(style, color)
                    if (item == choice) continue
                    val component = aliasComponent(context, item)
                    pm.setComponentEnabledSetting(
                        component,
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP
                    )
                }
            }
            context.getSharedPreferences(PREFS, 0).edit()
                .putString(KEY_CHOICE, choice.storageKey)
                .apply()
            onResult(true)
        } catch (_: Exception) {
            onResult(false)
        }
    }
}
