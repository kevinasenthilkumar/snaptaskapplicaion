package com.example.snaptask

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.snaptask.data.ai.LocalClassifier
import com.example.snaptask.data.ai.assistant.HybridRetrievalEngine
import com.example.snaptask.data.ai.assistant.ModelDownloadManager
import com.example.snaptask.data.ai.assistant.ModelDownloadState
import com.example.snaptask.data.ai.assistant.PhotoIndexManager
import com.example.snaptask.data.ai.assistant.QueryTextEmbedder
import com.example.snaptask.data.local.ai.AssistantIndexDatabase
import com.example.snaptask.data.local.ai.EmbeddingBinaryCodec
import com.example.snaptask.data.local.ai.IndexedPhotoEntity
import com.example.snaptask.data.local.ai.PhotoIndexingStatus
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.suspendCancellableCoroutine
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.coroutines.resume

@RunWith(AndroidJUnit4::class)
class AiPhotoAssistantInstrumentedTest {

    private lateinit var context: Context
    private lateinit var db: AssistantIndexDatabase

    @Before
    fun setup() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, AssistantIndexDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        LocalClassifier.ensureInitialized(context)
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun testModelDownloadManager_appPrivateStorageAndLicenses() {
        val mgr = ModelDownloadManager(context)
        val notices = mgr.loadLicenseNotices()
        assertTrue(notices.contains("EmbeddingGemma 2"))
        assertTrue(notices.contains("Apache License, Version 2.0"))
        assertTrue(mgr.state.value is ModelDownloadState.NotInstalled || mgr.state.value is ModelDownloadState.Ready || mgr.state.value is ModelDownloadState.Error)
    }

    @Test
    fun testRoomDatabaseOcrAndOfflineRetrievalOnAndroid() = runBlocking {
        val dao = db.indexedPhotoDao()
        val sampleVec = EmbeddingBinaryCodec.encodeFloatArray(
            EmbeddingBinaryCodec.l2Normalize(FloatArray(768) { if (it == 0) 1f else 0f })
        )

        // Render synthetic document bitmap and verify on-device ML Kit OCR + Classifier on Android OS
        val ticketBitmap = renderDocumentBitmap(
            listOf(
                "IRCTC e-Ticketing Service",
                "PNR: 4812093412",
                "Train: 12657 Mail Express",
                "From: Chennai To: Bangalore",
                "Seat: B3 / 24",
            )
        )
        val billBitmap = renderDocumentBitmap(
            listOf(
                "BESCOM Electricity Bill",
                "Consumer ID: 7822310",
                "Net Payable: Rs 850",
                "Units: 144 kWh",
            )
        )

        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val t0 = System.nanoTime()
        val ticketOcr = recognizeBitmapText(recognizer, ticketBitmap)
        val ocrMs = (System.nanoTime() - t0) / 1_000_000L
        val billOcr = recognizeBitmapText(recognizer, billBitmap)
        ticketBitmap.recycle()
        billBitmap.recycle()

        val ticketClass = LocalClassifier.classify(ticketOcr, "ticket.png", context)
        val billClass = LocalClassifier.classify(billOcr, "bill.png", context)

        dao.upsertAll(
            listOf(
                IndexedPhotoEntity(
                    imageId = 1L,
                    contentUri = "content://test/ticket_blr.png",
                    displayName = "ticket_blr.png",
                    mimeType = "image/png",
                    width = 900,
                    height = 500,
                    capturedAtMs = System.currentTimeMillis(),
                    sizeBytes = 12_000L,
                    contentFingerprint = "12000_1",
                    ocrText = ticketOcr,
                    predictedCategory = ticketClass.category,
                    categoryConfidence = ticketClass.confidence,
                    extractedTitle = ticketClass.title,
                    extractedLocation = PhotoIndexManager.extractLocationFromOcr(ticketOcr),
                    textEmbedding = sampleVec,
                    imageEmbedding = sampleVec,
                    embeddingDim = 768,
                    indexingStatus = PhotoIndexingStatus.INDEXED.name,
                    lastIndexedAtMs = System.currentTimeMillis(),
                ),
                IndexedPhotoEntity(
                    imageId = 2L,
                    contentUri = "content://test/bescom_850.png",
                    displayName = "bescom_850.png",
                    mimeType = "image/png",
                    width = 900,
                    height = 500,
                    capturedAtMs = System.currentTimeMillis(),
                    sizeBytes = 11_000L,
                    contentFingerprint = "11000_1",
                    ocrText = billOcr,
                    predictedCategory = billClass.category,
                    categoryConfidence = billClass.confidence,
                    extractedTitle = billClass.title,
                    extractedAmount = PhotoIndexManager.extractPrimaryAmount(billOcr),
                    textEmbedding = null,
                    imageEmbedding = null,
                    embeddingDim = 0,
                    indexingStatus = PhotoIndexingStatus.INDEXED.name,
                    lastIndexedAtMs = System.currentTimeMillis(),
                ),
            )
        )

        val stored = dao.getIndexedSnapshot()
        assertEquals(2, stored.size)
        assertEquals(768, EmbeddingBinaryCodec.decodeFloatArray(stored.first { it.imageId == 1L }.imageEmbedding)?.size)

        // Offline search (no multimodal model needed for document OCR retrieval)
        val offlineEmbedder = object : QueryTextEmbedder {
            override val isAvailable: Boolean = false
            override suspend fun embedQuery(query: String): FloatArray? = null
        }
        val engine = HybridRetrievalEngine(offlineEmbedder)

        val trainRes = engine.search("Show my train ticket to Bangalore", stored)
        assertTrue(trainRes.results.isNotEmpty())
        assertEquals(1L, trainRes.results.first().entity.imageId)

        val billRes = engine.search("Electricity bill for 850 rupees", stored)
        assertTrue(billRes.results.isNotEmpty())
        assertEquals(2L, billRes.results.first().entity.imageId)

        println(
            "ANDROID_EMULATOR_METRICS mlkitOcrMs=$ocrMs " +
                "trainSearchMs=${trainRes.searchLatencyMs} billSearchMs=${billRes.searchLatencyMs} " +
                "ticketOcrLen=${ticketOcr.length} billCat=${billClass.category}"
        )
    }

    private suspend fun recognizeBitmapText(
        recognizer: com.google.mlkit.vision.text.TextRecognizer,
        bitmap: Bitmap,
    ): String = suspendCancellableCoroutine { cont ->
        recognizer.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { cont.resume(it.text) }
            .addOnFailureListener { cont.resume("") }
    }

    private fun renderDocumentBitmap(lines: List<String>): Bitmap {
        val bmp = Bitmap.createBitmap(900, 500, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 36f
        }
        var y = 70f
        for (line in lines) {
            canvas.drawText(line, 40f, y, paint)
            y += 68f
        }
        return bmp
    }
}
