package com.zhchmmx.idutmaterial.ui

import android.content.Intent
import androidx.activity.ComponentActivity
import com.zhchmmx.idutmaterial.AllServicesActivity
import com.zhchmmx.idutmaterial.CampusRunActivity
import com.zhchmmx.idutmaterial.CardActivity
import com.zhchmmx.idutmaterial.ExamActivity
import com.zhchmmx.idutmaterial.LoginActivity
import com.zhchmmx.idutmaterial.NetworkActivity
import com.zhchmmx.idutmaterial.ScheduleActivity
import com.zhchmmx.idutmaterial.SmartXuegongActivity
import com.zhchmmx.idutmaterial.openWeb
import com.zhchmmx.idutmaterial.web.SportsWebActivity
import com.zhchmmx.idutmaterial.data.SportsPlatform

actual class Navigator(private val activity: ComponentActivity) {

    actual fun openNative(id: String) {
        when (id) {
            "schedule" -> activity.startActivity(Intent(activity, ScheduleActivity::class.java))
            "exam" -> activity.startActivity(Intent(activity, ExamActivity::class.java))
            "ecard" -> activity.startActivity(Intent(activity, CardActivity::class.java))
            "network" -> activity.startActivity(Intent(activity, NetworkActivity::class.java))
            "campus_run" -> activity.startActivity(Intent(activity, CampusRunActivity::class.java))
            "smart_xuegong" -> activity.startActivity(Intent(activity, SmartXuegongActivity::class.java))
            "physique" -> activity.startActivity(
                Intent(activity, SportsWebActivity::class.java).apply {
                    putExtra(SportsWebActivity.EXTRA_MODE, SportsWebActivity.MODE_VIEW)
                    putExtra(SportsWebActivity.EXTRA_PATH, SportsPlatform.PATH_PHYSIQUE)
                    putExtra(SportsWebActivity.EXTRA_TITLE, "体质测评")
                }
            )
            "settings" -> activity.startActivity(
                Intent(activity, com.zhchmmx.idutmaterial.SettingsActivity::class.java)
            )
            "virtual_card" -> activity.startActivity(
                Intent(activity, com.zhchmmx.idutmaterial.VirtualCardActivity::class.java)
            )
        }
    }

    actual fun openLogin() {
        activity.startActivity(Intent(activity, LoginActivity::class.java))
    }

    actual fun openAllServices() {
        activity.startActivity(Intent(activity, AllServicesActivity::class.java))
    }

    actual fun openWeb(
        url: String,
        title: String,
        desktop: Boolean,
        weishao: Boolean,
        thenUrl: String?,
        thenMatch: String?
    ) {
        openWeb(activity, url, title, desktop, weishao, thenUrl, thenMatch)
    }
}