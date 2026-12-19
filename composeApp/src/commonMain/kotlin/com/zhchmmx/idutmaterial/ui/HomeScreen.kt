package com.zhchmmx.idutmaterial.ui

import com.zhchmmx.idutmaterial.compat.applicationContext

import com.zhchmmx.idutmaterial.compat.webHostOrNull

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import com.zhchmmx.idutmaterial.ui.glass.glassBottomBarInset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.SystemUpdateAlt
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Wifi
import com.zhchmmx.idutmaterial.ui.glass.Button
import com.zhchmmx.idutmaterial.ui.glass.IconButton
import com.zhchmmx.idutmaterial.ui.glass.Card
import com.zhchmmx.idutmaterial.ui.glass.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.zhchmmx.idutmaterial.ui.glass.LinearProgressIndicator
import com.zhchmmx.idutmaterial.ui.glass.Surface
import androidx.compose.material3.Text
import com.zhchmmx.idutmaterial.ui.glass.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.zhchmmx.idutmaterial.compat.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhchmmx.idutmaterial.compat.WebHost
import com.zhchmmx.idutmaterial.data.AuthManager
import com.zhchmmx.idutmaterial.data.AppSettings
import com.zhchmmx.idutmaterial.data.Campus
import com.zhchmmx.idutmaterial.data.CampusModule
import com.zhchmmx.idutmaterial.data.CardRepository
import com.zhchmmx.idutmaterial.data.ExamData
import com.zhchmmx.idutmaterial.data.HomeShortcutStore
import com.zhchmmx.idutmaterial.data.HomeWidget
import com.zhchmmx.idutmaterial.data.HomeWidgetStore
import com.zhchmmx.idutmaterial.data.LibraryRepository
import com.zhchmmx.idutmaterial.data.ModuleCatalog
import com.zhchmmx.idutmaterial.data.NetworkRepository
import com.zhchmmx.idutmaterial.data.OfficialServiceStore
import com.zhchmmx.idutmaterial.data.ScheduleRepository
import com.zhchmmx.idutmaterial.data.UpdateBannerState
import com.zhchmmx.idutmaterial.data.UpdateManager
import com.zhchmmx.idutmaterial.data.platformSupportsSilentUpdate
import com.zhchmmx.idutmaterial.notification.ExamTimeParser
import com.zhchmmx.idutmaterial.notification.ReminderScheduler
import com.zhchmmx.idutmaterial.web.AcademicKind
import com.zhchmmx.idutmaterial.web.AcademicLoadResult
import com.zhchmmx.idutmaterial.web.AcademicWebReader
import com.zhchmmx.idutmaterial.web.CardBalanceWebReader
import com.zhchmmx.idutmaterial.web.NetworkWebReader
import com.zhchmmx.idutmaterial.web.PanjinLogin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import com.zhchmmx.idutmaterial.compat.Duration
import com.zhchmmx.idutmaterial.compat.LocalDate
import com.zhchmmx.idutmaterial.compat.LocalTime
import com.zhchmmx.idutmaterial.compat.DateTimeFormatter
import com.zhchmmx.idutmaterial.compat.Locale

