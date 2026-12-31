package com.example.services.tts

import com.example.utils.GermanTextUtils
import com.example.utils.SentenceSegment
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SpeechQueueState(
    val segments: List<SentenceSegment> = emptyList(),
    val currentIndex: Int = 0,
) {
    val currentSegment: SentenceSegment? get() = segments.getOrNull(currentIndex)
    val hasNext: Boolean get() = currentIndex + 1 < segments.size
    val hasPrevious: Boolean get() = currentIndex > 0
}

class SpeechQueueManager {

    private val _state = MutableStateFlow(SpeechQueueState())
    val state: StateFlow<SpeechQueueState> = _state.asStateFlow()

    fun loadChapterText(chapterText: String, startIndex: Int = 0) {
        val segments = GermanTextUtils.splitChapterIntoSentences(chapterText)
        val safeIdx = if (segments.isEmpty()) 0 else startIndex.coerceIn(0, segments.lastIndex)
        _state.value = SpeechQueueState(segments = segments, currentIndex = safeIdx)
    }

    fun jumpTo(index: Int): SentenceSegment? {
        val cur = _state.value
        if (cur.segments.isEmpty()) return null
        val safe = index.coerceIn(0, cur.segments.lastIndex)
        _state.value = cur.copy(currentIndex = safe)
        return cur.segments[safe]
    }

    fun next(): SentenceSegment? {
        val cur = _state.value
        if (!cur.hasNext) return null
        val nextIdx = cur.currentIndex + 1
        _state.value = cur.copy(currentIndex = nextIdx)
        return cur.segments[nextIdx]
    }

    fun previous(): SentenceSegment? {
        val cur = _state.value
        if (!cur.hasPrevious) return null
        val prevIdx = cur.currentIndex - 1
        _state.value = cur.copy(currentIndex = prevIdx)
        return cur.segments[prevIdx]
    }

    fun clear() {
        _state.value = SpeechQueueState()
    }
}
