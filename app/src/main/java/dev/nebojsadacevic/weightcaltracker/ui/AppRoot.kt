package dev.nebojsadacevic.weightcaltracker.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.savedstate.read
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.ui.editor.EditorScreen
import dev.nebojsadacevic.weightcaltracker.ui.editor.EditorState
import dev.nebojsadacevic.weightcaltracker.ui.editor.EditorViewModel
import dev.nebojsadacevic.weightcaltracker.ui.goal.GoalScreen
import dev.nebojsadacevic.weightcaltracker.ui.goal.GoalViewModel
import dev.nebojsadacevic.weightcaltracker.ui.history.HistoryScreen
import dev.nebojsadacevic.weightcaltracker.ui.settings.DataViewModel
import dev.nebojsadacevic.weightcaltracker.ui.stats.StatisticsScreen
import dev.nebojsadacevic.weightcaltracker.ui.stats.StatsViewModel
import dev.nebojsadacevic.weightcaltracker.ui.settings.SettingsScreen
import dev.nebojsadacevic.weightcaltracker.ui.today.CalorieDayScreen
import dev.nebojsadacevic.weightcaltracker.ui.today.TodayScreen
import dev.nebojsadacevic.weightcaltracker.ui.today.WeighInsScreen
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.merge
import java.time.LocalDate

private enum class Destination(val route: String, val title: String, val icon: Int) {
    TODAY("today", "Today", R.drawable.ic_today),
    HISTORY("history", "History", R.drawable.ic_history),
    STATISTICS("statistics", "Statistics", R.drawable.ic_statistics),
    GOAL("goal", "Goal", R.drawable.ic_goal),
}

/** Today's list of weigh-ins, reached from Today. */
private const val WEIGH_INS_ROUTE = "weighins"

private const val SETTINGS_ROUTE = "settings"

/** One day's calorie entries, reached from Today and History. */
private const val CALORIE_DAY_ROUTE = "calories/{date}"

private fun calorieDayRoute(date: LocalDate) = "calories/${date.toEpochDay()}"

/** How long a change of screen takes to fade. */
private const val FADE_MILLIS = 180

/** The editor as it was last shown, kept for its fade-out. Not observed: it only feeds the fade. */
private class LastEditor(var state: EditorState? = null)

