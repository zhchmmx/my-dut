package com.zhchmmx.idut.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.zhchmmx.idut.ui.screens.CardScreen
import com.zhchmmx.idut.ui.screens.ExamScreen
import com.zhchmmx.idut.ui.screens.GradeScreen
import com.zhchmmx.idut.ui.screens.HomeScreen
import com.zhchmmx.idut.ui.screens.LoginScreen
import com.zhchmmx.idut.ui.screens.MessagesScreen
import com.zhchmmx.idut.ui.screens.ScheduleScreen
import com.zhchmmx.idut.ui.screens.SettingsScreen
import com.zhchmmx.idut.ui.screens.WebScreen
import com.zhchmmx.idut.ui.theme.Appearance
import com.zhchmmx.idut.ui.theme.IDUTTheme

sealed interface Route {
    data object Home : Route
    data object Login : Route
    data object Schedule : Route
    data object Grades : Route
    data object Exams : Route
    data object Card : Route
    data object Messages : Route
    data object Settings : Route
    data class Web(val url: String, val title: String) : Route
}

@Composable
fun App() {
    var accentIndex by remember { mutableStateOf(Appearance.accentIndex()) }
    var darkMode by remember { mutableStateOf(Appearance.darkMode()) }

    val backStack = remember { mutableStateListOf<Route>(Route.Home) }
    val current = backStack.last()

    fun navigate(route: Route) {
        backStack.add(route)
    }

    fun back() {
        if (backStack.size > 1) backStack.removeAt(backStack.size - 1)
    }

    IDUTTheme(
        accent = Appearance.accents[accentIndex].second,
        darkMode = darkMode
    ) {
        Surface(modifier = Modifier.fillMaxSize()) {
            PlatformBackHandler(enabled = backStack.size > 1, onBack = { back() })

            when (val route = current) {
                Route.Home -> HomeScreen(
                    onNavigate = { navigate(it) },
                    onOpenWeb = { url, title -> navigate(Route.Web(url, title)) }
                )

                Route.Login -> LoginScreen(
                    onBack = { back() },
                    onLoggedIn = { back() },
                    onOpenWeb = { url, title -> navigate(Route.Web(url, title)) }
                )

                Route.Schedule -> ScheduleScreen(
                    onBack = { back() },
                    onNeedLogin = { navigate(Route.Login) }
                )

                Route.Grades -> GradeScreen(
                    onBack = { back() },
                    onNeedLogin = { navigate(Route.Login) },
                    onOpenWeb = { url, title -> navigate(Route.Web(url, title)) }
                )

                Route.Exams -> ExamScreen(
                    onBack = { back() },
                    onNeedLogin = { navigate(Route.Login) },
                    onOpenWeb = { url, title -> navigate(Route.Web(url, title)) }
                )

                Route.Card -> CardScreen(
                    onBack = { back() },
                    onNeedLogin = { navigate(Route.Login) },
                    onOpenWeb = { url, title -> navigate(Route.Web(url, title)) }
                )

                Route.Messages -> MessagesScreen(
                    onBack = { back() },
                    onNeedLogin = { navigate(Route.Login) }
                )

                Route.Settings -> SettingsScreen(
                    onBack = { back() },
                    accentIndex = accentIndex,
                    darkMode = darkMode,
                    onAccentChange = {
                        accentIndex = it
                        Appearance.setAccentIndex(it)
                    },
                    onDarkModeChange = {
                        darkMode = it
                        Appearance.setDarkMode(it)
                    },
                    onLoggedOut = {
                        while (backStack.size > 1) backStack.removeAt(backStack.size - 1)
                    }
                )

                is Route.Web -> WebScreen(
                    url = route.url,
                    title = route.title,
                    onBack = { back() }
                )
            }
        }
    }
}