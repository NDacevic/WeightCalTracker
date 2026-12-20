package dev.nebojsadacevic.weightcaltracker.ui

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.savedstate.read
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.ui.components.AppTopBar
import dev.nebojsadacevic.weightcaltracker.ui.components.DatePill
import dev.nebojsadacevic.weightcaltracker.ui.components.FloatingNavBar
import dev.nebojsadacevic.weightcaltracker.ui.components.FloatingNavItem
import dev.nebojsadacevic.weightcaltracker.ui.components.ScreenTitle
import dev.nebojsadacevic.weightcaltracker.ui.components.SquareIconButton
import dev.nebojsadacevic.weightcaltracker.ui.calculators.CalculatorsScreen
import dev.nebojsadacevic.weightcaltracker.ui.calculators.CalculatorsViewModel
import dev.nebojsadacevic.weightcaltracker.ui.editor.EditorSheet
import dev.nebojsadacevic.weightcaltracker.ui.foods.FoodsScreen
import dev.nebojsadacevic.weightcaltracker.ui.foods.FoodsViewModel
import dev.nebojsadacevic.weightcaltracker.ui.components.OceanSnackbar
import dev.nebojsadacevic.weightcaltracker.ui.editor.EditorState
import dev.nebojsadacevic.weightcaltracker.ui.editor.EditorViewModel
import dev.nebojsadacevic.weightcaltracker.ui.goal.GoalViewModel
import dev.nebojsadacevic.weightcaltracker.ui.history.HistoryViewModel
import dev.nebojsadacevic.weightcaltracker.ui.history.HistoryScreen
import dev.nebojsadacevic.weightcaltracker.ui.settings.SettingsViewModel
import dev.nebojsadacevic.weightcaltracker.ui.stats.StatisticsDetailsScreen
import dev.nebojsadacevic.weightcaltracker.ui.stats.StatisticsScreen
import dev.nebojsadacevic.weightcaltracker.ui.stats.StatisticsViewModel
import dev.nebojsadacevic.weightcaltracker.ui.settings.SettingsScreen
import dev.nebojsadacevic.weightcaltracker.ui.today.CalorieDayScreen
import dev.nebojsadacevic.weightcaltracker.ui.today.DayViewModel
import dev.nebojsadacevic.weightcaltracker.ui.today.TodayScreen
import dev.nebojsadacevic.weightcaltracker.ui.today.TodayViewModel
import dev.nebojsadacevic.weightcaltracker.ui.today.WeighInsScreen
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.LocalDate

private enum class Destination(val route: String, @StringRes val title: Int, val icon: Int) {
    TODAY("today", R.string.home, R.drawable.ic_home),
    CALCULATORS("calculators", R.string.calculators, R.drawable.ic_calculate),
    FOODS("foods", R.string.foods, R.drawable.ic_restaurant),
    STATISTICS("statistics", R.string.graph, R.drawable.ic_show_chart),
}

/** The tab's icon when it is selected: Home fills in, the others stay as they are. */
private val Destination.selectedIcon: Int
    get() = if (this == Destination.TODAY) R.drawable.ic_home_filled else icon

/** Today's list of weigh-ins, reached from Today. */
private const val WEIGH_INS_ROUTE = "weighins"

private const val SETTINGS_ROUTE = "settings"

/** Every day's weigh-ins and calories, reached from Graph. */
private const val HISTORY_ROUTE = "history"

/** The figures behind the charts, reached from Graph. */
private const val STATISTICS_DETAILS_ROUTE = "statistics/details"

/** The argument of [CALORIE_DAY_ROUTE]: the day as an epoch day. */
internal const val DATE_ARGUMENT = "date"

/** One day's calorie entries, reached from Today and History. */
private const val CALORIE_DAY_ROUTE = "calories/{$DATE_ARGUMENT}"

private fun calorieDayRoute(date: LocalDate) = "calories/${date.toEpochDay()}"

