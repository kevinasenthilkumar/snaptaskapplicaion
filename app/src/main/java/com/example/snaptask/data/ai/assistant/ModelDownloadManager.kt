package com.example.snaptask.data.ai.assistant

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

sealed class ModelDownloadState {
    data object NotInstalled : ModelDownloadState()
    data object Checking : ModelDownloadState()
    data class Downloading(
        val bytesDownloaded: Long,
        val totalBytes: Long,
    ) : ModelDownloadState() {
        val progress: Float
            get() = if (totalBytes > 0L) (bytesDownloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
    }
    data object Verifying : ModelDownloadState()
    data class Ready(
        val filePath: String,
        val sizeBytes: Long,
    ) : ModelDownloadState()
    data class Error(
        val message: String,
        val canResume: Boolean = false,
        val partialBytes: Long = 0L,
    ) : ModelDownloadState()
}

/**
 * Manages app-private first-use download and integrity verification of the Apache 2.0
 * EmbeddingGemma 2 Text-Vision 440M LiteRT-LM model bundle (`embeddinggemma-2-text-vision-440m.litertlm`).
 *
 * Strictly downloads static model weights (no executable code or scripts) over HTTPS
 * into `context.filesDir/ai_models/`, verifies the `LITERTLM` magic header and SHA-256 digest,
 * and supports HTTP Range resumption for interrupted downloads.
 */
class ModelDownloadManager(private val context: Context) {

    private val modelDir: File by lazy { File(context.filesDir, MODEL_SUBDIR) }
    private val modelFile: File by lazy { File(modelDir, MODEL_FILENAME) }
    private val tempFile: File by lazy { File(modelDir, "$MODEL_FILENAME.part") }

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    private val _state = MutableStateFlow<ModelDownloadState>(initialState())
    val state: StateFlow<ModelDownloadState> = _state.asStateFlow()

    @Volatile
    private var activeDownloadJob: Job? = null

    private fun initialState(): ModelDownloadState {
        return if (isModelReadySync()) {
            ModelDownloadState.Ready(modelFile.absolutePath, modelFile.length())
        } else if (tempFile.exists() && tempFile.length() > 0L) {
            ModelDownloadState.Error(
                message = "Previous AI model download is incomplete (${formatMb(tempFile.length())} / ${formatMb(EXPECTED_SIZE_BYTES)}).",
                canResume = true,
                partialBytes = tempFile.length(),
            )
        } else {
            ModelDownloadState.NotInstalled
        }
    }

    fun isModelReadySync(): Boolean {
        return modelFile.exists() &&
            modelFile.length() == EXPECTED_SIZE_BYTES &&
            hasLiteRtMagicHeader(modelFile)
    }

    fun getInstalledModelFile(): File? {
        return if (isModelReadySync()) modelFile else null
    }

    fun refreshState() {
        _state.value = initialState()
    }

    fun loadLicenseNotices(): String {
        return runCatching {
            context.assets.open("MODEL_LICENSES.txt").bufferedReader().use { it.readText() }
        }.getOrElse {
            "EmbeddingGemma 2 Text-Vision 440M (Apache License 2.0) + MediaPipe Tasks Retrieval / LiteRT-LM (Apache License 2.0)."
        }
    }

