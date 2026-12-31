package com.example.utils

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.entities.DailyActivityEntity
import com.example.data.entities.VocabularyWordEntity
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object ExportUtils {

    fun exportVocabularyCsv(context: Context, words: List<VocabularyWordEntity>): Result<File> {
        return runCatching {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(exportDir, "lesezeit_vocabulary_${GermanTextUtils.todayIso()}.csv")
            val sb = StringBuilder()
            sb.appendLine("German Word,English Meaning,Example Sentence,Book Title,Status,Interval Days,Ease Factor,Repetitions,Personal Note")
            for (w in words) {
                sb.appendLine(
                    listOf(
                        w.germanWord,
                        w.englishMeaning,
                        w.exampleSentence,
                        w.bookTitle,
                        w.reviewStatus,
                        w.intervalDays.toString(),
                        String.format("%.2f", w.easeFactor),
                        w.repetitionCount.toString(),
                        w.personalNote,
                    ).joinToString(",") { csvEscape(it) }
                )
            }
            file.writeText(sb.toString(), Charsets.UTF_8)
            file
        }
    }

    fun exportStatisticsJson(
        context: Context,
        totalReadingSeconds: Int,
        totalWordsRead: Int,
        booksCompleted: Int,
        streakDays: Int,
        dailyActivities: List<DailyActivityEntity>,
    ): Result<File> {
        return runCatching {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(exportDir, "lesezeit_statistics_${GermanTextUtils.todayIso()}.json")
            val root = JSONObject().apply {
                put("exportedAt", GermanTextUtils.todayIso())
                put("totalReadingSeconds", totalReadingSeconds)
                put("totalWordsRead", totalWordsRead)
                put("booksCompleted", booksCompleted)
                put("currentStreakDays", streakDays)
                val arr = JSONArray()
                for (day in dailyActivities) {
                    arr.put(
                        JSONObject().apply {
                            put("date", day.date)
                            put("readingTimeSeconds", day.readingTimeSeconds)
                            put("wordsRead", day.wordsRead)
                            put("vocabularyAdded", day.vocabularyAdded)
                            put("vocabularyReviewed", day.vocabularyReviewed)
                        }
                    )
                }
                put("dailyActivity", arr)
            }
            file.writeText(root.toString(2), Charsets.UTF_8)
            file
        }
    }

    fun shareExportFile(context: Context, file: File, mimeType: String, title: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    private fun csvEscape(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}
