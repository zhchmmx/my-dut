package com.zhchmmx.idutmaterial

import android.Manifest
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import com.zhchmmx.idutmaterial.compat.SystemCalendar
import com.zhchmmx.idutmaterial.compat.toast
import com.zhchmmx.idutmaterial.data.ModuleCatalog
import com.zhchmmx.idutmaterial.data.ScheduleCalendar
import com.zhchmmx.idutmaterial.data.ScheduleRepository
import com.zhchmmx.idutmaterial.ui.ScheduleScreen
import com.zhchmmx.idutmaterial.ui.ScheduleUiState
import com.zhchmmx.idutmaterial.ui.theme.IdutTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 原生课表页：直接用 WebView 已登录的 Cookie 去教务系统抓 activities，
 * 再按周次、星期渲染成日历式网格；抓不到时可一键回到网页版。
 */
class ScheduleActivity : ComponentActivity() {

    private var state by mutableStateOf<ScheduleUiState>(ScheduleUiState.Loading)
    private var selectedWeek by mutableStateOf<Int?>(null)
    private var calendarBusy by mutableStateOf(false)
    private var calendarAdded by mutableStateOf(false)
    private var pendingCalendarAction: (() -> Unit)? = null

    private val calendarPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val action = pendingCalendarAction
        pendingCalendarAction = null
        if (grants.values.all { it }) {
            refreshCalendarState()
            action?.invoke()
        } else {
            toast(this@ScheduleActivity, "需要日历权限才能把课表加入日历")
        }
    }

    /** 没权限就先申请，拿到权限后再执行 action。 */
    private fun withCalendarPermission(action: () -> Unit) {
        if (SystemCalendar.hasPermission()) {
            action()
            return
        }
        pendingCalendarAction = action
        calendarPermissionLauncher.launch(
            arrayOf(
                Manifest.permission.READ_CALENDAR,
                Manifest.permission.WRITE_CALENDAR
            )
        )
    }

    /** 读一遍日历，看本 App 有没有写过课表日程。 */
    private fun refreshCalendarState() {
        if (!SystemCalendar.supported) return
        lifecycleScope.launch {
            calendarAdded = withContext(Dispatchers.IO) {
                runCatching { ScheduleCalendar.hasAdded() }.getOrDefault(false)
            }
        }
    }

    private fun removeFromCalendar() {
        if (calendarBusy) return
        calendarBusy = true
        lifecycleScope.launch {
            val removed = withContext(Dispatchers.IO) {
                runCatching { ScheduleCalendar.removeAll() }.getOrDefault(0)
            }
            calendarAdded = withContext(Dispatchers.IO) {
                runCatching { ScheduleCalendar.hasAdded() }.getOrDefault(false)
            }
            calendarBusy = false
            toast(
                this@ScheduleActivity,
                if (removed > 0) "已从日历删除 $removed 条课表日程" else "日历里没有本 App 写入的课表日程"
            )
        }
    }

    private fun addToCalendar() {
        val schedule = (state as? ScheduleUiState.Content)?.schedule ?: return
        if (calendarBusy) return
        calendarBusy = true
        lifecycleScope.launch {
            val drafts = withContext(Dispatchers.IO) {
                runCatching { ScheduleCalendar.drafts(schedule) }.getOrNull()
            }
            if (drafts == null) {
                calendarBusy = false
                toast(this@ScheduleActivity, "没法确定当前周次，课表写不进日历")
                return@launch
            }
            val outcome = withContext(Dispatchers.IO) {
                runCatching { ScheduleCalendar.add(schedule) }.getOrNull()
            }
            calendarAdded = withContext(Dispatchers.IO) {
                runCatching { ScheduleCalendar.hasAdded() }.getOrDefault(false)
            }
            calendarBusy = false
            val message = when {
                outcome == null -> "加入失败，请检查日历权限后重试"
                outcome.added == 0 && outcome.skipped == 0 && outcome.failed == 0 ->
                    "课表里没有可写入的课程"
                else -> buildString {
                    append("已加入 ${outcome.added} 条日程")
                    if (outcome.skipped > 0) append("，${outcome.skipped} 条已在日历中")
                    if (outcome.failed > 0) append("，${outcome.failed} 条失败")
                }
            }
            toast(this@ScheduleActivity, message)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            IdutTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    ScheduleScreen(
                        state = state,
                        selectedWeek = selectedWeek,
                        onBack = { finish() },
                        onRetry = { load() },
                        onSelectWeek = { selectedWeek = it },
                        onOpenWeb = {
                            openWeb(
                                this@ScheduleActivity,
                                ModuleCatalog.JXGL_COURSE,
                                "我的课表（网页版）",
                                true
                            )
                        },
                        onLogin = {
                            startActivity(Intent(this@ScheduleActivity, LoginActivity::class.java))
                        },
                        onAddToCalendar = if (SystemCalendar.supported) {
                            { withCalendarPermission { addToCalendar() } }
                        } else {
                            null
                        },
                        onRemoveFromCalendar = if (SystemCalendar.supported) {
                            { withCalendarPermission { removeFromCalendar() } }
                        } else {
                            null
                        },
                        calendarAdded = calendarAdded,
                        calendarBusy = calendarBusy
                    )
                }
            }
        }
        load()
        refreshCalendarState()
    }

    override fun onResume() {
        super.onResume()
        refreshCalendarState()
    }

    private fun load() {
        // 缓存优先：有上次的课表就直接展示，网络刷新成功后静默覆盖。
        val cached = ScheduleRepository.cached(this)
        state = if (cached != null) {
            ScheduleUiState.Content(cached)
        } else {
            ScheduleUiState.Loading
        }
        selectedWeek = null
        lifecycleScope.launch {
            // 先按官方规则检查票据年龄，该换就换，再读课表。
            withContext(Dispatchers.IO) {
                com.zhchmmx.idutmaterial.data.SessionRefresher.ensure(this@ScheduleActivity)
            }
            var result = withContext(Dispatchers.IO) {
                ScheduleRepository.load()
            }
            // 票据只有 2 小时寿命：失效时先续一次期，成功了再读一次。
            if (result is ScheduleRepository.Result.NeedLogin) {
                val renewed = withContext(Dispatchers.IO) {
                    com.zhchmmx.idutmaterial.data.SessionRefresher.ensure(this@ScheduleActivity, force = true)
                }
                if (renewed) {
                    result = withContext(Dispatchers.IO) {
                        ScheduleRepository.load()
                    }
                }
            }
            state = when (result) {
                is ScheduleRepository.Result.Ok -> {
                    ScheduleRepository.cache(this@ScheduleActivity, result.schedule)
                    com.zhchmmx.idutmaterial.notification.ReminderScheduler
                        .updateSchedule(this@ScheduleActivity, result.schedule)
                    ScheduleUiState.Content(result.schedule)
                }

                is ScheduleRepository.Result.NeedLogin -> {
                    if (cached != null) {
                        ScheduleUiState.Content(cached)
                    } else {
                        ScheduleUiState.Failure(
                            title = "需要重新登录",
                            detail = result.message,
                            needLogin = true
                        )
                    }
                }

                is ScheduleRepository.Result.Error -> {
                    if (cached != null) {
                        ScheduleUiState.Content(cached)
                    } else {
                        ScheduleUiState.Failure(
                            title = "课表读取失败",
                            detail = result.message,
                            needLogin = false
                        )
                    }
                }
            }
        }
    }
}