    suspend fun downloadOrVerifyModel(): Result<File> = withContext(Dispatchers.IO) {
        activeDownloadJob = coroutineContext[Job]
        try {
            if (!modelDir.exists()) {
                modelDir.mkdirs()
            }

            if (modelFile.exists()) {
                _state.value = ModelDownloadState.Verifying
                if (verifyIntegrity(modelFile)) {
                    _state.value = ModelDownloadState.Ready(modelFile.absolutePath, modelFile.length())
                    return@withContext Result.success(modelFile)
                } else {
                    modelFile.delete()
                }
            }

            var existingBytes = if (tempFile.exists()) tempFile.length() else 0L
            if (existingBytes > EXPECTED_SIZE_BYTES) {
                tempFile.delete()
                existingBytes = 0L
            }

            val requestBuilder = Request.Builder().url(MODEL_DOWNLOAD_URL)
            if (existingBytes > 0L) {
                requestBuilder.header("Range", "bytes=$existingBytes-")
            }

            httpClient.newCall(requestBuilder.build()).execute().use { response ->
                val isPartial = response.code == 206
                if (!response.isSuccessful && response.code != 416) {
                    val msg = "Model download failed (HTTP ${response.code}). Check your internet connection and retry."
                    _state.value = ModelDownloadState.Error(msg, canResume = existingBytes > 0L, partialBytes = existingBytes)
                    return@withContext Result.failure(IllegalStateException(msg))
                }

                // Server refused range (e.g., range satisfied or unsupported) -> restart clean if 200
                val appendMode = isPartial && existingBytes > 0L
                if (!appendMode && response.code != 416 && existingBytes > 0L) {
                    tempFile.delete()
                    existingBytes = 0L
                }

                if (response.code != 416) {
                    val body = response.body ?: run {
                        val msg = "Empty response while downloading AI model."
                        _state.value = ModelDownloadState.Error(msg, canResume = existingBytes > 0L, partialBytes = existingBytes)
                        return@withContext Result.failure(IllegalStateException(msg))
                    }

                    val contentLength = body.contentLength()
                    val totalBytes = when {
                        appendMode && contentLength > 0L -> existingBytes + contentLength
                        !appendMode && contentLength > 0L -> contentLength
                        else -> EXPECTED_SIZE_BYTES
                    }

                    var totalWritten = existingBytes
                    _state.value = ModelDownloadState.Downloading(totalWritten, totalBytes)

                    val buffer = ByteArray(64 * 1024)
                    body.byteStream().use { input ->
                        FileOutputStream(tempFile, appendMode).use { output ->
                            while (true) {
                                if (!isActive) {
                                    throw CancellationException("Download cancelled")
                                }
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                totalWritten += read
                                _state.value = ModelDownloadState.Downloading(totalWritten, totalBytes)
                            }
                            output.fd.sync()
                        }
                    }
                }
            }

            _state.value = ModelDownloadState.Verifying
            if (!verifyIntegrity(tempFile)) {
                tempFile.delete()
                val msg = "Downloaded model failed SHA-256 verification. Partial file cleared; please retry on stable Wi-Fi."
                _state.value = ModelDownloadState.Error(msg, canResume = false)
                return@withContext Result.failure(SecurityException(msg))
            }

            if (modelFile.exists()) {
                modelFile.delete()
            }
            if (!tempFile.renameTo(modelFile)) {
                tempFile.copyTo(modelFile, overwrite = true)
                tempFile.delete()
            }

            _state.value = ModelDownloadState.Ready(modelFile.absolutePath, modelFile.length())
            Result.success(modelFile)
        } catch (ce: CancellationException) {
            val saved = if (tempFile.exists()) tempFile.length() else 0L
            _state.value = ModelDownloadState.Error(
                message = "Download paused (${formatMb(saved)} / ${formatMb(EXPECTED_SIZE_BYTES)} saved).",
                canResume = saved > 0L,
                partialBytes = saved,
            )
            Result.failure(ce)
        } catch (e: Exception) {
            val saved = if (tempFile.exists()) tempFile.length() else 0L
            val msg = "Could not download EmbeddingGemma 2 (${e.localizedMessage ?: "network error"}). Connect to the internet to finish the one-time setup."
            _state.value = ModelDownloadState.Error(msg, canResume = saved > 0L, partialBytes = saved)
            Result.failure(e)
        } finally {
            activeDownloadJob = null
        }
    }

    fun cancelDownload() {
        activeDownloadJob?.cancel()
    }

    fun deleteInstalledModel() {
        cancelDownload()
        if (modelFile.exists()) modelFile.delete()
        if (tempFile.exists()) tempFile.delete()
        _state.value = ModelDownloadState.NotInstalled
    }

    private fun verifyIntegrity(file: File): Boolean {
        if (!file.exists() || file.length() != EXPECTED_SIZE_BYTES) return false
        if (!hasLiteRtMagicHeader(file)) return false
        val actualHash = sha256Hex(file)
        return actualHash.equals(EXPECTED_SHA256, ignoreCase = true)
    }

    private fun hasLiteRtMagicHeader(file: File): Boolean {
        return runCatching {
            RandomAccessFile(file, "r").use { raf ->
                if (raf.length() < LITERTLM_MAGIC.size) return@use false
                val header = ByteArray(LITERTLM_MAGIC.size)
                raf.readFully(header)
                header.contentEquals(LITERTLM_MAGIC)
            }
        }.getOrDefault(false)
    }

    private fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(128 * 1024)
        FileInputStream(file).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {
        const val MODEL_SUBDIR = "ai_models"
        const val MODEL_FILENAME = "embeddinggemma-2-text-vision-440m.litertlm"
        const val MODEL_DISPLAY_NAME = "EmbeddingGemma 2 Text-Vision 440M"
        const val MODEL_LICENSE_NAME = "Apache License 2.0"
        const val MODEL_DOWNLOAD_URL =
            "https://huggingface.co/litert-community/embeddinggemma-2-text-vision-440m-litert-lm/resolve/main/embeddinggemma-2-text-vision-440m.litertlm"
        const val EXPECTED_SIZE_BYTES = 387_710_976L
        const val EXPECTED_SHA256 =
            "92dcbea108899e5d6e30d919b0744f90d9967e80c67a4ab5503ac16d54f62eb0"
        private val LITERTLM_MAGIC = "LITERTLM".toByteArray(Charsets.US_ASCII)

        fun formatMb(bytes: Long): String {
            val mb = bytes.toDouble() / (1024.0 * 1024.0)
            return "%.1f MB".format(mb)
        }
    }
}
