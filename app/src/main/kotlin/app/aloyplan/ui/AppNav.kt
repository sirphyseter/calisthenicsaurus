package app.aloyplan.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.aloyplan.data.PlanRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import app.aloyplan.ui.history.HistoryScreen
import app.aloyplan.ui.onboarding.OnboardingScreen
import app.aloyplan.ui.plantext.PlanTextScreen
import app.aloyplan.ui.session.SessionScreen
import app.aloyplan.ui.settings.SettingsScreen
import app.aloyplan.ui.today.TodayScreen
import kotlinx.coroutines.flow.first

/** Reads once whether the first-start questions were answered. Later changes must not move the start screen. */
class StartViewModel(repo: PlanRepository) : ViewModel() {
    val onboarded: StateFlow<Boolean?> = flow { emit(repo.settings.first().onboarded) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
}

object Routes {
    const val ONBOARDING = "onboarding"
    const val TODAY = "today"
    const val SESSION = "session"
    const val HISTORY = "history"
    const val PLAN = "plan"
    const val SETTINGS = "settings"
}

private val tabs = listOf(Routes.TODAY to "Today", Routes.HISTORY to "History", Routes.PLAN to "Plan", Routes.SETTINGS to "Settings")

@Composable
fun AppNav() {
    val startVm = appViewModel { app, _ -> StartViewModel(app.repository) }
    val onboarded by startVm.onboarded.collectAsStateWithLifecycle()
    val start = when (onboarded) {
        null -> return
        true -> Routes.TODAY
        false -> Routes.ONBOARDING
    }
    val nav = rememberNavController()
    val route = nav.currentBackStackEntryAsState().value?.destination?.route

    Scaffold(
        bottomBar = { if (tabs.any { it.first == route }) TabBar(nav, route) },
    ) { padding ->
        NavHost(nav, startDestination = start, modifier = Modifier.padding(padding)) {
            composable(Routes.ONBOARDING) {
                OnboardingScreen(onDone = {
                    nav.navigate(Routes.TODAY) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
                })
            }
            composable(Routes.TODAY) { TodayScreen(onStartSession = { nav.navigate(Routes.SESSION) }) }
            composable(Routes.SESSION) { SessionScreen(onClose = { nav.popBackStack(Routes.TODAY, inclusive = false) }) }
            composable(Routes.HISTORY) { HistoryScreen() }
            composable(Routes.PLAN) { PlanTextScreen() }
            composable(Routes.SETTINGS) { SettingsScreen() }
        }
    }
}

@Composable
private fun TabBar(nav: NavHostController, current: String?) {
    Surface(tonalElevation = 3.dp) {
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 4.dp)) {
            tabs.forEach { (route, label) ->
                val isCurrent = route == current
                TextButton(
                    onClick = {
                        if (!isCurrent) nav.navigate(route) {
                            popUpTo(Routes.TODAY) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    modifier = Modifier.weight(1f).semantics {
                        role = Role.Tab
                        selected = isCurrent
                    },
                ) {
                    Text(
                        label,
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                        color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