@Composable
fun HomeScreen(
    loggedIn: Boolean,
    refreshKey: Int,
    onOpenModule: (CampusModule) -> Unit,
    onLogin: () -> Unit
) {
    val context = LocalContext.current
    val today = LocalDate.now()
    val dateText = today.format(DateTimeFormatter.ofPattern("M月d日  EEEE", Locale.CHINA))
    val scheduleModule = ModuleCatalog.byId("schedule")
    val ecardModule = ModuleCatalog.byId("ecard")
    val networkModule = ModuleCatalog.byId("network")
    val examModule = ModuleCatalog.byId("exam")

    // 默认入口是启动后异步补进来的，refreshKey 变了要重新读一次本地列表。
    // 服务页长按加首页只改存储、不会重建首页，所以还要跟着版本号重读。
    val shortcutVersion by HomeShortcutStore.version.collectAsState()
    var shortcutIds by remember(refreshKey, shortcutVersion) {
        mutableStateOf(HomeShortcutStore.load(context))
    }
    val allModules = remember(refreshKey) {
        ModuleCatalog.modules + OfficialServiceStore.load(context)
    }
    val shortcuts = remember(shortcutIds, allModules) {
        shortcutIds.mapNotNull { id -> allModules.firstOrNull { it.id == id } }
    }
    // 「编辑」进入编辑模式：长按可拖动排序、每个图标带删除叉；「完成」退出。
    var editMode by remember { mutableStateOf(false) }
    var showWidgetPicker by remember { mutableStateOf(false) }
    var showServicePicker by remember { mutableStateOf(false) }
    val updateShortcuts: (List<String>) -> Unit = { ids ->
        shortcutIds = ids
        HomeShortcutStore.save(context, ids)
    }

    // 首页小组件：顺序、尺寸、显隐都存本地，编辑模式里改。
    val widgetVersion by HomeWidgetStore.version.collectAsState()
    var widgets by remember(refreshKey, widgetVersion) {
        mutableStateOf(HomeWidgetStore.load(context))
    }
    val updateWidgets: (List<HomeWidget>) -> Unit = { list ->
        widgets = list
        HomeWidgetStore.save(context, list)
    }

    var schedule by remember { mutableStateOf<ScheduleRepository.Schedule?>(null) }
    var scheduleHint by remember {
        mutableStateOf(if (loggedIn) "正在读取课表…" else "登录后查看今天课程")
    }
    var balance by remember { mutableStateOf<String?>(null) }
    var balanceHint by remember {
        mutableStateOf(if (loggedIn) "正在同步余额…" else "登录后查看")
    }
    var now by remember { mutableStateOf(LocalTime.now()) }
    var needWebBalance by remember { mutableStateOf(false) }
    val campus by remember(context) { AppSettings.campusFlow(context) }.collectAsState()
    var networkStatus by remember { mutableStateOf<NetworkRepository.Status?>(null) }
    var networkHint by remember { mutableStateOf("正在读取流量…") }
    var libraryStatus by remember { mutableStateOf(LibraryRepository.cached(context)) }
    var libraryHint by remember {
        mutableStateOf(if (loggedIn) "正在读取借阅…" else "登录后查看")
    }

    LaunchedEffect(refreshKey, loggedIn) {
        if (!loggedIn) {
            libraryStatus = null
            libraryHint = "登录后查看"
            return@LaunchedEffect
        }
        LibraryRepository.cached(context)?.let { libraryStatus = it }
        if (libraryStatus == null) libraryHint = "正在读取借阅…"
        when (val r = LibraryRepository.load(context)) {
            is LibraryRepository.Result.Ok -> {
                libraryStatus = r.status
                libraryHint = ""
            }
            is LibraryRepository.Result.NeedLogin -> {
                if (libraryStatus == null) libraryHint = r.message
            }
            is LibraryRepository.Result.Error -> {
                if (libraryStatus == null) libraryHint = "暂时没读到借阅"
            }
        }
    }
    var examData by remember { mutableStateOf<ExamData?>(null) }
    var examReader by remember { mutableStateOf<AcademicWebReader?>(null) }
    var networkWebReader by remember { mutableStateOf<NetworkWebReader?>(null) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            now = LocalTime.now()
        }
    }

    LaunchedEffect(refreshKey, loggedIn) {
        if (!loggedIn) {
            schedule = null
            scheduleHint = "登录后查看今天课程"
            balance = null
            balanceHint = "登录后查看"
            return@LaunchedEffect
        }
        // 缓存优先：先展示上次的课表，后台刷新成功后覆盖。
        val cachedSchedule = ScheduleRepository.cached(context)
        schedule = cachedSchedule
        scheduleHint = if (cachedSchedule != null) "上次同步 · 正在刷新" else "正在读取课表…"
        // 与课表页一致：先按官方规则换票、读课表，登录失效再强制续期读一次，
        // 这样票据过期时首页能自己连回来，不用手动点进课表转圈。
        withContext(Dispatchers.Default) {
            com.zhchmmx.idutmaterial.data.SessionRefresher.ensure(context)
        }
        var result = withContext(Dispatchers.Default) { ScheduleRepository.load() }
        if (result is ScheduleRepository.Result.NeedLogin) {
            val renewed = withContext(Dispatchers.Default) {
                com.zhchmmx.idutmaterial.data.SessionRefresher.ensure(context, force = true)
            }
            if (renewed) {
                result = withContext(Dispatchers.Default) { ScheduleRepository.load() }
            }
        }
        when (result) {
            is ScheduleRepository.Result.Ok -> {
                schedule = result.schedule
                scheduleHint = ""
                ScheduleRepository.cache(context, result.schedule)
                ReminderScheduler.updateSchedule(context, result.schedule)
            }
            is ScheduleRepository.Result.NeedLogin -> {
                if (cachedSchedule != null) {
                    schedule = cachedSchedule
                    scheduleHint = "上次同步 · 刷新失败"
                } else {
                    schedule = null
                    scheduleHint = "登录教务系统后显示"
                }
            }
            is ScheduleRepository.Result.Error -> {
                if (cachedSchedule != null) {
                    schedule = cachedSchedule
                    scheduleHint = "上次同步 · 刷新失败"
                } else {
                    schedule = null
                    scheduleHint = "课表暂时没读到"
                }
            }
        }
    }

    LaunchedEffect(refreshKey, loggedIn) {
        if (!loggedIn) {
            balanceHint = "登录后查看"
            return@LaunchedEffect
        }
        CardRepository.cached(context)?.let {
            balance = it.balance
            balanceHint = "上次同步"
        } ?: run {
            balanceHint = "正在同步余额…"
        }
        val result = withContext(Dispatchers.Default) { CardRepository.load(context) }
        when (result) {
            is CardRepository.Result.Ok -> {
                balance = result.info.balance
                balanceHint = ""
            }
            is CardRepository.Result.NeedLogin -> {
                if (balance == null) {
                    balanceHint = "正在同步余额…"
                    needWebBalance = true
                }
            }
            is CardRepository.Result.Error -> {
                if (balance == null) balanceHint = "余额暂时没读到"
            }
        }
    }

    LaunchedEffect(needWebBalance, loggedIn) {
        if (!needWebBalance || !loggedIn) return@LaunchedEffect
        val activity = webHostOrNull(context) ?: return@LaunchedEffect
        val deferred = CompletableDeferred<String?>()
        val reader = CardBalanceWebReader(
            activity = activity,
            onBalance = { deferred.complete(it) },
            onFailure = { deferred.complete(null) }
        )
        reader.start()
        val value = withTimeoutOrNull(15_000) { deferred.await() }
        reader.cancel()
        if (!value.isNullOrBlank()) {
            CardRepository.cache(context, value)
            balance = value
            balanceHint = "已同步"
        } else {
            if (balance == null) balanceHint = "打开玉兰卡同步"
        }
        needWebBalance = false
    }

    LaunchedEffect(refreshKey, loggedIn, campus) {
        val cachedStatus = NetworkRepository.cached(context, campus)
        networkStatus = cachedStatus
        if (cachedStatus != null) {
            networkHint = "上次同步"
        }

        if (campus == Campus.PANJIN) {
            networkHint = when {
                networkStatus != null -> "上次同步"
                !loggedIn -> "登录后查看"
                else -> "正在同步盘锦校园网…"
            }
            val result = PanjinLogin.fetch(context, webHostOrNull(context))
            when (result) {
                is NetworkRepository.Result.Ok -> {
                    NetworkRepository.cache(context, result.status)
                    networkStatus = result.status
                    networkHint = ""
                }

                is NetworkRepository.Result.NeedLogin -> {
                    networkHint = when {
                        networkStatus != null -> "上次同步 · 登录已过期"
                        loggedIn -> "点一下重新登录同步"
                        else -> "登录后查看"
                    }
                }

                is NetworkRepository.Result.Error -> {
                    networkHint = if (networkStatus == null) "流量数据没读到" else "上次同步 · 刷新失败"
                }
            }
            return@LaunchedEffect
        }

        val result = withContext(Dispatchers.Default) {
            NetworkRepository.load(context.applicationContext)
        }
        when (result) {
            is NetworkRepository.Result.Ok -> {
                val stable = NetworkRepository.stabilize(context, result.status)
                NetworkRepository.cache(context, stable)
                networkStatus = stable
                networkHint = if (stable === result.status) "" else "上次同步"
            }

            is NetworkRepository.Result.NeedLogin -> {
                networkHint = if (networkStatus == null) "登录后查看" else "上次同步 · 登录已过期"
            }

            is NetworkRepository.Result.Error -> {
                val activity = webHostOrNull(context)
                if (activity != null) {
                    networkHint = "正在同步校园网流量…"
                    networkWebReader?.cancel()
                    val deferred = CompletableDeferred<NetworkRepository.Status?>()
                    val reader = NetworkWebReader(
                        activity = activity,
                        onResult = { deferred.complete(it) },
                        onFailure = { deferred.complete(null) }
                    )
                    networkWebReader = reader
                    reader.start()
                    val status = withTimeoutOrNull(25_000) { deferred.await() }
                    if (status == null && networkWebReader === reader) {
                        com.zhchmmx.idutmaterial.data.Diagnostics.log(context, "首页网页兜底：25 秒等待超时")
                    }
                    if (networkWebReader === reader) {
                        reader.cancel()
                        networkWebReader = null
                    }
                    if (status != null) {
                        val stable = NetworkRepository.stabilize(context, status)
                        NetworkRepository.cache(context, stable)
                        networkStatus = stable
                        networkHint = if (stable === status) "" else "上次同步"
                    } else if (networkStatus == null) {
                        networkHint = "流量数据没读到"
                    } else {
                        networkHint = "上次同步 · 刷新失败"
                    }
                } else if (networkStatus == null) {
                    networkHint = "流量数据没读到"
                } else {
                    networkHint = "上次同步 · 刷新失败"
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            examReader?.cancel()
            examReader = null
            networkWebReader?.cancel()
            networkWebReader = null
        }
    }

    LaunchedEffect(refreshKey, loggedIn) {
        if (!loggedIn) {
            examData = null
            examReader?.cancel()
            examReader = null
            return@LaunchedEffect
        }
        val activity = webHostOrNull(context) ?: return@LaunchedEffect
        if (examData == null) {
            examData = com.zhchmmx.idutmaterial.data.ExamCache.load(context)
        }
        examReader?.cancel()
        val deferred = CompletableDeferred<ExamData?>()
        val reader = AcademicWebReader(
            activity = activity,
            kind = AcademicKind.EXAM,
            onResult = { result ->
                deferred.complete(
                    (result as? AcademicLoadResult.Exam)?.data
                )
            }
        )
        examReader = reader
        reader.start()
        val data = withTimeoutOrNull(30_000) { deferred.await() }
        if (examReader === reader) {
            reader.cancel()
            examReader = null
        }
        if (data != null) {
            examData = data
            com.zhchmmx.idutmaterial.data.ExamCache.save(context, data)
            ReminderScheduler.updateExam(context, data)
        }
    }

    val cardsEnabled = loggedIn
    val openSchedule: () -> Unit = {
        if (cardsEnabled) scheduleModule?.let(onOpenModule) else onLogin()
    }
    val openEcard: () -> Unit = {
        if (cardsEnabled) ecardModule?.let(onOpenModule) else onLogin()
    }
    val openExam: () -> Unit = {
        if (cardsEnabled) examModule?.let(onOpenModule) else onLogin()
    }
    val agenda = todayAgenda(schedule, examData, now, scheduleHint)
    val displayName = remember(loggedIn, refreshKey) {
        if (loggedIn) AuthManager.displayName(context) else null
    }

    val updateBanner by UpdateManager.banner.collectAsState()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 32.dp + glassBottomBarInset()),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        if (updateBanner !is UpdateBannerState.Hidden) {
            item {
                UpdateBannerCard(state = updateBanner)
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = if (displayName != null) "$displayName，你好！" else "My大工",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = dateText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = { editMode = !editMode }) {
                    Text(if (editMode) "完成" else "编辑")
                }
            }
        }

        item {
            SectionTitle(
                text = "小组件",
                trailing = if (editMode) {
                    {
                        IconButton(onClick = { showWidgetPicker = true }) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = "添加小组件",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                } else null
            )
        }

        item {
            HomeWidgetGrid(
                widgets = widgets,
                editMode = editMode,
                agenda = agenda,
                balance = balance,
                balanceHint = balanceHint,
                networkStatus = networkStatus,
                networkHint = networkHint,
                libraryStatus = libraryStatus,
                libraryHint = libraryHint,
                onOpenSchedule = openSchedule,
                onOpenExam = openExam,
                onOpenEcard = openEcard,
                onOpenNetwork = { networkModule?.let(onOpenModule) },
                onOpenLibrary = {
                    allModules.firstOrNull { it.name.contains("图书借阅") }?.let(onOpenModule)
                },
                onResize = { id, target ->
                    updateWidgets(widgets.map { w ->
                        if (w.id == id) w.copy(size = target) else w
                    })
                },
                onRemove = { id -> updateWidgets(widgets.filterNot { it.id == id }) },
                onReorder = { orderedIds ->
                    val byId = widgets.associateBy { it.id }
                    val next = orderedIds.mapNotNull { byId[it] }
                    if (next.size == widgets.size) updateWidgets(next)
                }
            )
        }

        if (!loggedIn) {
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "先登录，再查数据",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "使用学号和统一身份认证密码，登录一次，课表、成绩、玉兰卡都会自动放行。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(Modifier.height(14.dp))
                        Button(onClick = onLogin) {
                            Text("去登录")
                        }
                    }
                }
            }
        }

        item {
            SectionTitle(
                text = "常用服务",
                trailing = if (editMode) {
                    {
                        IconButton(onClick = { showServicePicker = true }) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = "添加服务",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                } else null
            )
        }

        if (shortcuts.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(18.dp)) {
                        Text(
                            text = "首页还没有常用服务",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "从服务列表里挑几个放到首页，之后还能随时调整顺序。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "去「服务」页长按任意服务，就能加到首页。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            item {
                ModuleGrid(
                    modules = shortcuts,
                    onOpen = onOpenModule,
                    editMode = editMode,
                    onReorder = { ids ->
                        // 拖动只改了可见顺序，退出编辑模式前不落盘也无所谓，松手即提交。
                        if (ids.size == shortcutIds.size && ids.toSet() == shortcutIds.toSet()) {
                            updateShortcuts(ids)
                        }
                    },
                    onRemove = { id -> updateShortcuts(shortcutIds - id) }
                )
            }
            if (editMode) {
                item {
                    Text(
                        text = "长按图标拖动排序，点右上角的叉可以移除。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showWidgetPicker) {
        WidgetPickerSheet(
            widgets = widgets,
            onAdd = { id ->
                if (widgets.none { it.id == id }) {
                    updateWidgets(widgets + HomeWidget(id, com.zhchmmx.idutmaterial.data.WidgetSize.HALF))
                }
            },
            onDismiss = { showWidgetPicker = false }
        )
    }

    if (showServicePicker) {
        ServicePickerSheet(
            modules = allModules,
            addedIds = shortcutIds.toSet(),
            onAdd = { id ->
                if (id !in shortcutIds) updateShortcuts(shortcutIds + id)
            },
            onDismiss = { showServicePicker = false }
        )
    }
}

/**
 * 首页顶部的更新横幅：有更新常驻；WiFi 下自动静默下载并显示进度；
 * 下载完成点击安装，未下载点击开始。全程不弹窗。
 */
@Composable
private fun UpdateBannerCard(state: UpdateBannerState) {
    val context = LocalContext.current
    val downloading = state is UpdateBannerState.Downloading
    // iOS 装不了 APK，也没有应用商店渠道：横幅只做提示，点击带用户去 Release 页。
    val externalOnly = !platformSupportsSilentUpdate
    val title: String
    val subtitle: String
    val version: String
    val notes: String
    when (state) {
        is UpdateBannerState.Available -> {
            version = state.info.version
            notes = state.info.releaseNotes
            title = "My大工有新版本 $version"
            subtitle = if (externalOnly) "点击前往 GitHub Release 下载" else "点击此处下载并更新"
        }
        is UpdateBannerState.Downloading -> {
            version = state.version
            notes = state.notes
            title = "正在下载新版本 $version"
            subtitle = if (state.percent >= 0) "已下载 ${state.percent}%" else "正在下载…"
        }
        is UpdateBannerState.Ready -> {
            version = state.version
            notes = state.notes
            title = "My大工新版本 $version 下载完成"
            subtitle = "点击此处安装"
        }
        UpdateBannerState.Hidden -> return
    }
    var notesExpanded by remember(version) { mutableStateOf(false) }
    var notesCanExpand by remember(version) { mutableStateOf(false) }
    val noteText = notes.ifBlank { "新版本已发布。" }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !downloading) {
                when (state) {
                    is UpdateBannerState.Available ->
                        if (externalOnly) {
                            UpdateManager.openReleasePage(context, state.info)
                        } else {
                            UpdateManager.download(context, state.info, silent = true)
                        }
                    is UpdateBannerState.Ready -> UpdateManager.installReady(context)
                    else -> Unit
                }
            },
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.SystemUpdateAlt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                    )
                }
                if (!downloading) {
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.6f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = noteText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                maxLines = if (notesExpanded) Int.MAX_VALUE else 5,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { result ->
                    if (!notesExpanded && result.hasVisualOverflow) notesCanExpand = true
                }
            )
            if (notesCanExpand || notesExpanded) {
                Text(
                    text = if (notesExpanded) "收起" else "展开",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .clickable { notesExpanded = !notesExpanded }
                )
            }

            if (state is UpdateBannerState.Downloading) {
                Spacer(Modifier.height(8.dp))
                if (state.percent >= 0) {
                    LinearProgressIndicator(
                        progress = { state.percent / 100f },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

data class TodayCourse(
    val label: String,
    val title: String,
    val detail: String,
    val badge: String?,
    val running: Boolean,
    val start: LocalTime? = null,
    val end: LocalTime? = null,
    val isExam: Boolean = false
)

/**
 * 首页只显示“正在进行”和“下一项”。已经结束的课程/考试不再展示，
 * 这样课程下课后会自动换到下一节课，或者换到当天下一场考试。
 */
private fun todayAgenda(
    schedule: ScheduleRepository.Schedule?,
    examData: ExamData?,
    now: LocalTime,
    hint: String
): TodayCourse {
    val entries = courseAgenda(schedule, now) + examAgenda(examData, now)
    val current = entries
        .filter { it.running }
        .minWithOrNull(
            compareBy<TodayCourse> { if (it.isExam) 0 else 1 }
                .thenBy { it.end ?: LocalTime.MAX }
        )
    if (current != null) return current

    val next = entries
        .filter { !it.running }
        .minWithOrNull(
            compareBy<TodayCourse> { it.start ?: LocalTime.MAX }
                .thenBy { if (it.isExam) 0 else 1 }
        )
    if (next != null) return next

    return if (schedule == null) {
        val title = if (hint.contains("正在")) "正在读取…" else "课表未连接"
        TodayCourse("今日课程", title, hint, null, false)
    } else {
        TodayCourse("今日安排", "今天没有安排了", "没有正在或即将开始的课程/考试", null, false)
    }
}

private fun courseAgenda(
    schedule: ScheduleRepository.Schedule?,
    now: LocalTime
): List<TodayCourse> {
    if (schedule == null) return emptyList()
    val today = LocalDate.now().dayOfWeek.value
    val currentWeek = schedule.currentWeek
    val slots = schedule.timeSlots.associateBy { it.indexNo }
    val courses = schedule.courses
        .filter { course ->
            course.weekday == today &&
                (currentWeek == null || course.weeksAll || currentWeek in course.weeks)
        }
        .sortedBy { it.startUnit }

    fun startOf(course: ScheduleRepository.Course): LocalTime? =
        slots[course.startUnit]?.start?.let { runCatching { LocalTime.parse(it) }.getOrNull() }

    fun endOf(course: ScheduleRepository.Course): LocalTime? =
        slots[course.endUnit]?.end?.let { runCatching { LocalTime.parse(it) }.getOrNull() }

    return courses.mapNotNull { course ->
        val start = startOf(course) ?: return@mapNotNull null
        val end = endOf(course) ?: return@mapNotNull null
        val timeText = "${start.format(SHORT_TIME)}–${end.format(SHORT_TIME)}"
        val detail = buildString {
            append(timeText)
            course.room?.takeIf { it.isNotBlank() }?.let { append(" · ").append(it) }
        }
        when {
            now.isBefore(start) -> TodayCourse(
                label = "下一节课",
                title = course.name,
                detail = detail,
                badge = "还有 ${timeUntil(now, start)}",
                running = false,
                start = start,
                end = end
            )

            !now.isBefore(start) && now.isBefore(end) -> TodayCourse(
                label = "正在上课",
                title = course.name,
                detail = detail,
                badge = "还有 ${timeUntil(now, end)} 下课",
                running = true,
                start = start,
                end = end
            )

            else -> null
        }
    }
}

private fun examAgenda(data: ExamData?, now: LocalTime): List<TodayCourse> {
    val today = LocalDate.now()
    return data?.records.orEmpty().mapNotNull { exam ->
        if (examDate(exam.examTime) != today) return@mapNotNull null
        if (examFinishedStatus(exam.status)) return@mapNotNull null
        val range = examRange(exam.examTime) ?: return@mapNotNull null
        val start = range.first
        val parsedEnd = range.second
        val end = if (parsedEnd != null && parsedEnd.isAfter(start)) {
            parsedEnd
        } else {
            start.plusHours(2)
        }
        if (!now.isBefore(end)) return@mapNotNull null

        val place = exam.place.takeIf { it.isNotBlank() } ?: "地点待定"
        val running = !now.isBefore(start)
        TodayCourse(
            label = if (running) "正在考试" else "下一场考试",
            title = exam.courseName,
            detail = "${exam.examTime} · $place",
            badge = if (running) {
                "还有 ${timeUntil(now, end)} 结束"
            } else {
                "还有 ${timeUntil(now, start)}"
            },
            running = running,
            start = start,
            end = end,
            isExam = true
        )
    }
}

private fun examFinishedStatus(status: String?): Boolean {
    val text = status.orEmpty().trim()
    return text.contains("已结束") ||
        text.contains("已完成") ||
        text.contains("已取消") ||
        text.contains("已考") ||
        text == "结束" ||
        text == "取消"
}

private fun examRange(raw: String): Pair<LocalTime, LocalTime?>? {
    val range = ExamTimeParser.parseRange(raw, LocalDate.now()) ?: return null
    return range.first.toLocalTime() to range.second?.toLocalTime()
}

private fun examDate(text: String): LocalDate? {
    val ymd = Regex("""(\d{4})\s*[-/.年]\s*(\d{1,2})\s*[-/.月]\s*(\d{1,2})""")
        .find(text)
    if (ymd != null) {
        return runCatching {
            LocalDate.of(
                ymd.groupValues[1].toInt(),
                ymd.groupValues[2].toInt(),
                ymd.groupValues[3].toInt()
            )
        }.getOrNull()
    }
    val md = Regex("""(\d{1,2})\s*月\s*(\d{1,2})\s*日""").find(text)
    if (md != null) {
        return runCatching {
            LocalDate.of(
                LocalDate.now().year,
                md.groupValues[1].toInt(),
                md.groupValues[2].toInt()
            )
        }.getOrNull()
    }
    return null
}

private val SHORT_TIME = DateTimeFormatter.ofPattern("HH:mm")

private fun timeUntil(now: LocalTime, target: LocalTime): String {
    val minutes = Duration.between(now, target).toMinutes()
    if (minutes <= 0) return "马上"
    val hours = minutes / 60
    val rest = minutes % 60
    return if (hours > 0) "$hours 小时 $rest 分钟" else "$rest 分钟"
}
