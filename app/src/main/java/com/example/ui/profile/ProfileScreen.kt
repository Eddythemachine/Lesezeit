package com.example.ui.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.entities.AchievementEntity
import com.example.data.preferences.GermanLevel
import com.example.services.sync.GoogleAuthHelper
import com.example.ui.components.PressScaleCard
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioSectionHeader
import com.example.utils.GermanTextUtils
import com.example.viewmodel.ProfileUiState
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(
    uiState: ProfileUiState,
    currentUser: FirebaseUser?,
    onSetGermanLevel: (GermanLevel) -> Unit,
    onOpenStatistics: () -> Unit,
    onOpenVoiceSetup: () -> Unit,
    onOpenSettings: () -> Unit,
    onSyncNow: () -> Unit,
    onDownloadTranslationModels: () -> Unit,
    onClearMessage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    var isSigningIn by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.statusMessage) {
        uiState.statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            onClearMessage()
        }
    }

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    Text(
                        text = "Profile",
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }

                // Optional Google Sign-In & Cloud Sync Card
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (currentUser != null) MaterialTheme.colorScheme.primaryContainer
                                            else MaterialTheme.colorScheme.surfaceContainer
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = if (currentUser != null) Icons.Rounded.CloudDone else Icons.Rounded.CloudQueue,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = currentUser?.displayName ?: currentUser?.email ?: "Offline Reader",
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Text(
                                        text = if (currentUser != null) {
                                            val last = uiState.preferences.lastSyncAtMillis
                                            if (last > 0L) "Last synced ${GermanTextUtils.formatDateIso(last)}" else "Signed in · ready to sync"
                                        } else {
                                            "Optional Google sync keeps progress & vocabulary backed up. Book files stay local."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            if (currentUser == null) {
                                Button(
                                    onClick = {
                                        isSigningIn = true
                                        GoogleAuthHelper.signInWithGoogle(
                                            context = context,
                                            credentialManager = credentialManager,
                                            scope = scope,
                                            onAuthSuccess = {
                                                isSigningIn = false
                                                onSyncNow()
                                            },
                                            onAuthCancelled = { isSigningIn = false },
                                            onAuthError = { errorMsg ->
                                                isSigningIn = false
                                                scope.launch { snackbarHostState.showSnackbar(errorMsg) }
                                            },
                                        )
                                    },
                                    enabled = !isSigningIn,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("google_sign_in_button"),
                                ) {
                                    if (isSigningIn) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            strokeWidth = 2.dp,
                                        )
                                        Spacer(Modifier.width(8.dp))
                                    }
                                    Text("Sign in with Google")
                                }
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    Button(
                                        onClick = onSyncNow,
                                        enabled = !uiState.isSyncing,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f).testTag("sync_now_button"),
                                    ) {
                                        if (uiState.isSyncing) {
                                            CircularProgressIndicator(Modifier.size(16.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                                        } else {
                                            Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                        }
                                        Spacer(Modifier.width(6.dp))
                                        Text("Sync Now")
                                    }
                                    OutlinedButton(
                                        onClick = { GoogleAuthHelper.signOut(credentialManager, scope) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.testTag("sign_out_button"),
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Sign out")
                                    }
                                }
                            }
                        }
                    }
                }

                // German Level Picker
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("German Level", style = MaterialTheme.typography.titleMedium)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(GermanLevel.entries) { level ->
                                    FilterChip(
                                        selected = uiState.preferences.germanLevel == level,
                                        onClick = { onSetGermanLevel(level) },
                                        label = { Text(level.code) },
                                    )
                                }
                            }
                        }
                    }
                }

                // Feature Navigation Rows
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ProfileNavRow(
                            icon = Icons.Rounded.BarChart,
                            title = "Reading Statistics",
                            subtitle = "${GermanTextUtils.formatDuration(uiState.stats.totalReadingSeconds)} read · ${uiState.stats.totalWordsRead} words · ${uiState.stats.currentStreakDays}d streak",
                            onClick = onOpenStatistics,
                            testTag = "profile_statistics_row",
                        )
                        ProfileNavRow(
                            icon = Icons.Rounded.RecordVoiceOver,
                            title = "German Neural Voice (NeuTTS Mini 1)",
                            subtitle = when {
                                uiState.ttsModelStatus.backboneInstalled && uiState.ttsModelStatus.decoderInstalled && uiState.ttsModelStatus.deviceReport?.hasLibNeuTTS == true -> "Ready offline"
                                uiState.ttsModelStatus.backboneInstalled && uiState.ttsModelStatus.decoderInstalled -> "Models installed · native runtime pending"
                                else -> "Offline voice setup · ~80 MB GGUF"
                            },
                            onClick = onOpenVoiceSetup,
                            testTag = "profile_voice_setup_row",
                        )
                        ProfileNavRow(
                            icon = Icons.Rounded.Translate,
                            title = "Offline Translation Models (DE → EN)",
                            subtitle = if (uiState.translationStatus.isReady) "Installed · ready offline" else "Tap to download ML Kit models",
                            onClick = onDownloadTranslationModels,
                            testTag = "profile_translation_row",
                        )
                        ProfileNavRow(
                            icon = Icons.Rounded.Settings,
                            title = "Settings & Exports",
                            subtitle = "Reading defaults, goals, CSV/JSON export & storage",
                            onClick = onOpenSettings,
                            testTag = "profile_settings_row",
                        )
                    }
                }

                // Achievements Section
                item {
                    StudioSectionHeader(
                        title = "Milestones (${uiState.achievements.count { it.unlockedAt > 0L }}/${uiState.achievements.size})",
                    )
                }
                items(uiState.achievements, key = { it.id }) { ach ->
                    AchievementBadgeRow(ach)
                }

                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun ProfileNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
) {
    PressScaleCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun AchievementBadgeRow(achievement: AchievementEntity) {
    val unlocked = achievement.unlockedAt > 0L
    val progress = (achievement.currentValue.toFloat() / achievement.targetValue.coerceAtLeast(1)).coerceIn(0f, 1f)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (unlocked) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, if (unlocked) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (unlocked) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.EmojiEvents,
                    contentDescription = null,
                    tint = if (unlocked) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(achievement.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    if (unlocked) {
                        StatusPill(
                            label = "Unlocked",
                            containerColor = MaterialTheme.colorScheme.tertiary,
                            contentColor = MaterialTheme.colorScheme.onTertiary,
                        )
                    } else {
                        Text(
                            "${(progress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(achievement.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!unlocked) {
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(3.dp)),
                        strokeCap = StrokeCap.Round,
                    )
                }
            }
        }
    }
}
