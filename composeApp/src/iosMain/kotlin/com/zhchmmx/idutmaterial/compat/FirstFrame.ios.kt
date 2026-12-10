package com.zhchmmx.idutmaterial.compat

import kotlinx.coroutines.delay

/** iOS 由 Compose 自己接管首帧，给一帧时间让界面先落地再跑初始化。 */
actual suspend fun awaitFirstFrame() {
    delay(16L)
}
