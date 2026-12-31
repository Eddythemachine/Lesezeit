package com.example.services.tts

import android.app.ActivityManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.StatFs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class NeuTTSModelFileSpec(
    val fileName: String,
    val displayName: String,
    val expectedSizeBytes: Long,
    val downloadUrl: String,
    val required: Boolean,
)

data class DeviceCapabilityReport(
    val supportedAbi: String,
    val isArm64: Boolean,
    val availableStorageBytes: Long,
    val totalRamBytes: Long,
    val cpuCores: Int,
    val nativeLibraryLoaded: Boolean,
    val hasLibNeuTTS: Boolean,
    val recommendation: String,
)

sealed interface ModelInstallState {
    data object NotInstalled : ModelInstallState
    data class Downloading(val fileName: String, val downloadedBytes: Long, val totalBytes: Long, val progress: Float) : ModelInstallState
    data object Verifying : ModelInstallState
    data object Installed : ModelInstallState
    data class Error(val message: String, val canRetry: Boolean = true) : ModelInstallState
}

data class TTSModelStatus(
    val installState: ModelInstallState = ModelInstallState.NotInstalled,
    val backboneInstalled: Boolean = false,
    val decoderInstalled: Boolean = false,
    val voiceEncoderInstalled: Boolean = false,
    val installedSizeBytes: Long = 0L,
    val backbonePath: String? = null,
    val decoderPath: String? = null,
    val deviceReport: DeviceCapabilityReport? = null,
)

class TTSModelManager(private val context: Context) {

    private val modelsDir = File(context.filesDir, "neutts_models").apply { mkdirs() }
    /** Copies the text data (inside neutts.aar) and the voice out of the APK, since NeuTTS needs real files. */
    fun prepareRuntimeFiles(): Pair<File, File> {
        val root = File(context.filesDir, "neutts_runtime")
        val stamp = File(root, ".installed")
        val version = context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime.toString()
        if (!stamp.exists() || stamp.readText() != version) {
            root.deleteRecursively()
            copyAsset("neutts-data", File(root, "neutts-data"))
            copyAsset("voices/$VOICE_FILE", File(root, VOICE_FILE))
            stamp.writeText(version)
        }
        return File(root, "neutts-data") to File(root, VOICE_FILE)
    }

    private fun copyAsset(path: String, target: File) {
        val children = context.assets.list(path).orEmpty()
        if (children.isEmpty()) {
            target.parentFile?.mkdirs()
            context.assets.open(path).use { input -> target.outputStream().use { input.copyTo(it) } }
        } else {
            children.forEach { copyAsset("$path/$it", File(target, it)) }
        }
    }

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var cancelDownloadRequested = false

    val specs: List<NeuTTSModelFileSpec> = listOf(
        NeuTTSModelFileSpec(
            fileName = BACKBONE_FILE,
            displayName = "NeuTTS Mini 1 Backbone (Q8_0 GGUF)",
            expectedSizeBytes = 56_700_000L, // ~54.1 MB
            downloadUrl = "https://huggingface.co/neuphonic/neutts-mini-1/resolve/$MODEL_REVISION/$BACKBONE_FILE",
            required = true,
        ),
        NeuTTSModelFileSpec(
            fileName = DECODER_FILE,
            displayName = "NeuTTS Mini 1 Decoder (Q8_0 GGUF)",
            expectedSizeBytes = 25_700_000L, // ~24.5 MB
            downloadUrl = "https://huggingface.co/neuphonic/neutts-mini-1/resolve/$MODEL_REVISION/$DECODER_FILE",
            required = true,
        ),
        NeuTTSModelFileSpec(
            fileName = VOICE_ENCODER_FILE,
            displayName = "Voice Encoder (Optional cloning)",
            expectedSizeBytes = 51_600_000L, // ~49.2 MB
            downloadUrl = "https://huggingface.co/neuphonic/neutts-mini-1/resolve/$MODEL_REVISION/$VOICE_ENCODER_FILE",
            required = false,
        ),
    )

    private val _status = MutableStateFlow(buildCurrentStatus())
    val status: StateFlow<TTSModelStatus> = _status.asStateFlow()

    fun refreshStatus() {
        _status.value = buildCurrentStatus()
    }

    fun requiredDownloadSizeBytes(): Long = specs.filter { it.required }.sumOf { it.expectedSizeBytes }

