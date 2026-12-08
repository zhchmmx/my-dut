package com.zhchmmx.idut

import android.app.Application
import com.zhchmmx.idut.data.LoginBus
import com.zhchmmx.idut.platform.AndroidContextHolder

class IDUTApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AndroidContextHolder.appContext = applicationContext
        LoginBus.refresh()
    }
}