package com.zhchmmx.idutmaterial.compat

/**
 * 跨平台互斥锁。
 *
 * LruCache 会被主线程和 Dispatchers.Default 上的图片加载同时访问，
 * 不能直接用 LinkedHashMap；这里用平台锁保护 map 的读写。
 */
expect class PlatformLock() {
    fun lock()
    fun unlock()
}
