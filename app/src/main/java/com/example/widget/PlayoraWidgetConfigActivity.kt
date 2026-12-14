package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.PlayoraApplication
import com.example.data.local.GameEntity
import com.example.data.local.WidgetConfigurationEntity
import com.example.data.prefs.UserPreferences
import com.example.ui.components.PlayoraGlassCard
import com.example.ui.theme.LocalPlayoraExtended
import com.example.ui.theme.PlayoraTheme
import kotlinx.coroutines.launch

class PlayoraWidgetConfigActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setResult(RESULT_CANCELED)

        val appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val app = applicationContext as PlayoraApplication

        setContent {
            val prefs by app.preferencesRepository.preferencesFlow.collectAsStateWithLifecycle(
                initialValue = UserPreferences()
            )
            val games by app.repository.gamesFlow.collectAsStateWithLifecycle(initialValue = emptyList())
            val scope = rememberCoroutineScope()
            var selectedGameId by remember { mutableStateOf<Long?>(null) }
            var showSecondaryStat by remember { mutableStateOf(true) }

            LaunchedEffect(appWidgetId) {
                app.repository.getWidgetConfig(appWidgetId)?.let { existing ->
                    selectedGameId = existing.selectedGameId
                    showSecondaryStat = existing.showSecondaryStat
                }
            }

            PlayoraTheme(
                themeVariant = prefs.themeVariant,
                accentPalette = prefs.accentPalette,
                reducedMotion = prefs.reducedMotion,
                opaqueGlassFallback = prefs.opaqueGlassFallback
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    WidgetConfigScreen(
                        games = games.filter { !it.isArchived },
                        selectedGameId = selectedGameId,
                        showSecondaryStat = showSecondaryStat,
                        onSelectGameId = { selectedGameId = it },
                        onToggleSecondaryStat = { showSecondaryStat = it },
                        onCancel = { finish() },
                        onSave = {
                            scope.launch {
                                app.repository.upsertWidgetConfig(
                                    WidgetConfigurationEntity(
                                        appWidgetId = appWidgetId,
                                        widgetType = "FAVOURITE_GAME",
                                        selectedGameId = selectedGameId,
                                        showSecondaryStat = showSecondaryStat
                                    )
                                )
                                PlayoraFavouriteGameWidgetProvider.updateWidget(
                                    context = this@PlayoraWidgetConfigActivity,
                                    appWidgetId = appWidgetId
                                )
                                val resultValue = Intent().putExtra(
                                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                                    appWidgetId
                                )
                                setResult(RESULT_OK, resultValue)
                                finish()
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun WidgetConfigScreen(
    games: List<GameEntity>,
    selectedGameId: Long?,
    showSecondaryStat: Boolean,
    onSelectGameId: (Long?) -> Unit,
    onToggleSecondaryStat: (Boolean) -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit
) {
    val ext = LocalPlayoraExtended.current
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "Configure Game Spotlight Widget",
                    style = MaterialTheme.typography.headlineSmall
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Choose a specific game to feature on your home screen, or use automatic favourite selection. Journal entries are never shown on widgets.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.secondaryText
                )
            }

            item {
                PlayoraGlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Show status & completion", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Displays collection status, % complete, and session count.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.secondaryText
                            )
                        }
                        Switch(
                            checked = showSecondaryStat,
                            onCheckedChange = onToggleSecondaryStat
                        )
                    }
                }
            }

            item {
                PlayoraGlassCard(
                    onClick = { onSelectGameId(null) }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (selectedGameId == null) {
                                Icons.Rounded.CheckCircle
                            } else {
                                Icons.Rounded.RadioButtonUnchecked
                            },
                            contentDescription = null,
                            tint = if (selectedGameId == null) MaterialTheme.colorScheme.primary else ext.secondaryText
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Auto (Favourite / Top Game)", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Automatically updates to match your favourite or most-played game.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.secondaryText
                            )
                        }
                    }
                }
            }

            items(games, key = { it.id }) { game ->
                val isSelected = selectedGameId == game.id
                PlayoraGlassCard(
                    onClick = { onSelectGameId(game.id) }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (isSelected) {
                                Icons.Rounded.CheckCircle
                            } else {
                                Icons.Rounded.RadioButtonUnchecked
                            },
                            contentDescription = null,
                            tint = if (isSelected) MaterialTheme.colorScheme.primary else ext.secondaryText
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(game.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${game.platform} · ${game.category}",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.secondaryText
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = onSave,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("save_widget_config_button")
                    ) {
                        Text("Save Widget")
                    }
                }
            }
        }
    }
}
