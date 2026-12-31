package com.example.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.preferences.ReaderTheme
import com.example.services.tts.SpeechSettingsRepository
import com.example.viewmodel.ProfileUiState

@Composable
fun SettingsScreen(
    uiState: ProfileUiState,
    onBack: () -> Unit,
    onSetAppDarkTheme: (Boolean) -> Unit,
    onSetReaderTheme: (ReaderTheme) -> Unit,
    onSetFontSize: (Float) -> Unit,
    onSetLineSpacing: (Float) -> Unit,
    onSetDailyReadingGoal: (Int) -> Unit,
    onSetDailyVocabGoal: (Int) -> Unit,
    onSetTtsSpeed: (Float) -> Unit,
    onSetContinuousReading: (Boolean) -> Unit,
    onSetSentenceHighlighting: (Boolean) -> Unit,
    onOpenVoiceSetup: () -> Unit,
    onDownloadTranslationModels: () -> Unit,
    onDeleteTranslationModels: () -> Unit,
    onExportVocabulary: (android.content.Context) -> Unit,
    onExportStatistics: (android.content.Context) -> Unit,
    onResetAllData: () -> Unit,
    onClearMessage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showResetConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.statusMessage) {
        uiState.statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            onClearMessage()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Row(
                modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text("Settings", style = MaterialTheme.typography.headlineMedium)
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Appearance & Reader
                item {
                    SettingsSectionCard("Reading & Appearance") {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Dark Studio Mode", style = MaterialTheme.typography.bodyLarge)
                            Switch(checked = uiState.preferences.appDarkTheme, onCheckedChange = onSetAppDarkTheme)
                        }
                        Text("Default Reader Theme", style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ReaderTheme.entries.forEach { t ->
                                FilterChip(
                                    selected = uiState.preferences.readerTheme == t,
                                    onClick = { onSetReaderTheme(t) },
                                    label = { Text(t.label) },
                                )
                            }
                        }
                        Column {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Font Size", style = MaterialTheme.typography.bodyMedium)
                                Text("${uiState.preferences.fontSizeSp.toInt()} sp", style = MaterialTheme.typography.labelLarge)
                            }
                            Slider(value = uiState.preferences.fontSizeSp, onValueChange = onSetFontSize, valueRange = 14f..28f)
                        }
                        Column {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Line Spacing", style = MaterialTheme.typography.bodyMedium)
                                Text(String.format("%.2fx", uiState.preferences.lineSpacingMultiplier), style = MaterialTheme.typography.labelLarge)
                            }
                            Slider(value = uiState.preferences.lineSpacingMultiplier, onValueChange = onSetLineSpacing, valueRange = 1.25f..2.2f)
                        }
                    }
                }

                // Goals
                item {
                    SettingsSectionCard("Daily Goals") {
                        Column {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Daily Reading Goal", style = MaterialTheme.typography.bodyMedium)
                                Text("${uiState.preferences.dailyReadingGoalMinutes} min", style = MaterialTheme.typography.labelLarge)
                            }
                            Slider(
                                value = uiState.preferences.dailyReadingGoalMinutes.toFloat(),
                                onValueChange = { onSetDailyReadingGoal(it.toInt()) },
                                valueRange = 5f..120f,
                            )
                        }
                        Column {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Daily Vocabulary Goal", style = MaterialTheme.typography.bodyMedium)
                                Text("${uiState.preferences.dailyVocabularyGoal} words", style = MaterialTheme.typography.labelLarge)
                            }
                            Slider(
                                value = uiState.preferences.dailyVocabularyGoal.toFloat(),
                                onValueChange = { onSetDailyVocabGoal(it.toInt()) },
                                valueRange = 3f..50f,
                            )
                        }
                    }
                }

                // Speech
                item {
                    SettingsSectionCard("Narration (NeuTTS Mini 1)") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(SpeechSettingsRepository.SUPPORTED_SPEEDS) { spd ->
                                FilterChip(
                                    selected = kotlin.math.abs(uiState.preferences.ttsSpeed - spd) < 0.05f,
                                    onClick = { onSetTtsSpeed(spd) },
                                    label = { Text("${spd}x") },
                                )
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Continuous Reading", style = MaterialTheme.typography.bodyLarge)
                            Switch(checked = uiState.preferences.continuousReading, onCheckedChange = onSetContinuousReading)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Sentence Highlighting", style = MaterialTheme.typography.bodyLarge)
                            Switch(checked = uiState.preferences.sentenceHighlighting, onCheckedChange = onSetSentenceHighlighting)
                        }
                        OutlinedButton(onClick = onOpenVoiceSetup, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                            Text("Manage NeuTTS Voice & Storage")
                        }
                    }
                }

                // Translation Models
                item {
                    SettingsSectionCard("Offline Translation (ML Kit)") {
                        Text(
                            if (uiState.translationStatus.isReady) "German & English models installed (ready offline)."
                            else "Translation models are not installed yet.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = onDownloadTranslationModels,
                                enabled = !uiState.translationStatus.isDownloading,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(if (uiState.translationStatus.isReady) "Verify Models" else "Download DE → EN")
                            }
                            if (uiState.translationStatus.isReady) {
                                OutlinedButton(onClick = onDeleteTranslationModels, shape = RoundedCornerShape(12.dp)) {
                                    Text("Delete")
                                }
                            }
                        }
                    }
                }

                // Exports & Destructive Reset
                item {
                    SettingsSectionCard("Data & Exports") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { onExportVocabulary(context) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).testTag("export_vocab_button"),
                            ) {
                                Text("Export Vocab CSV")
                            }
                            OutlinedButton(
                                onClick = { onExportStatistics(context) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).testTag("export_stats_button"),
                            ) {
                                Text("Export Stats JSON")
                            }
                        }
                        Button(
                            onClick = { showResetConfirm = true },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("reset_data_button"),
                        ) {
                            Text("Reset Learning Data")
                        }
                    }
                }

                item {
                    Text(
                        text = "Lesezeit v${BuildConfig.VERSION_NAME} · Offline-first German Reading Studio",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset all local learning data?") },
            text = { Text("This clears imported book records, bookmarks, vocabulary, flashcards, reading history, and achievements from this device.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onResetAllData()
                        showResetConfirm = false
                    },
                    modifier = Modifier.testTag("confirm_reset_data_button"),
                ) {
                    Text("Reset", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}
