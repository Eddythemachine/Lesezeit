package com.example.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.services.tts.ModelInstallState
import com.example.services.tts.TTSModelManager
import com.example.services.tts.TTSModelStatus

@Composable
fun VoiceSetupScreen(
    modelStatus: TTSModelStatus,
    statusMessage: String?,
    onBack: () -> Unit,
    onDownloadModels: (String?) -> Unit,
    onCancelDownload: () -> Unit,
    onImportLocalFile: (Uri, String) -> Unit,
    onTestVoice: () -> Unit,
    onDeleteModels: () -> Unit,
    onClearMessage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var hfToken by remember { mutableStateOf("") }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var pendingImportName by remember { mutableStateOf(TTSModelManager.BACKBONE_FILE) }

    val modelPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) onImportLocalFile(uri, pendingImportName)
    }

    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            onClearMessage()
        }
    }

    val report = modelStatus.deviceReport
    val availMb = (report?.availableStorageBytes ?: 0L) / (1024L * 1024L)
    val ramMb = (report?.totalRamBytes ?: 0L) / (1024L * 1024L)
    val installedMb = modelStatus.installedSizeBytes / (1024L * 1024L)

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
                Text("German Neural Voice", style = MaterialTheme.typography.headlineMedium)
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
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Header card
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("NeuTTS Mini 1", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary)
                            Text("by Neuphonic · Local Offline Q8_0 GGUF (~79 MB required)", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Runs entirely on your device CPU without cloud TTS servers or paid APIs.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Device Capability Check
                if (report != null) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Device Diagnostics", style = MaterialTheme.typography.titleMedium)
                                Text("ABI: ${report.supportedAbi} (${if (report.isArm64) "64-bit ARM supported" else "non-arm64"})", style = MaterialTheme.typography.bodySmall)
                                Text("Memory: $ramMb MB RAM · ${report.cpuCores} CPU cores", style = MaterialTheme.typography.bodySmall)
                                Text("Available storage: $availMb MB free · Installed models: $installedMb MB", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    "Native libneutts.so runtime: ${if (report.hasLibNeuTTS) "Linked" else "Not yet bundled"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (report.hasLibNeuTTS) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(report.recommendation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                // Model File Checklist
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Model Files", style = MaterialTheme.typography.titleMedium)
                            ModelStatusRow("Backbone (neutts-backbone-q8_0.gguf)", "~54.1 MB · required", modelStatus.backboneInstalled)
                            ModelStatusRow("Decoder (neutts-decoder-q8_0.gguf)", "~24.5 MB · required", modelStatus.decoderInstalled)
                            ModelStatusRow("Voice Encoder (optional cloning)", "~49.2 MB · optional", modelStatus.voiceEncoderInstalled)
                        }
                    }
                }

                // Download / Progress / Error State
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            when (val st = modelStatus.installState) {
                                is ModelInstallState.Downloading -> {
                                    Text("Downloading ${st.fileName}…", style = MaterialTheme.typography.titleSmall)
                                    LinearProgressIndicator(
                                        progress = { st.progress },
                                        modifier = Modifier.fillMaxWidth().height(8.dp),
                                        strokeCap = StrokeCap.Round,
                                    )
                                    Text(
                                        "${st.downloadedBytes / (1024 * 1024)} MB / ${st.totalBytes / (1024 * 1024)} MB (${(st.progress * 100).toInt()}%)",
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                    OutlinedButton(onClick = onCancelDownload, shape = RoundedCornerShape(12.dp)) {
                                        Text("Pause Download")
                                    }
                                }
                                ModelInstallState.Verifying -> {
                                    Text("Verifying GGUF headers…", style = MaterialTheme.typography.titleSmall)
                                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                }
                                is ModelInstallState.Error -> {
                                    Text(st.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                                }
                                else -> Unit
                            }

                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                                    Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onTertiaryContainer)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        "neuphonic/neutts-mini-1 is a gated repository under NeuTTS Open License 1.1. No private tokens are embedded in this app. Provide your own Hugging Face read token below or import locally downloaded .gguf files.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = hfToken,
                                onValueChange = { hfToken = it },
                                label = { Text("Personal HF Read Token (optional, not saved)") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth(),
                            )

                            Button(
                                onClick = { onDownloadModels(hfToken.ifBlank { null }) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().testTag("download_neutts_button"),
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Download Q8_0 Models (~79 MB)")
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = {
                                        pendingImportName = TTSModelManager.BACKBONE_FILE
                                        modelPicker.launch(arrayOf("*/*"))
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Import Backbone", style = MaterialTheme.typography.labelMedium)
                                }
                                OutlinedButton(
                                    onClick = {
                                        pendingImportName = TTSModelManager.DECODER_FILE
                                        modelPicker.launch(arrayOf("*/*"))
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Import Decoder", style = MaterialTheme.typography.labelMedium)
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = onTestVoice,
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).testTag("test_voice_button"),
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Test Voice")
                                }
                                if (modelStatus.installedSizeBytes > 0L) {
                                    OutlinedButton(
                                        onClick = { showDeleteConfirm = true },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.testTag("delete_neutts_button"),
                                    ) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Delete", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete NeuTTS models?") },
            text = { Text("This removes all downloaded GGUF files from app storage (${installedMb} MB).") },
            confirmButton = {
                TextButton(onClick = { onDeleteModels(); showDeleteConfirm = false }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun ModelStatusRow(name: String, sizeLabel: String, installed: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(sizeLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = if (installed) "Installed" else "Not installed",
            tint = if (installed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        )
    }
}
