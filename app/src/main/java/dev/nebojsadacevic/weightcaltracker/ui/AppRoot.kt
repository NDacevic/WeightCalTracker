package dev.nebojsadacevic.weightcaltracker.ui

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
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.ui.editor.EditorScreen
import dev.nebojsadacevic.weightcaltracker.ui.editor.EditorViewModel
import dev.nebojsadacevic.weightcaltracker.ui.history.HistoryScreen
import dev.nebojsadacevic.weightcaltracker.ui.today.TodayScreen
import dev.nebojsadacevic.weightcaltracker.ui.today.WeighInsScreen
import kotlinx.coroutines.flow.collectLatest

private enum class Destination(val route: String, val title: String, val icon: Int) {
    TODAY("today", "Today", R.drawable.ic_today),
    HISTORY("history", "History", R.drawable.ic_history),
}

/** Today's list of weigh-ins, reached from Today. */
private const val WEIGH_INS_ROUTE = "weighins"

/** The main screens, with the editor shown on top of them. */
@Composable
fun AppRoot(logViewModel: LogViewModel, editorViewModel: EditorViewModel) {
    val editor by editorViewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    LifecycleResumeEffect(Unit) {
        logViewModel.refreshToday()
        onPauseOrDispose {}
    }

    LaunchedEffect(editorViewModel) {
        // A newer change replaces the message of the one before it.
        editorViewModel.messages.collectLatest { message ->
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
        MainScreens(logViewModel, editorViewModel, snackbar)
        editor?.let { EditorScreen(it, editorViewModel) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainScreens(
    logViewModel: LogViewModel,
    editorViewModel: EditorViewModel,
    snackbar: SnackbarHostState,
) {
    val state by logViewModel.state.collectAsStateWithLifecycle()
    val navigation = rememberNavController()
    val entry by navigation.currentBackStackEntryAsState()
    val current = Destination.entries.firstOrNull { it.route == entry?.destination?.route }
        ?: Destination.TODAY
    val showingWeighIns = entry?.destination?.route == WEIGH_INS_ROUTE
    var pickingMonth by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (showingWeighIns) "Today's weigh-ins" else current.title) },
                navigationIcon = {
                    if (showingWeighIns) {
                        IconButton(
                            onClick = {
                                navigation.popBackStack(Destination.TODAY.route, inclusive = false)
                            },
                        ) { Icon(painterResource(R.drawable.ic_arrow_back), "Back") }
                    }
                },
                actions = {
                    if (current == Destination.HISTORY && !state.days.isNullOrEmpty()) {
                        IconButton(onClick = { pickingMonth = true }) {
                            Icon(painterResource(R.drawable.ic_calendar), "Jump to month")
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (!showingWeighIns) NavigationBar {
                Destination.entries.forEach { destination ->
                    NavigationBarItem(
                        selected = destination == current,
                        onClick = {
                            navigation.navigate(destination.route) {
                                popUpTo(navigation.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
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
        ) {
            composable(Destination.TODAY.route) {
                TodayScreen(
                    state = state,
                    onAddWeight = { editorViewModel.addWeight() },
                    onShowWeighIns = {
                        navigation.navigate(WEIGH_INS_ROUTE) { launchSingleTop = true }
                    },
                    onEditCalories = { editorViewModel.editCalories() },
                )
            }
            composable(WEIGH_INS_ROUTE) {
                WeighInsScreen(
                    state = state,
                    onAdd = { editorViewModel.addWeight() },
                    onEdit = editorViewModel::editWeight,
                )
            }
            composable(Destination.HISTORY.route) {
                HistoryScreen(
                    state = state,
                    pickingMonth = pickingMonth,
                    onPickingMonthDone = { pickingMonth = false },
                    onAddWeight = { editorViewModel.addWeight(it) },
                    onEditWeight = editorViewModel::editWeight,
                    onEditCalories = { editorViewModel.editCalories(it) },
                )
            }
        }
    }
}
