package com.example.snaptask.data.ai.assistant

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Debug
import android.os.ParcelFileDescriptor
import com.example.snaptask.data.local.ai.EmbeddingBinaryCodec
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.retrieval.universalembedder.UniversalEmbedder
import com.google.mediapipe.tasks.retrieval.universalembedder.UniversalEmbedderOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

/**
 * Abstraction for generating query embeddings so retrieval & ranking logic
 * can be benchmarked cleanly both with EmbeddingGemma 2 on Android and in JVM unit tests.
 */
interface QueryTextEmbedder {
    val isAvailable: Boolean
    suspend fun embedQuery(query: String): FloatArray?
}

data class ImageDimensions(
    val width: Int = 0,
    val height: Int = 0,
)

data class EmbedderPerformanceMetrics(
    val modelLoadMs: Long = 0L,
    val lastTextEmbedMs: Long = 0L,
    val lastImageEmbedMs: Long = 0L,
    val nativeHeapMb: Float = 0f,
    val isInitialized: Boolean = false,
)

/**
 * On-device multimodal embedding engine backed by Google DeepMind's EmbeddingGemma 2
 * Text-Vision 440M (`embeddinggemma-2-text-vision-440m.litertlm`, Apache 2.0) running via
 * MediaPipe Universal Embedder (`com.google.mediapipe:tasks-retrieval:1.3.0`) on LiteRT-LM.
 *
 * Maps natural-language queries, OCR text, and raw gallery photographs into a shared
 * 768-dimensional normalized vector space completely offline on-device.
 */
