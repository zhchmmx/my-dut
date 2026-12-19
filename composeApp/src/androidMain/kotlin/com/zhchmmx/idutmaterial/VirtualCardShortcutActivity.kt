package com.zhchmmx.idutmaterial

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import com.zhchmmx.idutmaterial.data.AuthManager
import com.zhchmmx.idutmaterial.data.ModuleCatalog

/**
 * 长按桌面图标「出示虚拟卡」快捷方式的入口：
 * 已登录直接走玉兰卡 OAuth 二次跳转到官方虚拟卡页；未登录先打开登录页。
 */
class VirtualCardShortcutActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AuthManager.injectSession(this)
        if (AuthManager.isLoggedIn(this)) {
            openWeb(
                this,
                ModuleCatalog.ECARD_HOME,
                "出示虚拟卡",
                weishao = true,
                thenUrl = ModuleCatalog.ECARD_VIRTUAL_CARD,
                thenMatch = "openVirtualcard"
            )
        } else {
            startActivity(Intent(this, LoginActivity::class.java))
        }
        finish()
    }
}