/** The day in a route's [DATE_ARGUMENT]; null if it has none or it cannot be read. */
internal fun dateFromArgument(value: String?): LocalDate? = value?.toLongOrNull()?.let(LocalDate::ofEpochDay)

/** How long a change of screen takes to fade. */
private const val FADE_MILLIS = 180

/** The editor as it was last shown, kept for its fade-out. Not observed: it only feeds the fade. */
private class LastEditor(var state: EditorState? = null)

/** The main screens, with the editor shown on top of them. */
@Composable
fun AppRoot(
    editorViewModel: EditorViewModel,
    today: Today,
    logStore: LogStore,
    appMessages: AppMessages,
) {
    val editor by editorViewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current

    LifecycleResumeEffect(Unit) {
        // The date may have changed while the app was away.
        today.refresh()
        onPauseOrDispose {}
    }

    LaunchedEffect(appMessages) {
        // A newer message replaces the one before it. Only a change that can be undone offers it.
        appMessages.messages.collectLatest { message ->
            val strings = ResourceStrings(resources)
            val result = snackbar.showSnackbar(
                message = message.text.resolve(strings),
                actionLabel = message.undo?.let { resources.getString(R.string.undo) },
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) appMessages.undo(message)
        }
    }

    Box(Modifier.fillMaxSize()) {
        // Kept underneath the editor so that scroll positions survive it.
        MainScreens(editorViewModel, today, logStore, snackbar)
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
            shown?.let {
                EditorSheet(
                    it,
                    editorViewModel,
                    // The sheet rises from the bottom while the screen behind it darkens.
                    Modifier.animateEnterExit(
                        enter = slideInVertically(tween(FADE_MILLIS)) { height -> height },
                        exit = slideOutVertically(tween(FADE_MILLIS)) { height -> height },
                    ),
                )
            }
        }
    }
}

/**
 * The navigation and the screens. Each screen gets its own view model and watches only
 * its own state, so a change on one screen does not redraw the others.
 */
@Composable
private fun MainScreens(
    editorViewModel: EditorViewModel,
    today: Today,
    logStore: LogStore,
    snackbar: SnackbarHostState,
) {
    val navigation = rememberNavController()
    val entry by navigation.currentBackStackEntryAsState()
    val current = Destination.entries.firstOrNull { it.route == entry?.destination?.route }
        ?: Destination.TODAY
    val route = entry?.destination?.route
    val todayDate by today.date.collectAsStateWithLifecycle()
    // Only whether there is anything to jump through, so new entries do not redraw the frame.
    val hasEntries by remember(logStore) {
        logStore.days.map { !it.isNullOrEmpty() }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(false)
    // Set on the screens opened on top of a main screen.
    val detailTitle = detailTitle(route, entry, todayDate)
    var pickingMonth by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            MainTopBar(navigation, route, current, detailTitle, todayDate, hasEntries, onPickMonth = { pickingMonth = true })
        },
        bottomBar = {
            if (detailTitle == null) MainNavBar(navigation, current)
        },
        snackbarHost = {
            SnackbarHost(snackbar) { data ->
                OceanSnackbar(data)
            }
        },
    ) { padding ->
        MainNavHost(
            navigation, editorViewModel, pickingMonth,
            onPickingMonthDone = { pickingMonth = false },
            modifier = Modifier.padding(padding),
        )
    }
}

/**
 * The bar at the top: a back button and title on a screen opened on top of a main screen,
 * otherwise the date (Today) or the tab's name, and the buttons that open other screens.
 */
