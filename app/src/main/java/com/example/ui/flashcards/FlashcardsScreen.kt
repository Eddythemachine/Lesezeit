package com.example.ui.flashcards

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.services.statistics.ReviewRating
import com.example.services.statistics.SpacedRepetitionManager
import com.example.ui.components.EmptyStudioCard
import com.example.ui.theme.DisplaySerifFamily
import com.example.viewmodel.VocabularyUiState

@Composable
fun FlashcardsScreen(
    uiState: VocabularyUiState,
    onBack: () -> Unit,
    onFlipCard: () -> Unit,
    onRateCard: (ReviewRating) -> Unit,
    onPronounce: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentCard = uiState.flashcardQueue.getOrNull(uiState.currentCardIndex)
    val rotation by animateFloatAsState(
        targetValue = if (uiState.isCardFlipped) 180f else 0f,
        animationSpec = tween(durationMillis = 380),
        label = "flashcard_flip",
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("flashcards_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Flashcards", style = MaterialTheme.typography.headlineSmall)
                    if (uiState.flashcardQueue.isNotEmpty() && !uiState.sessionCompleted) {
                        Text(
                            "Card ${uiState.currentCardIndex + 1} of ${uiState.flashcardQueue.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 520.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                if (uiState.flashcardQueue.isEmpty() || uiState.sessionCompleted || currentCard == null) {
                    Spacer(Modifier.height(16.dp))
                    EmptyStudioCard(
                        title = if (uiState.sessionReviewedCount > 0) "Session complete" else "Nothing due right now",
                        body = if (uiState.sessionReviewedCount > 0) {
                            "You reviewed ${uiState.sessionReviewedCount} German cards. Words marked Again return sooner while Easy words rest longer."
                        } else {
                            "Save words from your books to practice them here with spaced repetition."
                        },
                        icon = Icons.Rounded.CheckCircle,
                        action = {
                            Button(onClick = onBack, shape = RoundedCornerShape(14.dp)) {
                                Text("Back to Vocabulary")
                            }
                        },
                    )
                    Spacer(Modifier.height(16.dp))
                } else {
                    LinearProgressIndicator(
                        progress = { ((uiState.currentCardIndex + 1).toFloat() / uiState.flashcardQueue.size.coerceAtLeast(1)).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        strokeCap = StrokeCap.Round,
                    )

                    // 3D Flip Card
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(28.dp),
                            color = if (rotation <= 90f) {
                                MaterialTheme.colorScheme.surfaceContainerLowest
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            },
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(340.dp)
                                .graphicsLayer {
                                    rotationY = rotation
                                    cameraDistance = 12f * density
                                }
                                .clickable(onClick = onFlipCard)
                                .testTag("flashcard_surface"),
                        ) {
                            if (rotation <= 90f) {
                                // Front: German word
                                Column(
                                    modifier = Modifier.fillMaxSize().padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Text(
                                        text = "GERMAN",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                    Spacer(Modifier.height(18.dp))
                                    Text(
                                        text = currentCard.germanWord,
                                        fontFamily = DisplaySerifFamily,
                                        style = MaterialTheme.typography.displayMedium,
                                        textAlign = TextAlign.Center,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Spacer(Modifier.height(20.dp))
                                    IconButton(onClick = { onPronounce(currentCard.germanWord) }) {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.VolumeUp,
                                            contentDescription = "Pronounce German word",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(28.dp),
                                        )
                                    }
                                    Spacer(Modifier.height(18.dp))
                                    Text(
                                        text = "Tap card to reveal meaning",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            } else {
                                // Back: English meaning + example (counter-rotated)
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer { rotationY = 180f }
                                        .padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Text(
                                        text = "ENGLISH",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Spacer(Modifier.height(12.dp))
                                    Text(
                                        text = currentCard.englishMeaning,
                                        style = MaterialTheme.typography.headlineLarge,
                                        textAlign = TextAlign.Center,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                    if (currentCard.exampleSentence.isNotBlank()) {
                                        Spacer(Modifier.height(18.dp))
                                        Text(
                                            text = "„${currentCard.exampleSentence}“",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontStyle = FontStyle.Italic,
                                            textAlign = TextAlign.Center,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (currentCard.personalNote.isNotBlank()) {
                                        Spacer(Modifier.height(10.dp))
                                        Text(
                                            text = currentCard.personalNote,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.secondary,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Rating Buttons (visible after flip) or Reveal CTA
                    if (!uiState.isCardFlipped) {
                        Button(
                            onClick = onFlipCard,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("reveal_answer_button"),
                        ) {
                            Text("Show Answer")
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ReviewRating.entries.forEach { rating ->
                                val bg = when (rating) {
                                    ReviewRating.AGAIN -> MaterialTheme.colorScheme.error
                                    ReviewRating.HARD -> MaterialTheme.colorScheme.secondary
                                    ReviewRating.GOOD -> MaterialTheme.colorScheme.primary
                                    ReviewRating.EASY -> MaterialTheme.colorScheme.tertiary
                                }
                                Button(
                                    onClick = { onRateCard(rating) },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = bg),
                                    contentPadding = PaddingValues(vertical = 10.dp, horizontal = 4.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("rate_${rating.name.lowercase()}_button"),
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(rating.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                        Text(
                                            SpacedRepetitionManager.previewIntervalLabel(currentCard, rating),
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}