/** The main screens, with the editor shown on top of them. */
@Composable
fun AppRoot(
    logViewModel: LogViewModel,
    editorViewModel: EditorViewModel,
    dataViewModel: DataViewModel,
    statsViewModel: StatsViewModel,
    goalViewModel: GoalViewModel,
) {
    val editor by editorViewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    LifecycleResumeEffect(Unit) {
        logViewModel.refreshToday()
        onPauseOrDispose {}
    }

    LaunchedEffect(editorViewModel, dataViewModel) {
        // A newer change replaces the message of the one before it.
        merge(editorViewModel.messages, dataViewModel.messages).collectLatest { message ->
            val result = snackbar.showSnackbar(
                message = message.text,
                actionLabel = "Undo",
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) editorViewModel.undo(message)
        }
    }

    Box(Modifier.fillMaxSize()) {
        // Kept underneath the editor so that scroll positions survive it.
        MainScreens(logViewModel, editorViewModel, dataViewModel, statsViewModel, goalViewModel, snackbar)
        // The editor fades like every other screen. It keeps showing what it showed
        // last while it fades out, because its state is already gone by then.
        val lastEditor = remember { LastEditor() }
        editor?.let { lastEditor.state = it }
        // Captured by the content below, so that it is redrawn with every keystroke.
        val shown = editor ?: lastEditor.state
        AnimatedVisibility(
            visible = editor != null,
            enter = fadeIn(tween(FADE_MILLIS)),
            exit = fadeOut(tween(FADE_MILLIS)),
        ) {
            shown?.let { EditorScreen(it, editorViewModel) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainScreens(
    logViewModel: LogViewModel,
    editorViewModel: EditorViewModel,
    dataViewModel: DataViewModel,
    statsViewModel: StatsViewModel,
    goalViewModel: GoalViewModel,
    snackbar: SnackbarHostState,
) {
    val state by logViewModel.state.collectAsStateWithLifecycle()
    val navigation = rememberNavController()
    val entry by navigation.currentBackStackEntryAsState()
    val current = Destination.entries.firstOrNull { it.route == entry?.destination?.route }
        ?: Destination.TODAY
    val route = entry?.destination?.route
    // Set on the screens opened on top of a main screen.
    val detailTitle = when (route) {
        SETTINGS_ROUTE -> "Settings"
        WEIGH_INS_ROUTE -> "Today's weigh-ins"
        CALORIE_DAY_ROUTE -> entry?.dateArgument()?.let {
            if (it == state.today) "Today's calories" else Formats.date(it)
        }
        else -> null
    }
    var pickingMonth by rememberSaveable { mutableStateOf(false) }
    val data by dataViewModel.state.collectAsStateWithLifecycle()
    val settings by statsViewModel.settings.collectAsStateWithLifecycle()
    val goals by goalViewModel.goals.collectAsStateWithLifecycle()
    val calorieTarget by statsViewModel.calorieTarget.collectAsStateWithLifecycle()
    val calorieWeeks by statsViewModel.calorieWeeks.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(detailTitle ?: current.title) },
                navigationIcon = {
                    if (route != null && detailTitle != null) {
                        // Naming the screen makes a second tap harmless.
                        IconButton(onClick = { navigation.popBackStack(route, inclusive = true) }) {
                            Icon(painterResource(R.drawable.ic_arrow_back), "Back")
                        }
                    }
                },
                actions = {
                    if (detailTitle == null && current == Destination.HISTORY &&
                        !state.days.isNullOrEmpty()
                    ) {
                        IconButton(onClick = { pickingMonth = true }) {
                            Icon(painterResource(R.drawable.ic_calendar), "Jump to month")
                        }
                    }
                    if (detailTitle == null) {
                        IconButton(
                            onClick = {
                                navigation.navigate(SETTINGS_ROUTE) { launchSingleTop = true }
                            },
                        ) { Icon(painterResource(R.drawable.ic_settings), "Settings") }
                    }
                },
            )
        },
        bottomBar = {
            if (detailTitle == null) NavigationBar {
                Destination.entries.forEach { destination ->
                    NavigationBarItem(
                        selected = destination == current,
                        onClick = { navigateToTab(navigation, destination) },
                        icon = { Icon(painterResource(destination.icon), null) },
                        label = { Text(destination.title) },
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        NavHost(
            navController = navigation,
            startDestination = Destination.TODAY.route,
            modifier = Modifier.padding(padding),
            // Every change of screen, going forward or back, is the same fade. Without
            // these, going back shrinks the screen as it fades (the library's default).
            enterTransition = { fadeIn(tween(FADE_MILLIS)) },
            exitTransition = { fadeOut(tween(FADE_MILLIS)) },
            popEnterTransition = { fadeIn(tween(FADE_MILLIS)) },
            popExitTransition = { fadeOut(tween(FADE_MILLIS)) },
            predictivePopEnterTransition = { fadeIn(tween(FADE_MILLIS)) },
            predictivePopExitTransition = { fadeOut(tween(FADE_MILLIS)) },
        ) {
            composable(Destination.TODAY.route) {
                TodayScreen(
                    state = state,
                    onAddWeight = { editorViewModel.addWeight() },
                    onShowWeighIns = {
                        navigation.navigate(WEIGH_INS_ROUTE) { launchSingleTop = true }
                    },
                    onAddCalories = { editorViewModel.addCalories() },
                    onShowCalories = {
                        navigation.navigate(calorieDayRoute(state.today)) { launchSingleTop = true }
                    },
                    settings = settings,
                    goals = goals,
                    onShowGoal = { navigateToTab(navigation, Destination.GOAL) },
                    calorieTarget = calorieTarget,
                    calorieWeeks = calorieWeeks,
                )
            }
            composable(SETTINGS_ROUTE) {
                SettingsScreen(data, dataViewModel)
            }
            composable(WEIGH_INS_ROUTE) {
                WeighInsScreen(
                    state = state,
                    onAdd = { editorViewModel.addWeight() },
                    onEdit = editorViewModel::editWeight,
                )
            }
            composable(CALORIE_DAY_ROUTE) { backStackEntry ->
                val date = backStackEntry.dateArgument() ?: return@composable
                CalorieDayScreen(
                    state = state,
                    date = date,
                    onAdd = { editorViewModel.addCalories(date) },
                    onEdit = editorViewModel::editCalories,
                )
            }
            composable(Destination.STATISTICS.route) {
                StatisticsScreen(
                    state = state,
                    settings = settings,
                    onSmoothing = statsViewModel::setSmoothing,
                    onPrediction = statsViewModel::setPrediction,
                    onRecentWeight = statsViewModel::setRecentWeight,
                    calorieTarget = calorieTarget,
                    onCalorieTarget = statsViewModel::setCalorieTarget,
                    calorieWeeks = calorieWeeks,
                    onCalorieWeeks = statsViewModel::setCalorieWeeks,
                )
            }
            composable(Destination.GOAL.route) {
                GoalScreen(
                    state = state,
                    goals = goals,
                    settings = settings,
                    onSetGoal = { goalViewModel.setGoal(it, state.today) },
                    onEndGoal = { goalViewModel.endGoal(state.today) },
                )
            }
            composable(Destination.HISTORY.route) {
                HistoryScreen(
                    state = state,
                    pickingMonth = pickingMonth,
                    onPickingMonthDone = { pickingMonth = false },
                    onAddWeight = { editorViewModel.addWeight(it) },
                    onEditWeight = editorViewModel::editWeight,
                    onAddCalories = { editorViewModel.addCalories(it) },
                    onShowCalories = {
                        navigation.navigate(calorieDayRoute(it)) { launchSingleTop = true }
                    },
                )
            }
        }
    }
}

private fun navigateToTab(navigation: NavHostController, destination: Destination) {
    navigation.navigate(destination.route) {
        popUpTo(navigation.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

private fun NavBackStackEntry.dateArgument(): LocalDate? =
    arguments?.read { getStringOrNull("date") }?.toLongOrNull()?.let(LocalDate::ofEpochDay)
