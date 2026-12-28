package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.ai.configureAppCheck
import com.example.ui.AssistantViewModel
import com.example.ui.VelaApp
import com.example.ui.theme.VelaTheme
import com.example.voice.WakeWordForegroundService

class MainActivity : ComponentActivity() {

    private val viewModel: AssistantViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before UI or ViewModel usage
        configureAppCheck(this, intent)

        // STEP 2: Edge-to-edge light frosted system bars
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        handleWakeExtras(intent)

        setContent {
            VelaTheme {
                VelaApp(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWakeExtras(intent)
    }

    private fun handleWakeExtras(intent: Intent?) {
        val phrase = intent?.getStringExtra(WakeWordForegroundService.EXTRA_WAKE_PHRASE)
        val command = intent?.getStringExtra(WakeWordForegroundService.EXTRA_WAKE_COMMAND)
        if (!phrase.isNullOrBlank()) {
            viewModel.handleIncomingWakeIntent(phrase, command)
            intent.removeExtra(WakeWordForegroundService.EXTRA_WAKE_PHRASE)
            intent.removeExtra(WakeWordForegroundService.EXTRA_WAKE_COMMAND)
        }
    }
}
