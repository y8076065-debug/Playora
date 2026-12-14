package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.prefs.ManualEntryDefaultMode
import com.example.data.prefs.WeekStartOption
import com.example.domain.time.TimeFormatter
import com.example.tracking.TrackingDiagnostics
import com.example.ui.PlayoraMainState
import com.example.ui.components.GlassDialog
import com.example.ui.components.GlassFilterChip
import com.example.ui.components.PlayoraGlassCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.TrackingStatusPill
import com.example.ui.theme.AccentPalette
import com.example.ui.theme.LocalPlayoraExtended
import com.example.ui.theme.ThemeVariant

@Composable
fun SettingsScreen(
    state: PlayoraMainState,
    diagnostics: TrackingDiagnostics,
    onOpenTrackingSheet: () -> Unit,
    onOpenScanApps: () -> Unit,
    onToggleTrackingPaused: () -> Unit,
    onSetWeekStart: (WeekStartOption) -> Unit,
    onSetThemeVariant: (ThemeVariant) -> Unit,
    onSetAccentPalette: (AccentPalette) -> Unit,
    onSetManualDefaultMode: (ManualEntryDefaultMode) -> Unit,
    onSetAchievementsEnabled: (Boolean) -> Unit,
    onSetHapticsEnabled: (Boolean) -> Unit,
    onSetReducedMotion: (Boolean) -> Unit,
    onSetOpaqueGlassFallback: (Boolean) -> Unit = {},
    onSetBackupReminderDays: (Int) -> Unit,
    onExportJson: (includeJournal: Boolean) -> Unit,
    onExportCsv: () -> Unit,
    onImportJson: () -> Unit,
    onResetAllData: () -> Unit,
    onOpenJournal: () -> Unit = {},
    onOpenGoals: () -> Unit = {},
    onOpenComparisonLab: () -> Unit = {},
    onOpenWrapped: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val ext = LocalPlayoraExtended.current
    val prefs = state.preferences
    var showResetDialog by remember { mutableStateOf(false) }
    var includeJournalInBackup by remember { mutableStateOf(true) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_screen_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "settings_header") {
            Text("Settings & Privacy", style = MaterialTheme.typography.headlineMedium)
        }

        // Companion Tools Directory
        item(key = "settings_tools") {
            PlayoraGlassCard(useSoftTint = true) {
                SectionHeader(title = "Companion tools", subtitle = "Private local features")
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = onOpenJournal, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Journal")
                    }
                    FilledTonalButton(onClick = onOpenGoals, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Flag, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Goals")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = onOpenComparisonLab, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.CompareArrows, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Compare Lab")
                    }
                    FilledTonalButton(onClick = onOpenWrapped, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Wrapped")
                    }
                }
            }
        }

        // Tracking Settings
        item(key = "settings_tracking") {
            PlayoraGlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeader(
                        title = "Automatic tracking",
                        subtitle = diagnostics.statusDetail,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    TrackingStatusPill(
                        status = diagnostics.engineStatus,
                        onClick = onOpenTrackingSheet
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Pause automatic tracking", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = prefs.trackingPaused, onCheckedChange = { onToggleTrackingPaused() })
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(onClick = onOpenTrackingSheet, modifier = Modifier.weight(1f)) {
                        Text("Permission & help")
                    }
                    OutlinedButton(onClick = onOpenScanApps, modifier = Modifier.weight(1f)) {
                        Text("Select games")
                    }
                }
            }
        }

        // Time & Manual Entry Preferences
        item(key = "settings_time_prefs") {
            PlayoraGlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Calendar & Manual Entry", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(10.dp))
                Text("Week starts on", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WeekStartOption.entries.forEach { opt ->
                        GlassFilterChip(
                            selected = prefs.weekStart == opt,
                            onClick = { onSetWeekStart(opt) },
                            label = opt.label
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Default manual entry mode", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ManualEntryDefaultMode.entries.forEach { mode ->
                        GlassFilterChip(
                            selected = prefs.manualDefaultMode == mode,
                            onClick = { onSetManualDefaultMode(mode) },
                            label = mode.label
                        )
                    }
                }
            }
        }

        // Theme, Glass & Accents
        item(key = "settings_appearance") {
            PlayoraGlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Appearance (Light Glass)", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(10.dp))
                Text("Theme surface", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThemeVariant.entries.forEach { variant ->
                        GlassFilterChip(
                            selected = prefs.themeVariant == variant,
                            onClick = { onSetThemeVariant(variant) },
                            label = variant.label
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Accent palette", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AccentPalette.entries.forEach { pal ->
                        GlassFilterChip(
                            selected = prefs.accentPalette == pal,
                            onClick = { onSetAccentPalette(pal) },
                            label = pal.label
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = ext.divider)
                SettingToggleRow(
                    title = "Opaque glass fallback",
                    subtitle = "Uses solid high-contrast surfaces instead of translucent glass layers.",
                    checked = prefs.opaqueGlassFallback,
                    onCheckedChange = onSetOpaqueGlassFallback,
                    switchTestTag = "opaque_glass_toggle"
                )
            }
        }

        // Interaction & Milestones
        item(key = "settings_experience") {
            PlayoraGlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Preferences", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(8.dp))
                SettingToggleRow(
                    title = "Personal milestones & achievements",
                    subtitle = "Informational progress milestones (no streaks or pressure).",
                    checked = prefs.achievementsEnabled,
                    onCheckedChange = onSetAchievementsEnabled
                )
                HorizontalDivider(color = ext.divider)
                SettingToggleRow(
                    title = "Haptic feedback",
                    subtitle = "Subtle tactile confirmation on key actions.",
                    checked = prefs.hapticsEnabled,
                    onCheckedChange = onSetHapticsEnabled
                )
                HorizontalDivider(color = ext.divider)
                SettingToggleRow(
                    title = "Reduced motion",
                    subtitle = "Minimize transitions across screens and charts.",
                    checked = prefs.reducedMotion,
                    onCheckedChange = onSetReducedMotion
                )
            }
        }

        // Home-Screen Widgets Info
        item(key = "settings_widgets") {
            PlayoraGlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Widgets, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Home-Screen Widgets (6 available)", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Long-press your Android home screen and add any Playora widget:\n" +
                        "• Lifetime Playtime — total library hours & active games\n" +
                        "• Today Summary — today + lifetime stats\n" +
                        "• This Week Summary — weekly total + top game\n" +
                        "• Favourite / Pinned Game — lets you pick a specific game to feature\n" +
                        "• Multi-Stat Glass Card — today, week, month, lifetime & top game\n" +
                        "• Recently Played Game — last played title (journal text stays private)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Offline Backup & Export
        item(key = "settings_backup") {
            PlayoraGlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Backup, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Offline Backup & Export", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(6.dp))
                val lastBackupLabel = if (prefs.lastBackupEpochMillis > 0L) {
                    "Last backup: ${TimeFormatter.formatFullDate(TimeFormatter.epochMillisToLocalDate(prefs.lastBackupEpochMillis))}"
                } else {
                    "No backup exported yet. Backups stay completely local."
                }
                Text(lastBackupLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))

                SettingToggleRow(
                    title = "Include journal entries in JSON backup",
                    subtitle = "Uncheck if you want to share playtime stats without private reflections.",
                    checked = includeJournalInBackup,
                    onCheckedChange = { includeJournalInBackup = it }
                )

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onExportJson(includeJournalInBackup) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_json_button")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("JSON v2")
                    }
                    OutlinedButton(
                        onClick = onExportCsv,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_csv_button")
                    ) {
                        Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("CSV")
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onImportJson,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("import_json_button")
                ) {
                    Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Import / Restore JSON Backup (v1 & v2)")
                }

                Spacer(Modifier.height(10.dp))
                Text("Local backup reminder", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "Off", 7 to "7 days", 30 to "30 days").forEach { (days, lbl) ->
                        FilterChip(
                            selected = prefs.backupReminderDays == days,
                            onClick = { onSetBackupReminderDays(days) },
                            label = { Text(lbl) }
                        )
                    }
                }
            }
        }

        // Privacy & About
        item(key = "settings_privacy_about") {
            PlayoraGlassCard(useSoftTint = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Offline & Private by Design", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "• Zero internet permission, zero network calls, zero accounts, zero analytics or ads.\n" +
                        "• All games, sessions, collection metadata, journals, goals, and preferences live solely on your device.\n" +
                        "• Usage Access is optional and inspects only packages you explicitly enable.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Playora 2.0 (v${BuildConfig.VERSION_NAME}) · YOUR GAMES. YOUR TIME. YOUR HISTORY.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Danger Zone
        item(key = "settings_reset") {
            PlayoraGlassCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showResetDialog = true },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Reset all local data", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)
                            Text("Erase games, sessions, journals, goals, and settings.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    TextButton(onClick = { showResetDialog = true }) {
                        Text("Reset", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    if (showResetDialog) {
        GlassDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset all Playora data?") },
            text = {
                Text("This permanently erases all games, sessions, metadata, journals, goals, and settings on this device. We recommend exporting a JSON backup first.")
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = {
                        showResetDialog = false
                        onExportJson(true)
                    }) {
                        Text("Export first")
                    }
                    TextButton(onClick = {
                        showResetDialog = false
                        onResetAllData()
                    }) {
                        Text("Erase everything", color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchTestTag: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = if (switchTestTag != null) Modifier.testTag(switchTestTag) else Modifier
        )
    }
}
