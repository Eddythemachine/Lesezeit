package com.example.services.translation

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

data class TranslationModelStatus(
    val germanInstalled: Boolean = false,
    val englishInstalled: Boolean = false,
    val isDownloading: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
) {
    val isReady: Boolean get() = germanInstalled && englishInstalled
}

sealed interface TranslationResult {
    data class Success(val sourceText: String, val translatedText: String) : TranslationResult
    data class ModelMissing(val message: String) : TranslationResult
    data class Error(val message: String) : TranslationResult
}

/**
 * Fully offline German-to-English translator powered by Google ML Kit Translation.
 * Separate from TTS and never pretends offline translation is ready before models are downloaded.
 */
class TranslationManager {

    private val modelManager = RemoteModelManager.getInstance()
    private val germanModel = TranslateRemoteModel.Builder(TranslateLanguage.GERMAN).build()
    private val englishModel = TranslateRemoteModel.Builder(TranslateLanguage.ENGLISH).build()

    private val translator: Translator by lazy {
        val options = TranslatorOptions.Builder()
            .setSourceLanguage(TranslateLanguage.GERMAN)
            .setTargetLanguage(TranslateLanguage.ENGLISH)
            .build()
        Translation.getClient(options)
    }

    private val _status = MutableStateFlow(TranslationModelStatus())
    val status: StateFlow<TranslationModelStatus> = _status.asStateFlow()

    suspend fun refreshModelStatus() {
        val downloaded = getDownloadedLanguages()
        _status.value = _status.value.copy(
            germanInstalled = TranslateLanguage.GERMAN in downloaded,
            englishInstalled = TranslateLanguage.ENGLISH in downloaded,
            errorMessage = null,
        )
    }

    suspend fun downloadModels(): Result<Unit> {
        _status.value = _status.value.copy(
            isDownloading = true,
            statusMessage = "Downloading German and English offline models (~30 MB each)…",
            errorMessage = null,
        )
        val conditions = DownloadConditions.Builder().build()
        return suspendCancellableCoroutine { cont ->
            translator.downloadModelIfNeeded(conditions)
                .addOnSuccessListener {
                    _status.value = TranslationModelStatus(
                        germanInstalled = true,
                        englishInstalled = true,
                        isDownloading = false,
                        statusMessage = "Offline German → English models installed.",
                    )
                    if (cont.isActive) cont.resume(Result.success(Unit))
                }
                .addOnFailureListener { e ->
                    val msg = e.localizedMessage ?: "Failed to download translation models. Check internet connection."
                    _status.value = _status.value.copy(
                        isDownloading = false,
                        statusMessage = null,
                        errorMessage = msg,
                    )
                    if (cont.isActive) cont.resume(Result.failure(e))
                }
        }
    }

    suspend fun deleteModels(): Result<Unit> {
        val deRes = deleteSingleModel(germanModel)
        val enRes = deleteSingleModel(englishModel)
        refreshModelStatus()
        return if (deRes && enRes) {
            _status.value = _status.value.copy(statusMessage = "Offline translation models removed.")
            Result.success(Unit)
        } else {
            Result.failure(IllegalStateException("Could not remove one or more translation models."))
        }
    }

    suspend fun translateDeToEn(text: String): TranslationResult {
        val clean = text.trim()
        if (clean.isEmpty()) return TranslationResult.Error("Select German text to translate.")

        refreshModelStatus()
        if (!_status.value.isReady) {
            return TranslationResult.ModelMissing(
                "Offline German–English translation models are not installed yet. Download them once while online to translate privately offline."
            )
        }

        return suspendCancellableCoroutine { cont ->
            translator.translate(clean)
                .addOnSuccessListener { translated ->
                    if (cont.isActive) cont.resume(TranslationResult.Success(clean, translated))
                }
                .addOnFailureListener { e ->
                    if (cont.isActive) {
                        cont.resume(TranslationResult.Error(e.localizedMessage ?: "Translation failed."))
                    }
                }
        }
    }

    private suspend fun getDownloadedLanguages(): Set<String> = suspendCancellableCoroutine { cont ->
        modelManager.getDownloadedModels(TranslateRemoteModel::class.java)
            .addOnSuccessListener { models ->
                if (cont.isActive) cont.resume(models.map { it.language }.toSet())
            }
            .addOnFailureListener {
                if (cont.isActive) cont.resume(emptySet())
            }
    }

    private suspend fun deleteSingleModel(model: TranslateRemoteModel): Boolean = suspendCancellableCoroutine { cont ->
        modelManager.deleteDownloadedModel(model)
            .addOnSuccessListener { if (cont.isActive) cont.resume(true) }
            .addOnFailureListener { if (cont.isActive) cont.resume(false) }
    }

    fun close() {
        translator.close()
    }
}
