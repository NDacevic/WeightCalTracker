package dev.nebojsadacevic.weightcaltracker

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.nebojsadacevic.weightcaltracker.ui.AppRoot
import dev.nebojsadacevic.weightcaltracker.ui.LogViewModel
import dev.nebojsadacevic.weightcaltracker.ui.editor.EditorViewModel
import dev.nebojsadacevic.weightcaltracker.ui.goal.GoalViewModel
import dev.nebojsadacevic.weightcaltracker.ui.settings.DataViewModel
import dev.nebojsadacevic.weightcaltracker.ui.stats.StatsViewModel
import dev.nebojsadacevic.weightcaltracker.ui.theme.WeightCalTrackerTheme

class MainActivity : ComponentActivity() {
    private val logViewModel: LogViewModel by viewModels { factory }
    private val editorViewModel: EditorViewModel by viewModels { factory }
    private val dataViewModel: DataViewModel by viewModels { factory }
    private val statsViewModel: StatsViewModel by viewModels { factory }
    private val goalViewModel: GoalViewModel by viewModels { factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handleShortcut(intent)
        setContent {
            WeightCalTrackerTheme {
                AppRoot(
                    logViewModel, editorViewModel, dataViewModel, statsViewModel, goalViewModel,
                    (application as WeightCalApplication).undoMessages,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShortcut(intent)
    }

    /** Opens the editor asked for by an app icon shortcut (res/xml/shortcuts.xml). */
    private fun handleShortcut(intent: Intent) {
        when (intent.action) {
            ACTION_ADD_WEIGHT -> editorViewModel.addWeight()
            ACTION_ADD_CALORIES -> editorViewModel.addCalories()
        }
    }

    private companion object {
        const val ACTION_ADD_WEIGHT = "dev.nebojsadacevic.weightcaltracker.ADD_WEIGHT"
        const val ACTION_ADD_CALORIES = "dev.nebojsadacevic.weightcaltracker.ADD_CALORIES"

        val factory = viewModelFactory {
            initializer { with(app()) { LogViewModel(logStore, today) } }
            initializer { with(app()) { EditorViewModel(repository, logStore, today, undoMessages) } }
            initializer { with(app()) { DataViewModel(repository, undoMessages) } }
            initializer { GoalViewModel(app().goals) }
            initializer { StatsViewModel(app().settings) }
        }

        fun CreationExtras.app() = this[APPLICATION_KEY] as WeightCalApplication
    }
}