@Composable
private fun MainTopBar(
    navigation: NavHostController,
    route: String?,
    current: Destination,
    detailTitle: String?,
    todayDate: LocalDate,
    hasEntries: Boolean,
    onPickMonth: () -> Unit,
) {
    val back: (() -> Unit)? = if (route != null && detailTitle != null) {
        // Naming the screen makes a second tap harmless.
        { navigation.popBackStack(route, inclusive = true) }
    } else {
        null
    }
    AppTopBar(
        leading = {
            when {
                back != null -> {
                    SquareIconButton(R.drawable.ic_arrow_back, stringResource(R.string.back), back)
                    ScreenTitle(detailTitle.orEmpty())
                }
                // Today has no title, only the date.
                current == Destination.TODAY -> DatePill(Formats.date(todayDate))
                else -> ScreenTitle(stringResource(current.title))
            }
        },
        actions = {
            if (route == HISTORY_ROUTE && hasEntries) {
                SquareIconButton(R.drawable.ic_calendar, stringResource(R.string.jump_to_month)) {
                    onPickMonth()
                }
            }
            if (detailTitle == null && current == Destination.STATISTICS) {
                SquareIconButton(R.drawable.ic_details, stringResource(R.string.details)) {
                    navigation.navigate(STATISTICS_DETAILS_ROUTE) { launchSingleTop = true }
                }
                SquareIconButton(R.drawable.ic_list, stringResource(R.string.history)) {
                    navigation.navigate(HISTORY_ROUTE) { launchSingleTop = true }
                }
            }
            if (detailTitle == null) {
                SquareIconButton(R.drawable.ic_settings, stringResource(R.string.settings)) {
                    navigation.navigate(SETTINGS_ROUTE) { launchSingleTop = true }
                }
            }
        },
    )
}

/** The tabs at the bottom, shown on the main screens. */
@Composable
private fun MainNavBar(navigation: NavHostController, current: Destination) {
    FloatingNavBar {
        Destination.entries.forEach { destination ->
            val selected = destination == current
            FloatingNavItem(
                label = stringResource(destination.title),
                icon = if (selected) destination.selectedIcon else destination.icon,
                selected = selected,
                onClick = { navigateToTab(navigation, destination) },
            )
        }
    }
}