class MultimodalEmbedder(
    private val context: Context,
    private val modelDownloadManager: ModelDownloadManager,
) : QueryTextEmbedder, AutoCloseable {

    private val mutex = Mutex()

    @Volatile
    private var embedder: UniversalEmbedder? = null

    @Volatile
    private var openFd: ParcelFileDescriptor? = null

    @Volatile
    var lastInitError: String? = null
        private set

    @Volatile
    var metrics: EmbedderPerformanceMetrics = EmbedderPerformanceMetrics()
        private set

    override val isAvailable: Boolean
        get() = isAbiSupported() && modelDownloadManager.isModelReadySync()

    fun isAbiSupported(): Boolean {
        val supported = Build.SUPPORTED_ABIS ?: emptyArray()
        return supported.any { it == "arm64-v8a" || it == "x86_64" }
    }

    private suspend fun getOrCreateEmbedder(): UniversalEmbedder? = mutex.withLock {
        embedder?.let { return@withLock it }

        if (!isAbiSupported()) {
            lastInitError = "Device ABI (${Build.SUPPORTED_ABIS?.joinToString()}) does not support LiteRT-LM native libraries (requires arm64-v8a or x86_64)."
            return@withLock null
        }

        val modelFile = modelDownloadManager.getInstalledModelFile() ?: run {
            lastInitError = "EmbeddingGemma 2 model bundle is not downloaded yet."
            return@withLock null
        }

        val startNs = System.nanoTime()
        return try {
            val created = createEmbedderFromFile(modelFile)
            embedder = created
            lastInitError = null
            val loadMs = (System.nanoTime() - startNs) / 1_000_000L
            metrics = metrics.copy(
                modelLoadMs = loadMs,
                nativeHeapMb = currentNativeHeapMb(),
                isInitialized = true,
            )
            created
        } catch (e: Throwable) {
            lastInitError = "Failed to initialize EmbeddingGemma 2 runtime: ${e.localizedMessage ?: e.javaClass.simpleName}"
            null
        }
    }

    private fun createEmbedderFromFile(modelFile: File): UniversalEmbedder {
        val cachePath = File(context.cacheDir, "litert_embed_cache").apply { mkdirs() }.absolutePath
        // First try file descriptor (most reliable for app-private filesDir paths in MediaPipe BaseOptions)
        return try {
            val pfd = ParcelFileDescriptor.open(modelFile, ParcelFileDescriptor.MODE_READ_ONLY)
            openFd = pfd
            val baseOptions = BaseOptions.builder()
                .setModelAssetFileDescriptor(pfd.fd)
                .build()
            val options = UniversalEmbedderOptions.builder()
                .setBaseOptions(baseOptions)
                .setL2Normalize(true)
                .setCacheDir(cachePath)
                .build()
            UniversalEmbedder.createFromOptions(context.applicationContext, options)
        } catch (_: Throwable) {
            runCatching { openFd?.close() }
            openFd = null
            val baseOptions = BaseOptions.builder()
                .setModelAssetPath(modelFile.absolutePath)
                .build()
            val options = UniversalEmbedderOptions.builder()
                .setBaseOptions(baseOptions)
                .setL2Normalize(true)
                .setCacheDir(cachePath)
                .build()
            UniversalEmbedder.createFromOptions(context.applicationContext, options)
        }
    }

    override suspend fun embedQuery(query: String): FloatArray? = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext null
        val instance = getOrCreateEmbedder() ?: return@withContext null

        val prompt = QUERY_PROMPT_PREFIX + trimmed.take(512)
        val t0 = System.nanoTime()
        mutex.withLock {
            runCatching {
                val res = instance.embedText(prompt)
                val vec = res.embeddings().firstOrNull()?.floatEmbedding() ?: return@runCatching null
                val normalized = EmbeddingBinaryCodec.l2Normalize(vec)
                val elapsedMs = (System.nanoTime() - t0) / 1_000_000L
                metrics = metrics.copy(
                    lastTextEmbedMs = elapsedMs,
                    nativeHeapMb = currentNativeHeapMb(),
                )
                normalized
            }.getOrNull()
        }
    }

    suspend fun embedDocumentText(title: String?, content: String): FloatArray? = withContext(Dispatchers.IO) {
        val cleaned = content.trim()
        if (cleaned.isEmpty()) return@withContext null
        val instance = getOrCreateEmbedder() ?: return@withContext null

        val cleanTitle = title?.trim()?.takeIf { it.isNotEmpty() } ?: "none"
        val prompt = "title: $cleanTitle | text: ${cleaned.take(1800)}"
        val t0 = System.nanoTime()
        mutex.withLock {
            runCatching {
                val res = instance.embedText(prompt)
                val vec = res.embeddings().firstOrNull()?.floatEmbedding() ?: return@runCatching null
                val normalized = EmbeddingBinaryCodec.l2Normalize(vec)
                val elapsedMs = (System.nanoTime() - t0) / 1_000_000L
                metrics = metrics.copy(
                    lastTextEmbedMs = elapsedMs,
                    nativeHeapMb = currentNativeHeapMb(),
                )
                normalized
            }.getOrNull()
        }
    }

    suspend fun embedImageUri(imageUri: Uri): Pair<FloatArray?, ImageDimensions> = withContext(Dispatchers.IO) {
        val dims = readImageDimensions(imageUri)
        val instance = getOrCreateEmbedder() ?: return@withContext Pair(null, dims)

        val bitmap = decodeScaledBitmap(imageUri, MAX_VISION_EDGE_PX)
            ?: return@withContext Pair(null, dims)

        val t0 = System.nanoTime()
        try {
            val mpImage = BitmapImageBuilder(bitmap).build()
            val vec = mutex.withLock {
                runCatching {
                    val res = instance.embedImage(mpImage)
                    val raw = res.embeddings().firstOrNull()?.floatEmbedding() ?: return@runCatching null
                    EmbeddingBinaryCodec.l2Normalize(raw)
                }.getOrNull()
            }
            val elapsedMs = (System.nanoTime() - t0) / 1_000_000L
            metrics = metrics.copy(
                lastImageEmbedMs = elapsedMs,
                nativeHeapMb = currentNativeHeapMb(),
            )
            Pair(vec, dims)
        } finally {
            if (!bitmap.isRecycled) {
                bitmap.recycle()
            }
        }
    }

    fun readImageDimensions(uri: Uri): ImageDimensions {
        return runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            }
            ImageDimensions(
                width = opts.outWidth.coerceAtLeast(0),
                height = opts.outHeight.coerceAtLeast(0),
            )
        }.getOrDefault(ImageDimensions())
    }

    private fun decodeScaledBitmap(uri: Uri, maxEdge: Int): Bitmap? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sampleSize = 1
            val maxSide = max(bounds.outWidth, bounds.outHeight)
            while (maxSide / (sampleSize * 2) >= maxEdge) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return null

            val longest = max(raw.width, raw.height)
            if (longest <= maxEdge) {
                raw
            } else {
                val scale = maxEdge.toFloat() / longest.toFloat()
                val targetW = (raw.width * scale).toInt().coerceAtLeast(1)
                val targetH = (raw.height * scale).toInt().coerceAtLeast(1)
                val scaled = Bitmap.createScaledBitmap(raw, targetW, targetH, true)
                if (scaled != raw) raw.recycle()
                scaled
            }
        }.getOrNull()
    }

    private fun currentNativeHeapMb(): Float {
        return Debug.getNativeHeapAllocatedSize().toFloat() / (1024f * 1024f)
    }

    override fun close() {
        runCatching { embedder?.close() }
        embedder = null
        runCatching { openFd?.close() }
        openFd = null
        metrics = metrics.copy(isInitialized = false)
    }

    companion object {
        private const val MAX_VISION_EDGE_PX = 768
        // Official task prompt prefix from google/embeddinggemma-2 config_sentence_transformers.json
        const val QUERY_PROMPT_PREFIX = "task: search result | query: "
    }
}
