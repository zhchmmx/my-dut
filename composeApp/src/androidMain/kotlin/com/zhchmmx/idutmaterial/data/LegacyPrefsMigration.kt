package com.zhchmmx.idutmaterial.data

import android.content.Context
import com.russhwolf.settings.Settings
import java.io.File

/**
 * 从 1.8.x 原版升级到 KMP 版时，把旧 SharedPreferences 搬到 multiplatform-settings。
 *
 * KMP 版沿用同一 applicationId / 签名后，Android 会保留 /data/data/<包名> 里的旧文件；
 * 但 KMP 的 Prefs 使用 Settings() 的默认文件，并把键写成 "<命名空间>.<键>"，
 * 不能直接读旧文件，所以这里做一次无损搬迁。
 */
object LegacyPrefsMigration {

    private const val MARKER_PREFS = "kmp_legacy_migration"
    private const val MARKER_KEY = "prefs_migrated_v1"

    fun migrate(context: Context) {
        val marker = context.getSharedPreferences(MARKER_PREFS, Context.MODE_PRIVATE)
        if (marker.getBoolean(MARKER_KEY, false)) return

        runCatching {
            val sharedPrefsDir = File(context.applicationInfo.dataDir, "shared_prefs")
            val files = sharedPrefsDir.listFiles()
                ?.filter { it.isFile && it.extension == "xml" }
                .orEmpty()
            if (files.isEmpty()) {
                marker.edit().putBoolean(MARKER_KEY, true).apply()
                return
            }

            // 必须在任何 Prefs/Settings() 读写之前创建；先列出旧文件，避免把新文件当旧数据。
            val settings = Settings()
            files.forEach fileLoop@{ file ->
                val name = file.nameWithoutExtension
                if (name == MARKER_PREFS ||
                    name == context.packageName + "_preferences" ||
                    name == "multiplatform-settings"
                ) {
                    return@fileLoop
                }
                val old = runCatching {
                    context.getSharedPreferences(name, Context.MODE_PRIVATE).all
                }.getOrNull().orEmpty()
                if (old.isEmpty()) return@fileLoop

                val oldKeys = mutableSetOf<String>()
                old.forEach entryLoop@{ (key, value) ->
                    val newKey = "$name.$key"
                    when (value) {
                        is String -> settings.putString(newKey, value)
                        is Boolean -> settings.putBoolean(newKey, value)
                        is Int -> settings.putLong(newKey, value.toLong())
                        is Long -> settings.putLong(newKey, value)
                        is Float -> settings.putString(newKey, value.toString())
                        is Set<*> -> settings.putString(
                            newKey,
                            value.filterNotNull().joinToString("|")
                        )
                        else -> return@entryLoop
                    }
                    oldKeys.add(key)
                }
                settings.putString("$name.__keys__", oldKeys.joinToString("|"))
            }
            marker.edit().putBoolean(MARKER_KEY, true).apply()
        }
    }
}
