package com.zhchmmx.idutmaterial.data

import com.zhchmmx.idutmaterial.compat.platformContext

/**
 * 给 Swift 调用的入口。实时活动上的按钮（iOS 17 LiveActivityIntent）在 App 进程里执行，
 * Swift 侧只调这几个无参函数，具体逻辑都在 [IosCampusRunMonitor] 里。
 *
 * Swift 里的类名由文件名决定：CampusRunBackgroundKt。
 */

/** 实时活动上的「刷新」：立刻拉一次平台数据并更新活动。 */
fun campusRunRefreshStart() {
    IosCampusRunMonitor.refreshFromIntent()
}

/** 实时活动上的「停止监测」：停轮询、关活动、把监测开关置为关。 */
fun campusRunStopMonitoring() {
    IosCampusRunMonitor.stop(platformContext())
}

fun campusRunAppDidEnterBackground() {
    IosCampusRunMonitor.appDidEnterBackground()
}

fun campusRunAppDidBecomeActive() {
    IosCampusRunMonitor.appDidBecomeActive()
}