    fun getDeviceCapabilityReport(): DeviceCapabilityReport {
        val abis = Build.SUPPORTED_ABIS.toList()
        val isArm64 = abis.any { it.equals("arm64-v8a", ignoreCase = true) }
        val primaryAbi = abis.firstOrNull() ?: "unknown"
        val statFs = StatFs(context.filesDir.absolutePath)
        val availBytes = statFs.availableBytes
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val ramBytes = memInfo.totalMem
        val cores = Runtime.getRuntime().availableProcessors()
        val jniLoaded = NativeNeuTTSBridge.isJniLibraryLoaded
        val hasRuntime = NativeNeuTTSBridge.hasNativeRuntime()

        val recommendation = when {
            !isArm64 -> "Current device ABI ($primaryAbi) is not 64-bit ARM. NeuTTS Mini 1 native runtime targets arm64-v8a devices."
            !hasRuntime -> "Device hardware is compatible ($primaryAbi, ${ramBytes / (1024 * 1024)} MB RAM, $cores cores). The speech library did not load. See app/src/main/cpp/README_NEUTTS_NATIVE.md."
            availBytes < 180L * 1024L * 1024L -> "Low storage available. Free at least 180 MB before installing NeuTTS Mini 1."
            ramBytes < 2L * 1024L * 1024L * 1024L -> "Limited RAM detected; synthesis may run slower than real time."
            else -> "Ready for local NeuTTS Mini 1 neural German speech ($cores CPU cores)."
        }

        return DeviceCapabilityReport(
            supportedAbi = primaryAbi,
            isArm64 = isArm64,
            availableStorageBytes = availBytes,
            totalRamBytes = ramBytes,
            cpuCores = cores,
            nativeLibraryLoaded = jniLoaded,
            hasLibNeuTTS = hasRuntime,
            recommendation = recommendation,
        )
    }

    suspend fun downloadRequiredModels(userHfToken: String? = null): Result<Unit> = withContext(Dispatchers.IO) {
        cancelDownloadRequested = false
        val report = getDeviceCapabilityReport()
        val requiredBytes = requiredDownloadSizeBytes()
        if (report.availableStorageBytes < requiredBytes + 40L * 1024L * 1024L) {
            val msg = "Insufficient storage. Need at least ${(requiredBytes + 40_000_000L) / (1024 * 1024)} MB free."
            _status.value = buildCurrentStatus(ModelInstallState.Error(msg, canRetry = true))
            return@withContext Result.failure(IllegalStateException(msg))
        }

        val token = userHfToken?.trim().orEmpty()
        for (spec in specs.filter { it.required }) {
            val target = File(modelsDir, spec.fileName)
            if (isValidGgufFile(target)) continue

            val temp = File(modelsDir, "${spec.fileName}.part")
            val result = downloadSingleFile(spec, temp, target, token)
            if (result.isFailure) {
                val err = result.exceptionOrNull()?.message ?: "Download failed for ${spec.fileName}"
                _status.value = buildCurrentStatus(ModelInstallState.Error(err, canRetry = true))
                return@withContext Result.failure(result.exceptionOrNull() ?: IllegalStateException(err))
            }
        }

        _status.value = buildCurrentStatus(ModelInstallState.Verifying)
        val backbone = File(modelsDir, BACKBONE_FILE)
        val decoder = File(modelsDir, DECODER_FILE)
        if (!isValidGgufFile(backbone) || !isValidGgufFile(decoder)) {
            val msg = "Downloaded model files failed GGUF header verification. Please retry or re-import."
            _status.value = buildCurrentStatus(ModelInstallState.Error(msg, canRetry = true))
            return@withContext Result.failure(IllegalStateException(msg))
        }

        _status.value = buildCurrentStatus(ModelInstallState.Installed)
        Result.success(Unit)
    }

    private fun downloadSingleFile(
        spec: NeuTTSModelFileSpec,
        temp: File,
        target: File,
        hfToken: String,
    ): Result<Unit> {
        return try {
            val existingLen = if (temp.exists()) temp.length() else 0L
            val reqBuilder = Request.Builder().url(spec.downloadUrl)
            if (hfToken.isNotEmpty()) {
                reqBuilder.header("Authorization", "Bearer $hfToken")
            }
            if (existingLen > 0L) {
                reqBuilder.header("Range", "bytes=$existingLen-")
            }

            httpClient.newCall(reqBuilder.build()).execute().use { response ->
                if (response.code == 401 || response.code == 403) {
                    return Result.failure(
                        IllegalStateException(
                            "Hugging Face returned ${response.code}: neuphonic/neutts-mini-1 is a gated repository under NeuTTS Open License 1.1. Accept the license on Hugging Face and enter your personal read token, or import the .gguf files manually."
                        )
                    )
                }
                if (!response.isSuccessful && response.code != 206) {
                    return Result.failure(IllegalStateException("HTTP ${response.code} downloading ${spec.fileName}"))
                }

                val body = response.body ?: return Result.failure(IllegalStateException("Empty download response."))
                val isResume = response.code == 206 && existingLen > 0L
                val totalExpected = (body.contentLength().takeIf { it > 0 }?.plus(if (isResume) existingLen else 0L))
                    ?: spec.expectedSizeBytes
                var downloaded = if (isResume) existingLen else 0L

                body.byteStream().use { input ->
                    FileOutputStream(temp, isResume).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            if (cancelDownloadRequested) {
                                return Result.failure(IllegalStateException("Download paused. Tap retry to resume."))
                            }
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val progress = (downloaded.toFloat() / totalExpected.coerceAtLeast(1L)).coerceIn(0f, 1f)
                            _status.value = buildCurrentStatus(
                                ModelInstallState.Downloading(spec.fileName, downloaded, totalExpected, progress)
                            )
                        }
                    }
                }
            }

