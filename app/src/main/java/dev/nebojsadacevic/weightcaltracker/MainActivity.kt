package dev.nebojsadacevic.weightcaltracker

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import kotlinx.coroutines.launch
import dev.nebojsadacevic.weightcaltracker.ui.AppRoot
import dev.nebojsadacevic.weightcaltracker.ui.AppViewModels
import dev.nebojsadacevic.weightcaltracker.ui.editor.EditorViewModel
import dev.nebojsadacevic.weightcaltracker.ui.theme.WeightCalTrackerTheme

class MainActivity : ComponentActivity() {
    /** The editor covers every screen and app shortcuts open it, so it belongs to the activity. */
    private val editorViewModel: EditorViewModel by viewModels { AppViewModels }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The app is dark only, so the system bars keep light icons whatever the phone's setting.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        if (savedInstanceState == null) handleShortcut(intent)
        val app = application as WeightCalApplication
        setContent {
            WeightCalTrackerTheme {
                AppRoot(editorViewModel, app.today, app.logStore, app.appMessages)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // A daily backup missed while the phone was off is made now (PLAN 7.3).
        val app = application as WeightCalApplication
        app.scope.launch { app.autoBackup.catchUp() }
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
    }
}