/** Every screen and how one leads to another. */
@Composable
private fun MainNavHost(
    navigation: NavHostController,
    editorViewModel: EditorViewModel,
    pickingMonth: Boolean,
    onPickingMonthDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    NavHost(
        navController = navigation,
        startDestination = Destination.TODAY.route,
        modifier = modifier,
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
            val viewModel: TodayViewModel = viewModel(factory = AppViewModels)
            val state by viewModel.state.collectAsStateWithLifecycle()
            state?.let {
                TodayScreen(
                    state = it,
                    onAddWeight = { editorViewModel.addWeight() },
                    onShowWeighIns = {
                        navigation.navigate(WEIGH_INS_ROUTE) { launchSingleTop = true }
                    },
                    onAddCalories = { editorViewModel.addCalories() },
                    onShowCalories = {
                        navigation.navigate(calorieDayRoute(it.today)) { launchSingleTop = true }
                    },
                    onShowGoal = {
                        navigation.navigate(STATISTICS_DETAILS_ROUTE) { launchSingleTop = true }
                    },
                    onShowSettings = {
                        navigation.navigate(SETTINGS_ROUTE) { launchSingleTop = true }
                    },
                )
            }
        }
        composable(SETTINGS_ROUTE) {
            val viewModel: SettingsViewModel = viewModel(factory = AppViewModels)
            val state by viewModel.state.collectAsStateWithLifecycle()
            val autoBackup by viewModel.autoBackup.collectAsStateWithLifecycle()
            val date by viewModel.date.collectAsStateWithLifecycle()
            val goalViewModel: GoalViewModel = viewModel(factory = AppViewModels)
            val goal by goalViewModel.state.collectAsStateWithLifecycle()
            val statsViewModel: StatisticsViewModel = viewModel(factory = AppViewModels)
            val statistics by statsViewModel.state.collectAsStateWithLifecycle()
            SettingsScreen(state, viewModel, autoBackup, date, goal, goalViewModel, statistics, statsViewModel)
        }
        composable(WEIGH_INS_ROUTE) {
            val viewModel: DayViewModel = viewModel(factory = AppViewModels)
            val state by viewModel.state.collectAsStateWithLifecycle()
            state?.let {
                WeighInsScreen(
                    state = it,
                    onAdd = { editorViewModel.addWeight() },
                    onEdit = editorViewModel::editWeight,
                )
            }
        }
        composable(CALORIE_DAY_ROUTE) { backStackEntry ->
            val date = backStackEntry.dateArgument() ?: return@composable
            val viewModel: DayViewModel = viewModel(factory = AppViewModels)
            val state by viewModel.state.collectAsStateWithLifecycle()
            state?.let {
                CalorieDayScreen(
                    state = it,
                    onAdd = { editorViewModel.addCalories(date) },
                    onEdit = editorViewModel::editCalories,
                    onDayGuess = viewModel::setDayGuess,
                )
            }
        }
        composable(Destination.CALCULATORS.route) {
            val viewModel: CalculatorsViewModel = viewModel(factory = AppViewModels)
            val state by viewModel.state.collectAsStateWithLifecycle()
            state?.let { CalculatorsScreen(it, viewModel) }
        }
        composable(Destination.FOODS.route) {
            val viewModel: FoodsViewModel = viewModel(factory = AppViewModels)
            val state by viewModel.state.collectAsStateWithLifecycle()
            state?.let { FoodsScreen(it, viewModel) }
        }
        composable(Destination.STATISTICS.route) {
            val viewModel: StatisticsViewModel = viewModel(factory = AppViewModels)
            val state by viewModel.state.collectAsStateWithLifecycle()
            state?.let { StatisticsScreen(it) }
        }
        composable(STATISTICS_DETAILS_ROUTE) {
            val viewModel: StatisticsViewModel = viewModel(factory = AppViewModels)
            val state by viewModel.state.collectAsStateWithLifecycle()
            val goalViewModel: GoalViewModel = viewModel(factory = AppViewModels)
            val goal by goalViewModel.state.collectAsStateWithLifecycle()
            state?.let { StatisticsDetailsScreen(it, goal) }
        }
        composable(HISTORY_ROUTE) {
            val viewModel: HistoryViewModel = viewModel(factory = AppViewModels)
            val state by viewModel.state.collectAsStateWithLifecycle()
            state?.let {
                HistoryScreen(
                    state = it,
                    pickingMonth = pickingMonth,
                    onPickingMonthDone = onPickingMonthDone,
                    onToggleMonth = viewModel::toggle,
                    onOpenMonth = viewModel::open,
                    onAddWeight = { date -> editorViewModel.addWeight(date) },
                    onEditWeight = editorViewModel::editWeight,
                    onAddCalories = { date -> editorViewModel.addCalories(date) },
                    onShowCalories = { date ->
                        navigation.navigate(calorieDayRoute(date)) { launchSingleTop = true }
                    },
                )
            }
        }
    }
}

/** The title of a screen opened on top of a main screen; null on the main screens themselves. */
@Composable
private fun detailTitle(route: String?, entry: NavBackStackEntry?, todayDate: LocalDate): String? = when (route) {
    SETTINGS_ROUTE -> stringResource(R.string.settings)
    STATISTICS_DETAILS_ROUTE -> stringResource(R.string.details)
    HISTORY_ROUTE -> stringResource(R.string.history)
    WEIGH_INS_ROUTE -> stringResource(R.string.todays_weigh_ins)
    CALORIE_DAY_ROUTE -> entry?.dateArgument()?.let {
        if (it == todayDate) stringResource(R.string.todays_calories) else Formats.date(it)
    }
    else -> null
}

private fun navigateToTab(navigation: NavHostController, destination: Destination) {
    navigation.navigate(destination.route) {
        popUpTo(navigation.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

private fun NavBackStackEntry.dateArgument(): LocalDate? =
    dateFromArgument(arguments?.read { getStringOrNull(DATE_ARGUMENT) })
