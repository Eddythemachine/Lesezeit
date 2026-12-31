package com.example.navigation

object LesezeitRoutes {
    const val HOME = "home"
    const val LIBRARY = "library"
    const val READ = "read"
    const val READ_WITH_ID = "read/{bookId}"
    const val VOCABULARY = "vocabulary"
    const val FLASHCARDS = "flashcards"
    const val PROFILE = "profile"
    const val STATISTICS = "statistics"
    const val VOICE_SETUP = "voice_setup"
    const val SETTINGS = "settings"

    fun readBook(bookId: String): String = "read/$bookId"
}
