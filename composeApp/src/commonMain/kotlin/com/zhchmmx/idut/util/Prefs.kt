package com.zhchmmx.idut.util

import com.russhwolf.settings.Settings
import com.russhwolf.settings.set

/**
 * SharedPreferences 风格的跨平台存储。
 *
 * 底层是 multiplatform-settings（Android=SharedPreferences，iOS=NSUserDefaults），
 * 用 "命名空间.键" 前缀隔离不同业务；edit().putX().apply() 的调用方式与原工程一致，
 * 便于数据层代码原样迁移。clear() 只清本命名空间登记过的键。
 */
class Prefs(private val namespace: String) {

    private val settings: Settings = Settings()

    private fun key(name: String) = "$namespace.$name"

    private fun trackedKeys(): MutableSet<String> =
        settings.getStringOrNull(key(KEY_REGISTRY))
            ?.split('|')
            ?.filter { it.isNotBlank() }
            ?.toMutableSet()
            ?: mutableSetOf()

    private fun track(keys: Set<String>) {
        settings[key(KEY_REGISTRY)] = keys.joinToString("|")
    }

    fun getString(name: String, default: String? = null): String? =
        settings.getStringOrNull(key(name)) ?: default

    fun getBoolean(name: String, default: Boolean = false): Boolean =
        settings.getBooleanOrNull(key(name)) ?: default

    fun getLong(name: String, default: Long = 0L): Long =
        settings.getLongOrNull(key(name)) ?: default

    fun edit(): Editor = Editor()

    inner class Editor {
        private val ops = mutableListOf<() -> Unit>()
        private val touched = mutableSetOf<String>()
        private val removed = mutableSetOf<String>()
        private var clearAll = false

        fun putString(name: String, value: String?): Editor {
            ops.add {
                if (value == null) settings.remove(key(name)) else settings[key(name)] = value
            }
            if (value == null) removed.add(name) else touched.add(name)
            return this
        }

        fun putBoolean(name: String, value: Boolean): Editor {
            ops.add { settings[key(name)] = value }
            touched.add(name)
            return this
        }

        fun putLong(name: String, value: Long): Editor {
            ops.add { settings[key(name)] = value }
            touched.add(name)
            return this
        }

        fun remove(name: String): Editor {
            ops.add { settings.remove(key(name)) }
            removed.add(name)
            return this
        }

        fun clear(): Editor {
            clearAll = true
            return this
        }

        fun apply() {
            val keys = trackedKeys()
            if (clearAll) {
                keys.forEach { settings.remove(key(it)) }
                keys.clear()
            }
            ops.forEach { it() }
            keys.addAll(touched)
            keys.removeAll(removed)
            track(keys)
        }
    }

    companion object {
        private const val KEY_REGISTRY = "__keys__"
    }
}