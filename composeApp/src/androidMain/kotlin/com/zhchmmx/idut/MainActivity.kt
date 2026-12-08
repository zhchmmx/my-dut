package com.zhchmmx.idut

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.zhchmmx.idut.data.LoginBus
import com.zhchmmx.idut.platform.AndroidContextHolder
import com.zhchmmx.idut.ui.App

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        AndroidContextHolder.setActivity(this)
        setContent {
            App()
        }
    }

    override fun onResume() {
        super.onResume()
        AndroidContextHolder.setActivity(this)
        LoginBus.refresh()
    }

    override fun onPause() {
        super.onPause()
        if (AndroidContextHolder.activity() === this) {
            AndroidContextHolder.setActivity(null)
        }
    }
}