package com.example.services.sync

import android.content.Context
import com.example.R
import com.example.data.entities.AchievementEntity
import com.example.data.entities.BookEntity
import com.example.data.entities.BookmarkEntity
import com.example.data.entities.DailyActivityEntity
import com.example.data.entities.VocabularyWordEntity
import com.example.data.preferences.GermanLevel
import com.example.data.preferences.ReaderTheme
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesDataStore
import com.example.data.repositories.BookRepository
import com.example.data.repositories.ReadingRepository
import com.example.data.repositories.StatisticsRepository
import com.example.data.repositories.VocabularyRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await

data class SyncSummary(
    val uploadedCount: Int,
    val downloadedCount: Int,
    val syncedAtMillis: Long,
)

/**
 * Optional offline-first cloud synchronization between Room and Cloud Firestore.
 * Uses the named enterprise database from `R.string.firestore_database_id`.
 * Never uploads raw book files — only metadata, progress, bookmarks, vocabulary, stats, and preferences.
 */
class SyncRepository(
    private val db: FirebaseFirestore,
    private val bookRepository: BookRepository,
    private val vocabularyRepository: VocabularyRepository,
    private val readingRepository: ReadingRepository,
    private val statisticsRepository: StatisticsRepository,
    private val preferencesDataStore: UserPreferencesDataStore,
) {
    constructor(
        context: Context,
        bookRepository: BookRepository,
        vocabularyRepository: VocabularyRepository,
        readingRepository: ReadingRepository,
        statisticsRepository: StatisticsRepository,
        preferencesDataStore: UserPreferencesDataStore,
    ) : this(
        db = FirebaseFirestore.getInstance(context.applicationContext.getString(R.string.firestore_database_id)),
        bookRepository = bookRepository,
        vocabularyRepository = vocabularyRepository,
        readingRepository = readingRepository,
        statisticsRepository = statisticsRepository,
        preferencesDataStore = preferencesDataStore,
    )

    private fun requireUserId(): String {
        return Firebase.auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google before syncing.")
    }

    private fun sanitizeDocId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
        return cleaned.ifBlank { "item_${raw.hashCode().toUInt()}" }
    }

    suspend fun syncAll(): Result<SyncSummary> {
        var currentPath = "users"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            var uploaded = 0
            var downloaded = 0

            // 1. User preferences profile
            currentPath = userRef.path
            val localPrefs = preferencesDataStore.preferencesFlow.first()
            val remoteProfile = userRef.get().await()
            if (remoteProfile.exists()) {
                val remoteTheme = remoteProfile.getString("readerTheme")
                val remoteLevel = remoteProfile.getString("germanLevel")
                val mergedPrefs = localPrefs.copy(
                    readerTheme = ReaderTheme.entries.firstOrNull { it.name == remoteTheme } ?: localPrefs.readerTheme,
                    germanLevel = GermanLevel.entries.firstOrNull { it.name == remoteLevel } ?: localPrefs.germanLevel,
                    fontSizeSp = (remoteProfile.getDouble("fontSize")?.toFloat() ?: localPrefs.fontSizeSp).coerceIn(13f, 32f),
                    lineSpacingMultiplier = (remoteProfile.getDouble("lineSpacing")?.toFloat() ?: localPrefs.lineSpacingMultiplier).coerceIn(1.2f, 2.4f),
                    paragraphSpacingDp = (remoteProfile.getDouble("paragraphSpacing")?.toFloat() ?: localPrefs.paragraphSpacingDp).coerceIn(4f, 32f),
                    ttsSpeed = (remoteProfile.getDouble("ttsSpeed")?.toFloat() ?: localPrefs.ttsSpeed).coerceIn(0.6f, 2.0f),
                    continuousReading = remoteProfile.getBoolean("continuousReading") ?: localPrefs.continuousReading,
                    sentenceHighlighting = remoteProfile.getBoolean("sentenceHighlighting") ?: localPrefs.sentenceHighlighting,
                    dailyReadingGoalMinutes = (remoteProfile.getLong("dailyReadingGoalMinutes") ?: localPrefs.dailyReadingGoalMinutes.toLong()).toInt().coerceIn(5, 240),
                    dailyVocabularyGoal = (remoteProfile.getLong("dailyVocabularyGoal") ?: localPrefs.dailyVocabularyGoal.toLong()).toInt().coerceIn(1, 100),
                )
                if (localPrefs.lastSyncAtMillis == 0L) {
                    preferencesDataStore.applySyncedPreferences(mergedPrefs)
                    downloaded++
                }
                userRef.update(
                    mapOf(
                        "germanLevel" to localPrefs.germanLevel.name,
                        "readerTheme" to localPrefs.readerTheme.name,
                        "fontSize" to localPrefs.fontSizeSp.toDouble(),
                        "lineSpacing" to localPrefs.lineSpacingMultiplier.toDouble(),
                        "paragraphSpacing" to localPrefs.paragraphSpacingDp.toDouble(),
                        "ttsSpeed" to localPrefs.ttsSpeed.toDouble(),
                        "continuousReading" to localPrefs.continuousReading,
                        "sentenceHighlighting" to localPrefs.sentenceHighlighting,
                        "dailyReadingGoalMinutes" to localPrefs.dailyReadingGoalMinutes,
                        "dailyVocabularyGoal" to localPrefs.dailyVocabularyGoal,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                uploaded++
            } else {
                userRef.set(
                    mapOf(
                        "userId" to uid,
                        "germanLevel" to localPrefs.germanLevel.name,
                        "readerTheme" to localPrefs.readerTheme.name,
                        "fontSize" to localPrefs.fontSizeSp.toDouble(),
                        "lineSpacing" to localPrefs.lineSpacingMultiplier.toDouble(),
                        "paragraphSpacing" to localPrefs.paragraphSpacingDp.toDouble(),
                        "ttsSpeed" to localPrefs.ttsSpeed.toDouble(),
                        "continuousReading" to localPrefs.continuousReading,
                        "sentenceHighlighting" to localPrefs.sentenceHighlighting,
                        "dailyReadingGoalMinutes" to localPrefs.dailyReadingGoalMinutes,
                        "dailyVocabularyGoal" to localPrefs.dailyVocabularyGoal,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                uploaded++
            }

            // 2. Book metadata & reading positions (conflict rule: latest lastReadAt wins)
            val booksCol = userRef.collection("books")
            currentPath = booksCol.path
            val localBooks = bookRepository.getAllBooksOnce().associateBy { sanitizeDocId(it.id) }
            val remoteBooksSnap = booksCol.get().await()
            val remoteBooks = remoteBooksSnap.documents.associateBy { it.id }

            for ((id, book) in localBooks) {
                val remote = remoteBooks[id]
                val remoteLastRead = remote?.getLong("lastReadAt") ?: -1L
                val docRef = booksCol.document(id)
                if (remote == null) {
                    docRef.set(bookToCreateMap(book)).await()
                    uploaded++
                } else if (book.lastReadAt >= remoteLastRead) {
                    docRef.update(bookToUpdateMap(book)).await()
                    uploaded++
                } else {
                    bookRepository.updateReadingPosition(
                        bookId = book.id,
                        chapterIndex = (remote.getLong("currentChapter") ?: 0L).toInt(),
                        textPosition = (remote.getLong("currentPosition") ?: 0L).toInt(),
                        progressPercentage = (remote.getDouble("progressPercentage") ?: 0.0).toFloat(),
                        completed = remote.getBoolean("completed") ?: false,
                    )
                    downloaded++
                }
            }

            // 3. Vocabulary words (merge by ID; higher repetition/latest wins)
            val vocabCol = userRef.collection("vocabulary")
            currentPath = vocabCol.path
            val localWords = vocabularyRepository.getAllWordsOnce().associateBy { sanitizeDocId(it.id) }
            val remoteWordsSnap = vocabCol.get().await()
            val remoteWords = remoteWordsSnap.documents.associateBy { it.id }

            for ((id, word) in localWords) {
                val remote = remoteWords[id]
                val docRef = vocabCol.document(id)
                if (remote == null) {
                    docRef.set(vocabToCreateMap(word)).await()
                    uploaded++
                } else {
                    val remoteReps = (remote.getLong("repetitionCount") ?: 0L).toInt()
                    if (word.repetitionCount >= remoteReps) {
                        docRef.update(vocabToUpdateMap(word)).await()
                        uploaded++
                    } else {
                        val updated = word.copy(
                            personalNote = remote.getString("personalNote") ?: word.personalNote,
                            reviewStatus = remote.getString("reviewStatus") ?: word.reviewStatus,
                            nextReviewDate = remote.getLong("nextReviewDate") ?: word.nextReviewDate,
                            intervalDays = (remote.getLong("intervalDays") ?: word.intervalDays.toLong()).toInt(),
                            easeFactor = (remote.getDouble("easeFactor") ?: word.easeFactor.toDouble()).toFloat(),
                            repetitionCount = remoteReps,
                        )
                        vocabularyRepository.upsertRawWord(updated)
                        downloaded++
                    }
                }
            }
            for ((id, doc) in remoteWords) {
                if (id !in localWords) {
                    val restored = docToVocabulary(id, doc) ?: continue
                    vocabularyRepository.upsertRawWord(restored)
                    downloaded++
                }
            }

            // 4. Bookmarks
            val bmCol = userRef.collection("bookmarks")
            currentPath = bmCol.path
            val localBms = bookRepository.getAllBookmarksOnce()
            val remoteBmIds = bmCol.get().await().documents.map { it.id }.toSet()
            for (bm in localBms) {
                val id = sanitizeDocId(bm.id)
                if (id !in remoteBmIds) {
                    bmCol.document(id).set(bookmarkToCreateMap(bm)).await()
                    uploaded++
                }
            }

            // 5. Daily activity (merge by taking max of each metric per day)
            val actCol = userRef.collection("daily_activity")
            currentPath = actCol.path
            val localActs = readingRepository.getAllDailyActivityOnce().associateBy { sanitizeDocId(it.date) }
            val remoteActs = actCol.get().await().documents.associateBy { it.id }

            val allDates = (localActs.keys + remoteActs.keys).toSet()
            for (dateId in allDates) {
                val local = localActs[dateId]
                val remote = remoteActs[dateId]
                val docRef = actCol.document(dateId)
                if (local != null && remote == null) {
                    docRef.set(activityToCreateMap(local)).await()
                    uploaded++
                } else if (local != null && remote != null) {
                    val rTime = (remote.getLong("readingTimeSeconds") ?: 0L).toInt()
                    val rWords = (remote.getLong("wordsRead") ?: 0L).toInt()
                    val rAdded = (remote.getLong("vocabularyAdded") ?: 0L).toInt()
                    val rRev = (remote.getLong("vocabularyReviewed") ?: 0L).toInt()
                    val merged = DailyActivityEntity(
                        date = local.date,
                        readingTimeSeconds = maxOf(local.readingTimeSeconds, rTime),
                        wordsRead = maxOf(local.wordsRead, rWords),
                        vocabularyAdded = maxOf(local.vocabularyAdded, rAdded),
                        vocabularyReviewed = maxOf(local.vocabularyReviewed, rRev),
                    )
                    if (merged != local) {
                        readingRepository.upsertDailyActivity(merged)
                        downloaded++
                    }
                    docRef.update(activityToUpdateMap(merged)).await()
                    uploaded++
                } else if (remote != null) {
                    val restored = DailyActivityEntity(
                        date = remote.getString("date") ?: dateId,
                        readingTimeSeconds = (remote.getLong("readingTimeSeconds") ?: 0L).toInt(),
                        wordsRead = (remote.getLong("wordsRead") ?: 0L).toInt(),
                        vocabularyAdded = (remote.getLong("vocabularyAdded") ?: 0L).toInt(),
                        vocabularyReviewed = (remote.getLong("vocabularyReviewed") ?: 0L).toInt(),
                    )
                    readingRepository.upsertDailyActivity(restored)
                    downloaded++
                }
            }

            // 6. Achievements
            val achCol = userRef.collection("achievements")
            currentPath = achCol.path
            val localAch = statisticsRepository.getAllAchievementsOnce()
            val remoteAchIds = achCol.get().await().documents.map { it.id }.toSet()
            for (ach in localAch) {
                val id = sanitizeDocId(ach.id)
                val docRef = achCol.document(id)
                if (id !in remoteAchIds) {
                    docRef.set(achievementToCreateMap(ach), SetOptions.merge()).await()
                } else {
                    docRef.update(achievementToUpdateMap(ach)).await()
                }
                uploaded++
            }

            val now = System.currentTimeMillis()
            preferencesDataStore.setLastSyncAt(now)
            Result.success(SyncSummary(uploaded, downloaded, now))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    private fun bookToCreateMap(b: BookEntity): Map<String, Any> = bookToUpdateMap(b) + ("createdAt" to FieldValue.serverTimestamp())

    private fun bookToUpdateMap(b: BookEntity): Map<String, Any> = mapOf(
        "title" to b.title.take(300).ifBlank { "Untitled" },
        "author" to b.author.take(200),
        "fileType" to if (b.fileType in setOf("EPUB", "TXT", "HTML", "PDF")) b.fileType else "TXT",
        "totalWords" to b.totalWords.coerceAtLeast(0),
        "totalChapters" to b.totalChapters.coerceAtLeast(0),
        "currentChapter" to b.currentChapter.coerceAtLeast(0),
        "currentPosition" to b.currentPosition.coerceAtLeast(0),
        "progressPercentage" to b.progressPercentage.toDouble().coerceIn(0.0, 100.0),
        "dateImported" to b.dateImported.coerceAtLeast(0L),
        "lastReadAt" to b.lastReadAt.coerceAtLeast(0L),
        "completed" to b.completed,
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    private fun bookmarkToCreateMap(bm: BookmarkEntity): Map<String, Any> = mapOf(
        "bookId" to sanitizeDocId(bm.bookId),
        "chapterIndex" to bm.chapterIndex.coerceAtLeast(0),
        "textPosition" to bm.textPosition.coerceAtLeast(0),
        "selectedText" to bm.selectedText.take(1000),
        "createdAtMillis" to bm.createdAt.coerceAtLeast(0L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    private fun vocabToCreateMap(w: VocabularyWordEntity): Map<String, Any> = vocabToUpdateMap(w) + ("createdAt" to FieldValue.serverTimestamp())

    private fun vocabToUpdateMap(w: VocabularyWordEntity): Map<String, Any> = mapOf(
        "germanWord" to w.germanWord.take(200).ifBlank { "Wort" },
        "englishMeaning" to w.englishMeaning.take(1000),
        "exampleSentence" to w.exampleSentence.take(2000),
        "bookTitle" to w.bookTitle.take(300),
        "personalNote" to w.personalNote.take(2000),
        "reviewStatus" to if (w.reviewStatus in setOf("NEW", "LEARNING", "REVIEWING", "LEARNED")) w.reviewStatus else "NEW",
        "nextReviewDate" to w.nextReviewDate.coerceAtLeast(0L),
        "intervalDays" to w.intervalDays.coerceIn(0, 36500),
        "easeFactor" to w.easeFactor.toDouble().coerceIn(1.0, 5.0),
        "repetitionCount" to w.repetitionCount.coerceAtLeast(0),
        "dateAdded" to w.dateAdded.coerceAtLeast(0L),
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    private fun activityToCreateMap(a: DailyActivityEntity): Map<String, Any> = activityToUpdateMap(a) + ("createdAt" to FieldValue.serverTimestamp())

    private fun activityToUpdateMap(a: DailyActivityEntity): Map<String, Any> = mapOf(
        "date" to a.date.take(20),
        "readingTimeSeconds" to a.readingTimeSeconds.coerceIn(0, 864000),
        "wordsRead" to a.wordsRead.coerceIn(0, 5000000),
        "vocabularyAdded" to a.vocabularyAdded.coerceIn(0, 50000),
        "vocabularyReviewed" to a.vocabularyReviewed.coerceIn(0, 50000),
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    private fun achievementToCreateMap(a: AchievementEntity): Map<String, Any> = achievementToUpdateMap(a) + ("createdAt" to FieldValue.serverTimestamp())

    private fun achievementToUpdateMap(a: AchievementEntity): Map<String, Any> = mapOf(
        "title" to a.title.take(150),
        "description" to a.description.take(400),
        "category" to a.category.take(60),
        "targetValue" to a.targetValue.coerceAtLeast(1),
        "currentValue" to a.currentValue.coerceAtLeast(0),
        "unlockedAtMillis" to a.unlockedAt.coerceAtLeast(0L),
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    private fun docToVocabulary(id: String, doc: DocumentSnapshot): VocabularyWordEntity? {
        val german = doc.getString("germanWord")?.takeIf { it.isNotBlank() } ?: return null
        return VocabularyWordEntity(
            id = id,
            germanWord = german,
            normalizedWord = german.lowercase(),
            englishMeaning = doc.getString("englishMeaning").orEmpty(),
            exampleSentence = doc.getString("exampleSentence").orEmpty(),
            bookId = null,
            bookTitle = doc.getString("bookTitle").orEmpty(),
            dateAdded = doc.getLong("dateAdded") ?: System.currentTimeMillis(),
            personalNote = doc.getString("personalNote").orEmpty(),
            reviewStatus = doc.getString("reviewStatus") ?: "NEW",
            nextReviewDate = doc.getLong("nextReviewDate") ?: System.currentTimeMillis(),
            intervalDays = (doc.getLong("intervalDays") ?: 0L).toInt(),
            easeFactor = (doc.getDouble("easeFactor") ?: 2.5).toFloat(),
            repetitionCount = (doc.getLong("repetitionCount") ?: 0L).toInt(),
        )
    }
}
