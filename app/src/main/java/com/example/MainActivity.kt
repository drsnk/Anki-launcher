package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.NeuAnkiRepository
import com.example.data.SystemNotificationHub
import com.example.ui.LauncherRootShell
import com.example.ui.LauncherViewModel
import com.example.ui.theme.NeuAnkiTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        hideSystemNotificationStatusBar()
        SystemNotificationHub.refreshPermissionState(this)
        setContent {
            NeuAnkiTheme {
                AppContent()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        hideSystemNotificationStatusBar()
        SystemNotificationHub.refreshPermissionState(this)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemNotificationStatusBar()
        }
    }

    private fun hideSystemNotificationStatusBar() {
        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
        insetsController.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insetsController.hide(WindowInsetsCompat.Type.statusBars())
    }
}

@Composable
fun AppContent() {
    val launcherViewModel: LauncherViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                LauncherViewModel(
                    repository = NeuAnkiRepository(app)
                )
            }
        }
    )
    LauncherRootShell(viewModel = launcherViewModel)
}
