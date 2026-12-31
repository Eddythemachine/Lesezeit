package com.example.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.components.ActivityBarChart
import com.example.ui.components.BookCoverArt
import com.example.ui.components.EmptyStudioCard
import com.example.ui.components.GoalRingIndicator
import com.example.ui.components.PressScaleCard
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioSectionHeader
import com.example.utils.GermanTextUtils
import com.example.viewmodel.HomeUiState

@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onResumeBook: (String) -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenVocabulary: () -> Unit,
    onStartFlashcards: () -> Unit,
    onOpenStatistics: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val goalSeconds = (uiState.dailyGoalMinutes * 60).coerceAtLeast(60)
    val goalProgress = (uiState.todayReadingSeconds.toFloat() / goalSeconds).coerceIn(0f, 1f)
    val heroPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_home_studio_hero_1798706046534) else null

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Hero Studio Header Card
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shadowElevation = 2.dp,
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 7.5f),
                        ) {
                            AsyncImage(
                                model = R.drawable.img_home_studio_hero_1798706046534,
                                contentDescription = "Cozy German reading studio corner",
                                placeholder = heroPainter,
                                error = heroPainter,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                Color.Black.copy(alpha = 0.08f),
                                                Color.Black.copy(alpha = 0.62f),
                                            )
                                        )
                                    )
                            )
                            StatusPill(
                                label = "Level ${uiState.germanLevel.code} · ${uiState.germanLevel.label}",
                                containerColor = Color.White.copy(alpha = 0.92f),
                                contentColor = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(14.dp),
                            )
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(16.dp),
                            ) {
                                Text(
                                    text = uiState.greeting,
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = Color.White,
                                )
                                Text(
                                    text = uiState.motivationalMessage,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.90f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        // Daily Goal Ring + Live KPI Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            GoalRingIndicator(
                                progress = goalProgress,
                                centerLabel = "${(goalProgress * 100).toInt()}%",
                                subtitleLabel = "${uiState.dailyGoalMinutes}m goal",
                                size = 84.dp,
                                progressColor = MaterialTheme.colorScheme.primary,
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "Daily Reading Goal",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    HomeMiniStat(
                                        icon = Icons.Rounded.Timer,
                                        value = GermanTextUtils.formatDuration(uiState.todayReadingSeconds),
                                        label = "Today",
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                    HomeMiniStat(
                                        icon = Icons.Rounded.AutoStories,
                                        value = "${uiState.todayWordsRead}",
                                        label = "Words",
                                        tint = MaterialTheme.colorScheme.secondary,
                                    )
                                    HomeMiniStat(
                                        icon = Icons.Rounded.LocalFireDepartment,
                                        value = "${uiState.currentStreakDays}d",
                                        label = "Streak",
                                        tint = MaterialTheme.colorScheme.tertiary,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Continue Reading Card
            item {
                val book = uiState.continueBook
                if (book != null) {
                    StudioSectionHeader(title = "Continue Reading")
                    Spacer(Modifier.height(8.dp))
                    PressScaleCard(
                        onClick = { onResumeBook(book.id) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("continue_reading_card"),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BookCoverArt(
                                book = book,
                                modifier = Modifier.width(82.dp),
                            )
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = book.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "Chapter ${book.currentChapter + 1} of ${book.totalChapters.coerceAtLeast(1)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(10.dp))
                                LinearProgressIndicator(
                                    progress = { (book.progressPercentage / 100f).coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.outlineVariant,
                                    strokeCap = StrokeCap.Round,
                                )
                                Spacer(Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "${book.progressPercentage.toInt()}% complete",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Button(
                                        onClick = { onResumeBook(book.id) },
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                        ),
                                        modifier = Modifier.testTag("resume_reading_button"),
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Resume", style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    EmptyStudioCard(
                        title = "Begin your reading shelf",
                        body = "Import a German EPUB, TXT, HTML, or PDF book — or add a short public-domain classic in your Library to start reading right away.",
                        icon = Icons.Rounded.MenuBook,
                        action = {
                            Button(
                                onClick = onOpenLibrary,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.testTag("home_import_book_button"),
                            ) {
                                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Go to Library")
                            }
                        },
                    )
                }
            }

            // Vocabulary Review Card
            item {
                PressScaleCard(
                    onClick = if (uiState.dueVocabularyCount > 0) onStartFlashcards else onOpenVocabulary,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vocab_review_card"),
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.secondary),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Style,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondary,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Vocabulary Review",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = when {
                                    uiState.dueVocabularyCount > 0 -> "${uiState.dueVocabularyCount} words due today · ${uiState.totalVocabularyCount} saved"
                                    uiState.totalVocabularyCount > 0 -> "All caught up · ${uiState.totalVocabularyCount} words saved"
                                    else -> "Tap unfamiliar words while reading to build flashcards"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        StatusPill(
                            label = if (uiState.dueVocabularyCount > 0) "Review" else "Open",
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            contentColor = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
            }

            // Weekly Reading Activity Chart
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        StudioSectionHeader(
                            title = "Weekly Activity",
                            actionLabel = "Full Stats",
                            onAction = onOpenStatistics,
                        )
                        Spacer(Modifier.height(10.dp))
                        ActivityBarChart(points = uiState.weeklyActivity)
                    }
                }
            }

            // Recently Imported Shelf
            if (uiState.recentBooks.isNotEmpty()) {
                item {
                    StudioSectionHeader(
                        title = "Recently Imported",
                        actionLabel = "View All",
                        onAction = onOpenLibrary,
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(uiState.recentBooks, key = { it.id }) { book ->
                            Column(
                                modifier = Modifier
                                    .width(116.dp)
                                    .testTag("recent_book_${book.id}"),
                            ) {
                                PressScaleCard(
                                    onClick = { onResumeBook(book.id) },
                                    border = null,
                                    shape = RoundedCornerShape(14.dp),
                                ) {
                                    BookCoverArt(book = book, cornerRadius = 14.dp)
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = book.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${book.progressPercentage.toInt()}% read",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun HomeMiniStat(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: String,
    label: String,
    tint: Color,
) {
    Column(horizontalAlignment = Alignment.Start) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
