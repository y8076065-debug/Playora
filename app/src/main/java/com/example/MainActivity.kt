package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.ui.PlayoraApp
import com.example.ui.PlayoraViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: PlayoraViewModel by viewModels()
    private var initialTabState by mutableStateOf<String?>(null)
    private var initialGameIdState by mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        consumeIntentExtras(intent)
        setContent {
            PlayoraApp(
                viewModel = viewModel,
                initialTabRoute = initialTabState,
                initialGameId = initialGameIdState
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeIntentExtras(intent)
    }

    private fun consumeIntentExtras(intent: Intent?) {
        initialTabState = intent?.getStringExtra(EXTRA_START_TAB)
        val rawGameId = intent?.getLongExtra(EXTRA_GAME_ID, -1L) ?: -1L
        initialGameIdState = rawGameId.takeIf { it > 0L }
    }

    companion object {
        const val EXTRA_START_TAB = "playora_start_tab"
        const val EXTRA_GAME_ID = "playora_game_id"
    }
}
