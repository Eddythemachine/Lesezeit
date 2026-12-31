package com.example.utils

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class SentenceSegment(
    val index: Int,
    val text: String,
    val startOffset: Int,
    val endOffset: Int,
    val paragraphIndex: Int,
)

object GermanTextUtils {

    private val germanAbbreviations = setOf(
        "dr.", "prof.", "hr.", "fr.", "nr.", "str.", "bzw.", "usw.",
        "etc.", "ca.", "evtl.", "ggf.", "inkl.", "max.", "min.",
        "s.", "v.", "st.", "z.", "b.", "d.", "h.", "u.", "a.", "m.",
        "o.", "vgl.", "abs.", "bzgl.", "tel.", "mr.", "mrs.", "ms."
    )

    fun countWords(text: String): Int {
        if (text.isBlank()) return 0
        return text.trim().split(Regex("\\s+")).count { token ->
            token.any { it.isLetterOrDigit() }
        }
    }

    fun normalizeWord(raw: String): String {
        return raw.trim()
            .trim { !it.isLetter() && it != '-' }
            .lowercase(Locale.GERMAN)
    }

    fun cleanWordForDisplay(raw: String): String {
        return raw.trim()
            .trim { !it.isLetter() && it != '-' }
    }

    fun splitIntoParagraphs(text: String): List<String> {
        return text
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .split(Regex("\n\\s*\n+"))
            .map { it.trim().replace(Regex("[ \t]+"), " ") }
            .filter { it.isNotBlank() }
    }

    fun splitChapterIntoSentences(chapterText: String): List<SentenceSegment> {
        val paragraphs = splitIntoParagraphs(chapterText)
        val result = mutableListOf<SentenceSegment>()
        var globalIndex = 0
        var runningOffset = 0

        paragraphs.forEachIndexed { pIdx, paragraph ->
            val sentences = splitParagraphIntoSentences(paragraph)
            var localCursor = 0
            for (sentence in sentences) {
                val found = paragraph.indexOf(sentence, startIndex = localCursor).takeIf { it >= 0 } ?: localCursor
                val start = runningOffset + found
                val end = start + sentence.length
                result.add(
                    SentenceSegment(
                        index = globalIndex++,
                        text = sentence,
                        startOffset = start,
                        endOffset = end,
                        paragraphIndex = pIdx,
                    )
                )
                localCursor = found + sentence.length
            }
            runningOffset += paragraph.length + 2
        }
        return result
    }

    fun splitParagraphIntoSentences(paragraph: String): List<String> {
        val trimmed = paragraph.trim()
        if (trimmed.isEmpty()) return emptyList()

        val sentences = mutableListOf<String>()
        val current = StringBuilder()
        var i = 0
        while (i < trimmed.length) {
            val ch = trimmed[i]
            current.append(ch)
            val isTerminator = ch == '.' || ch == '!' || ch == '?' || ch == '…'
            if (isTerminator) {
                // Include trailing closing quotes/brackets
                while (i + 1 < trimmed.length && trimmed[i + 1] in listOf('"', '“', '”', '«', '»', '\'', ')', ']')) {
                    i++
                    current.append(trimmed[i])
                }
                val nextIsSpaceOrEnd = (i + 1 >= trimmed.length) || trimmed[i + 1].isWhitespace()
                val currentStr = current.toString().trim()
                val lastToken = currentStr.substringAfterLast(' ').lowercase(Locale.GERMAN)
                val looksLikeAbbrev = ch == '.' && (
                    lastToken in germanAbbreviations ||
                        Regex("^\\d+\\.$").matches(lastToken) ||
                        Regex("^[a-zäöüß]\\.$").matches(lastToken)
                    )
                if (nextIsSpaceOrEnd && !looksLikeAbbrev && currentStr.length >= 2) {
                    val nextChar = trimmed.drop(i + 1).firstOrNull { !it.isWhitespace() }
                    val startsNewSentence = nextChar == null ||
                        nextChar.isUpperCase() ||
                        nextChar in listOf('„', '"', '«', '—', '–', '(', 'Ä', 'Ö', 'Ü')
                    if (startsNewSentence) {
                        sentences.add(currentStr)
                        current.clear()
                    }
                }
            }
            i++
        }
        val leftover = current.toString().trim()
        if (leftover.isNotEmpty()) {
            sentences.add(leftover)
        }
        return sentences
    }

    fun todayIso(): String = formatDateIso(System.currentTimeMillis())

    fun formatDateIso(millis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date(millis))
    }

    fun lastNDaysIso(days: Int): List<String> {
        val cal = Calendar.getInstance()
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return (days - 1 downTo 0).map { offset ->
            val copy = cal.clone() as Calendar
            copy.add(Calendar.DAY_OF_YEAR, -offset)
            sdf.format(copy.time)
        }
    }

    fun dayShortLabel(isoDate: String): String {
        return try {
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val date = parser.parse(isoDate) ?: return isoDate
            SimpleDateFormat("EEE", Locale.US).format(date)
        } catch (_: Exception) {
            isoDate.takeLast(2)
        }
    }

    fun formatDuration(seconds: Int): String {
        val hrs = seconds / 3600
        val mins = (seconds % 3600) / 60
        val secs = seconds % 60
        return when {
            hrs > 0 -> "${hrs}h ${mins}m"
            mins > 0 -> "${mins}m"
            else -> "${secs}s"
        }
    }

    fun greetingForHour(hourOfDay: Int): String = when (hourOfDay) {
        in 5..11 -> "Guten Morgen"
        in 12..17 -> "Guten Tag"
        else -> "Guten Abend"
    }

    fun motivationalLine(streak: Int, wordsToday: Int): String = when {
        streak >= 7 -> "Seven quiet days in a row — your reading rhythm is blooming."
        wordsToday >= 300 -> "Rich reading session today. Every page strengthens your instinct for German."
        streak >= 2 -> "Consistency beats speed. Even ten calm minutes keep words vivid."
        else -> "Open a chapter, linger on a phrase, and let the language come to you."
    }
}