            if (!isValidGgufFile(temp)) {
                temp.delete()
                return Result.failure(IllegalStateException("${spec.fileName} is not a valid GGUF file (corrupted or blocked response)."))
            }
            if (target.exists()) target.delete()
            temp.renameTo(target)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun importLocalModelFile(uri: Uri, targetFileName: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val allowed = specs.map { it.fileName }.toSet()
            if (targetFileName !in allowed) {
                return@withContext Result.failure(IllegalArgumentException("Unsupported model file name."))
            }
            val dest = File(modelsDir, targetFileName)
            val temp = File(modelsDir, "$targetFileName.import")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(temp).use { output ->
                    input.copyTo(output, bufferSize = 32 * 1024)
                }
            } ?: return@withContext Result.failure(IllegalStateException("Could not open selected file."))

            if (!isValidGgufFile(temp)) {
                temp.delete()
                return@withContext Result.failure(IllegalStateException("Selected file does not have a valid GGUF header."))
            }
            if (dest.exists()) dest.delete()
            temp.renameTo(dest)
            _status.value = buildCurrentStatus()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun cancelDownload() {
        cancelDownloadRequested = true
    }

    fun deleteAllModels() {
        cancelDownloadRequested = true
        modelsDir.listFiles()?.forEach { it.delete() }
        _status.value = buildCurrentStatus(ModelInstallState.NotInstalled)
    }

    fun computeSha256(file: File): String? {
        if (!file.exists()) return null
        return try {
            val md = MessageDigest.getInstance("SHA-256")
            FileInputStream(file).use { fis ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val read = fis.read(buf)
                    if (read <= 0) break
                    md.update(buf, 0, read)
                }
            }
            md.digest().joinToString("") { "%02x".format(it) }
        } catch (_: Exception) {
            null
        }
    }

    private fun isValidGgufFile(file: File): Boolean {
        if (!file.exists() || file.length() < 1024L) return false
        return try {
            FileInputStream(file).use { fis ->
                val magic = ByteArray(4)
                val read = fis.read(magic)
                read == 4 &&
                    magic[0] == 'G'.code.toByte() &&
                    magic[1] == 'G'.code.toByte() &&
                    magic[2] == 'U'.code.toByte() &&
                    magic[3] == 'F'.code.toByte()
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun buildCurrentStatus(overrideState: ModelInstallState? = null): TTSModelStatus {
        val backbone = File(modelsDir, BACKBONE_FILE)
        val decoder = File(modelsDir, DECODER_FILE)
        val encoder = File(modelsDir, VOICE_ENCODER_FILE)
        val bOk = isValidGgufFile(backbone)
        val dOk = isValidGgufFile(decoder)
        val eOk = isValidGgufFile(encoder)
        val size = listOf(backbone, decoder, encoder).filter { it.exists() }.sumOf { it.length() }
        val state = overrideState ?: if (bOk && dOk) ModelInstallState.Installed else ModelInstallState.NotInstalled

        return TTSModelStatus(
            installState = state,
            backboneInstalled = bOk,
            decoderInstalled = dOk,
            voiceEncoderInstalled = eOk,
            installedSizeBytes = size,
            backbonePath = if (bOk) backbone.absolutePath else null,
            decoderPath = if (dOk) decoder.absolutePath else null,
            deviceReport = getDeviceCapabilityReport(),
        )
    }

    companion object {
        // The model version that this NeuTTS release was built for.
        const val MODEL_REVISION = "0d00c58515ae2063ef41a9781a64005a0bab6ed0"
        const val VOICE_FILE = "jonas.mtv"
        const val VOICE_TRANSCRIPT = "jeden, vom König bis zum einfachen Bürger."
        const val BACKBONE_FILE = "neutts-backbone-q8_0.gguf"
        const val DECODER_FILE = "neutts-decoder-q8_0.gguf"
        const val VOICE_ENCODER_FILE = "neutts-voice-encoder-q8_0.gguf"
    }
}
