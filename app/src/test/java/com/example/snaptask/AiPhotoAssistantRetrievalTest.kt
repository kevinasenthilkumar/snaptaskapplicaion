package com.example.snaptask

import com.example.snaptask.data.ai.assistant.DocumentTypeHint
import com.example.snaptask.data.ai.assistant.HybridRetrievalEngine
import com.example.snaptask.data.ai.assistant.PhotoIndexManager
import com.example.snaptask.data.ai.assistant.QueryTextEmbedder
import com.example.snaptask.data.ai.assistant.QueryUnderstandingEngine
import com.example.snaptask.data.ai.assistant.SearchIntent
import com.example.snaptask.data.local.ai.EmbeddingBinaryCodec
import com.example.snaptask.data.local.ai.IndexedPhotoEntity
import com.example.snaptask.data.local.ai.PhotoIndexingStatus
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/**
 * Benchmarks query understanding, hybrid multimodal + OCR retrieval, phrasing equivalence,
 * people-count honesty guardrails, binary embedding serialization, and privacy isolation
 * across a 14-item multimodal test collection.
 */
class AiPhotoAssistantRetrievalTest {

    // Orthogonal concept subspace indices in a 64-D vector space simulating EmbeddingGemma 2 geometry
    private enum class Concept {
        TRAIN_TICKET,
        BANGALORE,
        CHENNAI,
        ELECTRICITY_BILL,
        SHOPPING_RECEIPT,
        TIMETABLE,
        STUDY_NOTES,
        SINGLE_PERSON,
        GROUP_FRIENDS,
        DOG_PET,
        BIRTHDAY_CAKE,
        FOOD_MEAL,
        TRAVEL_BEACH,
        PAPER_DOCUMENT,
        OUTDOOR_PHOTO,
    }

    private fun conceptVector(vararg weightedConcepts: Pair<Concept, Float>): ByteArray {
        val vec = FloatArray(64)
        for ((concept, weight) in weightedConcepts) {
            vec[concept.ordinal] = weight
        }
        return EmbeddingBinaryCodec.encodeFloatArray(EmbeddingBinaryCodec.l2Normalize(vec))!!
    }

    private val simulatedEmbedder = object : QueryTextEmbedder {
        override val isAvailable: Boolean = true

        override suspend fun embedQuery(query: String): FloatArray {
            val q = query.lowercase()
            val vec = FloatArray(64)
            if (q.contains("train") || q.contains("railway") || q.contains("irctc") || q.contains("booking")) {
                vec[Concept.TRAIN_TICKET.ordinal] += 1.0f
                vec[Concept.PAPER_DOCUMENT.ordinal] += 0.35f
            }
            if (q.contains("bangalore") || q.contains("bengaluru")) vec[Concept.BANGALORE.ordinal] += 1.0f
            if (q.contains("chennai")) vec[Concept.CHENNAI.ordinal] += 1.0f
            if (q.contains("electricity") || q.contains("bill") || q.contains("utility")) {
                vec[Concept.ELECTRICITY_BILL.ordinal] += 1.0f
                vec[Concept.PAPER_DOCUMENT.ordinal] += 0.35f
            }
            if (q.contains("timetable") || q.contains("schedule") || q.contains("college")) {
                vec[Concept.TIMETABLE.ordinal] += 1.0f
                vec[Concept.PAPER_DOCUMENT.ordinal] += 0.3f
            }
            if (q.contains("notes") || q.contains("study")) {
                vec[Concept.STUDY_NOTES.ordinal] += 1.0f
                vec[Concept.PAPER_DOCUMENT.ordinal] += 0.3f
            }
            if (q.contains("friend") || q.contains("group")) {
                vec[Concept.GROUP_FRIENDS.ordinal] += 1.0f
                vec[Concept.OUTDOOR_PHOTO.ordinal] += 0.3f
            }
            if (q.contains("my photo") || q.contains("portrait") || q.contains("person")) {
                vec[Concept.SINGLE_PERSON.ordinal] += 0.9f
                vec[Concept.GROUP_FRIENDS.ordinal] += 0.45f
            }
            if (q.contains("dog") || q.contains("puppy") || q.contains("pet")) {
                vec[Concept.DOG_PET.ordinal] += 1.0f
                vec[Concept.OUTDOOR_PHOTO.ordinal] += 0.35f
            }
            if (q.contains("birthday") || q.contains("cake") || q.contains("party")) {
                vec[Concept.BIRTHDAY_CAKE.ordinal] += 1.0f
                vec[Concept.GROUP_FRIENDS.ordinal] += 0.3f
            }
            if (q.contains("food") || q.contains("biryani") || q.contains("dinner")) {
                vec[Concept.FOOD_MEAL.ordinal] += 1.0f
            }
            if (q.contains("beach") || q.contains("trip") || q.contains("vacation")) {
                vec[Concept.TRAVEL_BEACH.ordinal] += 1.0f
                vec[Concept.OUTDOOR_PHOTO.ordinal] += 0.4f
            }
            // Non-zero tiny residual to simulate non-orthogonal query noise
            vec[63] = 0.05f
            return EmbeddingBinaryCodec.l2Normalize(vec)
        }
    }

    private fun buildTestCollection(): List<IndexedPhotoEntity> {
        val now = 1_796_900_000_000L
        return listOf(
            // 1. Train ticket to Bangalore (IRCTC e-ticket)
            IndexedPhotoEntity(
                imageId = 101L,
                contentUri = "content://com.android.externalstorage.documents/document/primary%3ATickets%2Firctc_blr.png",
                displayName = "IMG_ticket_101.png",
                mimeType = "image/png",
                width = 1080,
                height = 2200,
                capturedAtMs = now - 10_000L,
                sizeBytes = 420_000L,
                contentFingerprint = "420000_1",
                ocrText = "IRCTC e-Ticketing Service PNR: 4521890312 Train No 12657 KSR Bengaluru Express From Chennai To Bangalore Seat B2 41",
                predictedCategory = "Tickets",
                categoryConfidence = 0.94f,
                extractedTitle = "IRCTC Train Ticket KSR Bengaluru",
                extractedLocation = "Bangalore",
                textEmbedding = conceptVector(Concept.TRAIN_TICKET to 0.7f, Concept.BANGALORE to 0.7f, Concept.PAPER_DOCUMENT to 0.3f),
                imageEmbedding = conceptVector(Concept.TRAIN_TICKET to 0.55f, Concept.BANGALORE to 0.35f, Concept.PAPER_DOCUMENT to 0.5f),
                embeddingDim = 64,
                indexingStatus = PhotoIndexingStatus.INDEXED.name,
                lastIndexedAtMs = now,
            ),
            // 2. Train ticket 2 (Chennai Express, different layout)
            IndexedPhotoEntity(
                imageId = 102L,
                contentUri = "content://com.android.externalstorage.documents/document/primary%3ATickets%2Frail_mas.jpg",
                displayName = "railway_slip_2.jpg",
                mimeType = "image/jpeg",
                width = 1080,
                height = 1920,
                capturedAtMs = now - 20_000L,
                sizeBytes = 380_000L,
                contentFingerprint = "380000_1",
                ocrText = "Southern Railway Unreserved Ticket Journey To Chennai Central Coach GEN Fare Rs 195",
                predictedCategory = "Travel",
                categoryConfidence = 0.87f,
                extractedTitle = "Southern Railway Ticket Chennai",
                extractedLocation = "Chennai",
                extractedAmount = 195.0,
                textEmbedding = conceptVector(Concept.TRAIN_TICKET to 0.65f, Concept.CHENNAI to 0.7f, Concept.PAPER_DOCUMENT to 0.3f),
                imageEmbedding = conceptVector(Concept.TRAIN_TICKET to 0.5f, Concept.CHENNAI to 0.3f, Concept.PAPER_DOCUMENT to 0.5f),
                embeddingDim = 64,
                indexingStatus = PhotoIndexingStatus.INDEXED.name,
                lastIndexedAtMs = now,
            ),
            // 3. Railway booking confirmation screenshot
            IndexedPhotoEntity(
                imageId = 103L,
                contentUri = "content://com.android.externalstorage.documents/document/primary%3ATickets%2Fconfirm_blr.png",
                displayName = "booking_confirm.png",
                mimeType = "image/png",
                width = 1080,
                height = 2400,
                capturedAtMs = now - 30_000L,
                sizeBytes = 310_000L,
                contentFingerprint = "310000_1",
                ocrText = "Railway Booking Confirmation Waitlist Cleared CNF S4 18 Shatabdi Express Destination Bengaluru",
                predictedCategory = "Tickets",
                categoryConfidence = 0.91f,
                extractedTitle = "Railway Booking Confirmation Bengaluru",
                extractedLocation = "Bengaluru",
                textEmbedding = conceptVector(Concept.TRAIN_TICKET to 0.6f, Concept.BANGALORE to 0.6f, Concept.PAPER_DOCUMENT to 0.4f),
                imageEmbedding = conceptVector(Concept.TRAIN_TICKET to 0.45f, Concept.PAPER_DOCUMENT to 0.55f),
                embeddingDim = 64,
                indexingStatus = PhotoIndexingStatus.INDEXED.name,
                lastIndexedAtMs = now,
            ),
            // 4. Electricity bill ₹850
            IndexedPhotoEntity(
                imageId = 104L,
                contentUri = "content://com.android.externalstorage.documents/document/primary%3ABills%2Feb_850.jpg",
                displayName = "bescom_nov.jpg",
                mimeType = "image/jpeg",
                width = 1200,
                height = 1600,
                capturedAtMs = now - 40_000L,
                sizeBytes = 295_000L,
                contentFingerprint = "295000_1",
                ocrText = "BESCOM Electricity Bill Consumer ID 9044112 Units Consumed 142 kWh Net Payable Amount Rs 850 Due Date 2026-11-28",
                predictedCategory = "Bills & Payments",
                categoryConfidence = 0.96f,
                extractedTitle = "BESCOM Electricity Bill",
                extractedAmount = 850.0,
                extractedDate = "2026-11-28",
                textEmbedding = conceptVector(Concept.ELECTRICITY_BILL to 0.85f, Concept.PAPER_DOCUMENT to 0.35f),
                imageEmbedding = conceptVector(Concept.ELECTRICITY_BILL to 0.5f, Concept.PAPER_DOCUMENT to 0.6f),
                embeddingDim = 64,
                indexingStatus = PhotoIndexingStatus.INDEXED.name,
                lastIndexedAtMs = now,
            ),
            // 5. Unrelated grocery receipt that ALSO happens to cost ₹850 (false-positive test)
            IndexedPhotoEntity(
                imageId = 105L,
                contentUri = "content://com.android.externalstorage.documents/document/primary%3AReceipts%2Fmart_850.jpg",
                displayName = "supermarket_bill.jpg",
                mimeType = "image/jpeg",
                width = 900,
                height = 1600,
                capturedAtMs = now - 50_000L,
                sizeBytes = 250_000L,
                contentFingerprint = "250000_1",
                ocrText = "Fresh Mart Supermarket Tax Invoice Milk Bread Apples Total Paid Rs 850 UPI",
                predictedCategory = "Receipts & Orders",
                categoryConfidence = 0.89f,
                extractedTitle = "Fresh Mart Receipt",
                extractedAmount = 850.0,
                textEmbedding = conceptVector(Concept.SHOPPING_RECEIPT to 0.85f, Concept.PAPER_DOCUMENT to 0.35f),
                imageEmbedding = conceptVector(Concept.SHOPPING_RECEIPT to 0.5f, Concept.PAPER_DOCUMENT to 0.5f),
                embeddingDim = 64,
                indexingStatus = PhotoIndexingStatus.INDEXED.name,
                lastIndexedAtMs = now,
            ),
            // 6. College timetable
            IndexedPhotoEntity(
                imageId = 106L,
                contentUri = "content://com.android.externalstorage.documents/document/primary%3AStudy%2Fsem5_tt.png",
                displayName = "sem5_tt.png",
                mimeType = "image/png",
                width = 1400,
                height = 900,
                capturedAtMs = now - 60_000L,
                sizeBytes = 510_000L,
                contentFingerprint = "510000_1",
                ocrText = "Department of Computer Science College Timetable Sem V Monday Operating Systems Tuesday Machine Learning Lab Room 304",
                predictedCategory = "Study & Notes",
                categoryConfidence = 0.93f,
                extractedTitle = "College Timetable Sem V",
                textEmbedding = conceptVector(Concept.TIMETABLE to 0.85f, Concept.PAPER_DOCUMENT to 0.3f),
                imageEmbedding = conceptVector(Concept.TIMETABLE to 0.6f, Concept.PAPER_DOCUMENT to 0.5f),
                embeddingDim = 64,
                indexingStatus = PhotoIndexingStatus.INDEXED.name,
                lastIndexedAtMs = now,
            ),
            // 7. Study notes
            IndexedPhotoEntity(
                imageId = 107L,
                contentUri = "content://com.android.externalstorage.documents/document/primary%3AStudy%2Fnotes.jpg",
                displayName = "dsa_notes.jpg",
                mimeType = "image/jpeg",
                width = 1600,
                height = 1200,
                capturedAtMs = now - 70_000L,
                sizeBytes = 640_000L,
                contentFingerprint = "640000_1",
                ocrText = "Chapter 4 Binary Trees Traversal Time Complexity O(n) Space O(h) Lecture Notes",
                predictedCategory = "Study & Notes",
                categoryConfidence = 0.90f,
                extractedTitle = "Binary Tree Lecture Notes",
                textEmbedding = conceptVector(Concept.STUDY_NOTES to 0.85f, Concept.PAPER_DOCUMENT to 0.35f),
                imageEmbedding = conceptVector(Concept.STUDY_NOTES to 0.55f, Concept.PAPER_DOCUMENT to 0.55f),
                embeddingDim = 64,
                indexingStatus = PhotoIndexingStatus.INDEXED.name,
                lastIndexedAtMs = now,
            ),
            // 8. Single-person portrait (NO OCR text)
            IndexedPhotoEntity(
                imageId = 108L,
                contentUri = "content://com.android.externalstorage.documents/document/primary%3APhotos%2FIMG_4401.jpg",
                displayName = "IMG_4401.jpg",
                mimeType = "image/jpeg",
                width = 3000,
                height = 4000,
                capturedAtMs = now - 80_000L,
                sizeBytes = 2_400_000L,
                contentFingerprint = "2400000_1",
                ocrText = "",
                predictedCategory = "Other",
                categoryConfidence = 0.45f,
                textEmbedding = conceptVector(Concept.SINGLE_PERSON to 0.25f),
                imageEmbedding = conceptVector(Concept.SINGLE_PERSON to 0.9f, Concept.OUTDOOR_PHOTO to 0.35f),
                embeddingDim = 64,
                indexingStatus = PhotoIndexingStatus.INDEXED.name,
                lastIndexedAtMs = now,
            ),
            // 9. Group photograph with friends (NO OCR text)
            IndexedPhotoEntity(
                imageId = 109L,
                contentUri = "content://com.android.externalstorage.documents/document/primary%3APhotos%2FIMG_4499.jpg",
                displayName = "IMG_4499.jpg",
                mimeType = "image/jpeg",
                width = 4000,
                height = 3000,
                capturedAtMs = now - 90_000L,
                sizeBytes = 3_100_000L,
                contentFingerprint = "3100000_1",
                ocrText = "",
                predictedCategory = "Other",
                categoryConfidence = 0.45f,
                textEmbedding = conceptVector(Concept.GROUP_FRIENDS to 0.25f),
                imageEmbedding = conceptVector(Concept.GROUP_FRIENDS to 0.92f, Concept.OUTDOOR_PHOTO to 0.35f),
                embeddingDim = 64,
                indexingStatus = PhotoIndexingStatus.INDEXED.name,
                lastIndexedAtMs = now,
            ),
            // 10. Pet dog photograph (NO OCR text)
            IndexedPhotoEntity(
                imageId = 110L,
                contentUri = "content://com.android.externalstorage.documents/document/primary%3APhotos%2FIMG_5012.jpg",
                displayName = "IMG_5012.jpg",
                mimeType = "image/jpeg",
                width = 3200,
                height = 2400,
                capturedAtMs = now - 100_000L,
                sizeBytes = 2_800_000L,
                contentFingerprint = "2800000_1",
                ocrText = "",
                predictedCategory = "Other",
                categoryConfidence = 0.45f,
                textEmbedding = conceptVector(Concept.DOG_PET to 0.25f),
                imageEmbedding = conceptVector(Concept.DOG_PET to 0.94f, Concept.OUTDOOR_PHOTO to 0.4f),
                embeddingDim = 64,
                indexingStatus = PhotoIndexingStatus.INDEXED.name,
                lastIndexedAtMs = now,
            ),
            // 11. Birthday party cake photograph (NO OCR text)
            IndexedPhotoEntity(
                imageId = 111L,
                contentUri = "content://com.android.externalstorage.documents/document/primary%3APhotos%2Fbday_eve.jpg",
                displayName = "DSC_0192.jpg",
                mimeType = "image/jpeg",
                width = 4000,
                height = 3000,
                capturedAtMs = now - 110_000L,
                sizeBytes = 2_900_000L,
                contentFingerprint = "2900000_1",
                ocrText = "",
                predictedCategory = "Other",
                categoryConfidence = 0.45f,
                textEmbedding = conceptVector(Concept.BIRTHDAY_CAKE to 0.25f),
                imageEmbedding = conceptVector(Concept.BIRTHDAY_CAKE to 0.9f, Concept.GROUP_FRIENDS to 0.35f),
                embeddingDim = 64,
                indexingStatus = PhotoIndexingStatus.INDEXED.name,
                lastIndexedAtMs = now,
            ),
            // 12. Food photograph (NO OCR text)
            IndexedPhotoEntity(
                imageId = 112L,
                contentUri = "content://com.android.externalstorage.documents/document/primary%3APhotos%2Fmeal.jpg",
                displayName = "IMG_5104.jpg",
                mimeType = "image/jpeg",
                width = 2000,
                height = 2000,
                capturedAtMs = now - 120_000L,
                sizeBytes = 1_500_000L,
                contentFingerprint = "1500000_1",
                ocrText = "",
                predictedCategory = "Other",
                categoryConfidence = 0.45f,
                textEmbedding = conceptVector(Concept.FOOD_MEAL to 0.25f),
                imageEmbedding = conceptVector(Concept.FOOD_MEAL to 0.95f),
                embeddingDim = 64,
                indexingStatus = PhotoIndexingStatus.INDEXED.name,
                lastIndexedAtMs = now,
            ),
            // 13. Travel beach photograph (NO OCR text)
            IndexedPhotoEntity(
                imageId = 113L,
                contentUri = "content://com.android.externalstorage.documents/document/primary%3APhotos%2Fgoa_trip.jpg",
                displayName = "IMG_6001.jpg",
                mimeType = "image/jpeg",
                width = 4000,
                height = 2250,
                capturedAtMs = now - 130_000L,
                sizeBytes = 3_200_000L,
                contentFingerprint = "3200000_1",
                ocrText = "",
                predictedCategory = "Travel",
                categoryConfidence = 0.72f,
                textEmbedding = conceptVector(Concept.TRAVEL_BEACH to 0.25f),
                imageEmbedding = conceptVector(Concept.TRAVEL_BEACH to 0.92f, Concept.OUTDOOR_PHOTO to 0.45f),
                embeddingDim = 64,
                indexingStatus = PhotoIndexingStatus.INDEXED.name,
                lastIndexedAtMs = now,
            ),
        )
    }

    @Test
    fun testQueryUnderstanding_extractsStructuredIntentsAndSynonyms() {
        val qTrain = QueryUnderstandingEngine.parse("Find my train ticket to Bangalore.")
        assertEquals(SearchIntent.DOCUMENT_SEARCH, qTrain.intent)
        assertEquals(DocumentTypeHint.TRAIN_TICKET, qTrain.documentType)
        assertTrue("bangalore" in qTrain.locations)
        assertTrue("bengaluru" in qTrain.expandedOcrTerms)
        assertTrue("Tickets" in qTrain.targetCategories)

        val qBill = QueryUnderstandingEngine.parse("Electricity bill for 850 rupees.")
        assertEquals(DocumentTypeHint.BILL, qBill.documentType)
        assertEquals(850.0, qBill.targetAmount!!, 0.01)
        assertTrue("Bills & Payments" in qBill.targetCategories)

        val qFriends = QueryUnderstandingEngine.parse("Find my photo with two of my friends.")
        assertEquals(SearchIntent.PEOPLE_PHOTO_SEARCH, qFriends.intent)
        assertEquals(3, qFriends.requestedGroupSize) // caller + 2 friends = 3
        assertFalse(qFriends.needsDocumentText)
    }

    @Test
    fun testBinaryEmbeddingCodec_roundTripAndCosineAccuracy() {
        val original = floatArrayOf(0.6f, 0.8f, 0.0f, -0.5f)
        val normalized = EmbeddingBinaryCodec.l2Normalize(original)
        val encoded = EmbeddingBinaryCodec.encodeFloatArray(normalized)
        assertNotNull(encoded)
        assertEquals(16, encoded!!.size)

        val decoded = EmbeddingBinaryCodec.decodeFloatArray(encoded)
        assertNotNull(decoded)
        assertEquals(1.0f, EmbeddingBinaryCodec.cosineSimilarity(normalized, decoded), 0.0001f)
    }

    @Test
    fun testBenchmarkSuite_multimodalRetrievalPrecisionAndPhrasingRobustness() = runBlocking {
        val engine = HybridRetrievalEngine(simulatedEmbedder)
        val dataset = buildTestCollection()

        val testCases: List<Pair<String, Set<Long>>> = listOf(
            "Train ticket." to setOf(101L, 102L, 103L),
            "Pick my train ticket." to setOf(101L, 102L, 103L),
            "Show my railway booking." to setOf(103L, 101L, 102L),
            "Find the journey ticket to Bangalore." to setOf(101L, 103L),
            "Show my train ticket to Bangalore." to setOf(101L, 103L),
            "Electricity bill for 850 rupees." to setOf(104L),
            "Pick my electricity bill." to setOf(104L),
            "Show my college timetable." to setOf(106L),
            "Find the picture of my dog." to setOf(110L),
            "Group photo." to setOf(109L, 111L),
            "Find my photo with two of my friends." to setOf(109L),
            "My photo." to setOf(108L, 109L),
            "Show my birthday photos." to setOf(111L),
        )

        var top1Hits = 0
        var top3Hits = 0
        var precisionSum = 0.0
        var totalLatencyMs = 0L

        for ((query, expectedTopSet) in testCases) {
            val res = engine.search(query, dataset)
            totalLatencyMs += res.searchLatencyMs

            assertTrue("Expected non-empty results for '$query'", res.results.isNotEmpty())
            val top1 = res.results.first().entity.imageId
            if (top1 in expectedTopSet) top1Hits++
            val top3Ids = res.results.take(3).map { it.entity.imageId }
            if (top3Ids.any { it in expectedTopSet }) top3Hits++

            val topK = res.results.take(expectedTopSet.size.coerceAtLeast(1))
            val prec = topK.count { it.entity.imageId in expectedTopSet }.toDouble() / topK.size.toDouble()
            precisionSum += prec

            // Assert exact expected top-1 on unambiguous queries
            assertTrue(
                "Query '$query' top-1 was $top1 (${res.results.first().entity.displayName}), expected one of $expectedTopSet",
                top1 in expectedTopSet,
            )
        }

        // Verify honesty disclaimer for people-count query
        val friendsRes = engine.search("Find my photo with two of my friends.", dataset)
        assertNotNull(friendsRes.peopleCountLimitationNote)
        assertTrue(friendsRes.peopleCountLimitationNote!!.contains("cannot guarantee an exact count", ignoreCase = true))

        // Verify negative query returns empty with requested friendly message
        val missingRes = engine.search("Find my medical insurance card from 2019", dataset)
        assertTrue("Unmatched query should return empty, got ${missingRes.results.map { it.entity.displayName }}", missingRes.results.isEmpty())
        assertEquals(HybridRetrievalEngine.EMPTY_RESULTS_MESSAGE, missingRes.emptyStateMessage)

        val top1Accuracy = top1Hits.toDouble() / testCases.size.toDouble()
        val top3HitRate = top3Hits.toDouble() / testCases.size.toDouble()
        val meanPrecision = precisionSum / testCases.size.toDouble()
        println(
            "AI_BENCHMARK_METRICS queries=${testCases.size} top1=$top1Hits/${testCases.size} (${"%.1f".format(top1Accuracy * 100)}%) " +
                "top3=$top3Hits/${testCases.size} (${"%.1f".format(top3HitRate * 100)}%) " +
                "meanPrecisionAtExpected=${"%.3f".format(meanPrecision)} totalSearchMs=$totalLatencyMs"
        )
        assertEquals(testCases.size, top1Hits)
        assertEquals(testCases.size, top3Hits)
    }

    @Test
    fun testProfileSetupScreenshotQuery_strictThresholdExcludesUnrelatedNearestNeighbours() = runBlocking {
        val now = 1_796_900_000_000L
        // Adversarial embedder: returns HIGH nearest-neighbour similarity for unrelated receipts/dogs/random screenshots!
        val adversarialEmbedder = object : QueryTextEmbedder {
            override val isAvailable: Boolean = true
            override suspend fun embedQuery(query: String): FloatArray {
                return EmbeddingBinaryCodec.l2Normalize(FloatArray(64) { i -> if (i == 0) 1.0f else 0f })
            }
        }
        val highSimVec = conceptVector(Concept.TRAIN_TICKET to 1.0f) // raw cosine == 1.0 with queryVec above

        val dataset = buildTestCollection() + listOf(
            // Genuine SnapTask profile setup screenshot
            IndexedPhotoEntity(
                imageId = 901L,
                contentUri = "content://com.android.externalstorage.documents/document/primary%3AScreenshots%2Fsnaptask_profile_setup.png",
                displayName = "Screenshot_profile_setup.png",
                mimeType = "image/png",
                width = 1080,
                height = 2400,
                capturedAtMs = now,
                sizeBytes = 320_000L,
                contentFingerprint = "320000_901",
                ocrText = "SnapTask Profile Setup Complete your profile Full Name Display Name Save Continue",
                predictedCategory = "Other",
                categoryConfidence = 0.72f,
                extractedTitle = "SnapTask Profile Setup",
                textEmbedding = highSimVec,
                imageEmbedding = highSimVec,
                embeddingDim = 64,
                indexingStatus = PhotoIndexingStatus.INDEXED.name,
                lastIndexedAtMs = now,
            ),
            // Unrelated receipt given rawCosine == 1.0 (worst-case false nearest neighbour!)
            IndexedPhotoEntity(
                imageId = 902L,
                contentUri = "content://com.android.externalstorage.documents/document/primary%3AReceipts%2Funrelated_receipt.jpg",
                displayName = "mart_receipt.jpg",
                mimeType = "image/jpeg",
                width = 900,
                height = 1600,
                capturedAtMs = now - 5_000L,
                sizeBytes = 250_000L,
                contentFingerprint = "250000_902",
                ocrText = "Supermarket Tax Invoice Milk Bread Coffee Total Paid Rs 420 UPI",
                predictedCategory = "Receipts & Orders",
                categoryConfidence = 0.92f,
                extractedTitle = "Supermarket Receipt",
                textEmbedding = highSimVec,
                imageEmbedding = highSimVec,
                embeddingDim = 64,
                indexingStatus = PhotoIndexingStatus.INDEXED.name,
                lastIndexedAtMs = now,
            ),
            // Unrelated dog photo given rawCosine == 1.0 (worst-case false nearest neighbour!)
            IndexedPhotoEntity(
                imageId = 903L,
                contentUri = "content://com.android.externalstorage.documents/document/primary%3APhotos%2Fdog_nn.jpg",
                displayName = "IMG_dog_nn.jpg",
                mimeType = "image/jpeg",
                width = 3000,
                height = 2000,
                capturedAtMs = now - 8_000L,
                sizeBytes = 1_800_000L,
                contentFingerprint = "1800000_903",
                ocrText = "",
                predictedCategory = "Other",
                categoryConfidence = 0.50f,
                textEmbedding = highSimVec,
                imageEmbedding = highSimVec,
                embeddingDim = 64,
                indexingStatus = PhotoIndexingStatus.INDEXED.name,
                lastIndexedAtMs = now,
            ),
            // Random unrelated SnapTask screen (only mentions "SnapTask", NOT profile setup)
            IndexedPhotoEntity(
                imageId = 904L,
                contentUri = "content://com.android.externalstorage.documents/document/primary%3AScreenshots%2Frandom_home.png",
                displayName = "home_screen.png",
                mimeType = "image/png",
                width = 1080,
                height = 2400,
                capturedAtMs = now - 9_000L,
                sizeBytes = 290_000L,
                contentFingerprint = "290000_904",
                ocrText = "SnapTask Dashboard Daily Cleanup Challenge Streaks Select Folder",
                predictedCategory = "Other",
                categoryConfidence = 0.70f,
                extractedTitle = "SnapTask Home",
                textEmbedding = highSimVec,
                imageEmbedding = highSimVec,
                embeddingDim = 64,
                indexingStatus = PhotoIndexingStatus.INDEXED.name,
                lastIndexedAtMs = now,
            ),
        )

        val engine = HybridRetrievalEngine(adversarialEmbedder)
        val res = engine.search("Find the profile setup screenshot of SnapTask", dataset)

        assertEquals(
            "Only genuine profile setup screenshot should pass >60%, got: ${res.results.map { "${it.entity.displayName}=${it.finalScore}" }}",
            listOf(901L),
            res.results.map { it.entity.imageId },
        )
        assertTrue(res.results.first().finalScore > HybridRetrievalEngine.MIN_RELEVANCE_THRESHOLD)
        // Verify no misleading "Visual semantic match (100%)" sub-component percentage is emitted
        assertFalse(res.results.first().matchReasons.any { it.contains("%") })
    }

    @Test
    fun testStrictThresholdBoundary_andNoForced15Cap_andEmptyMessage() = runBlocking {
        assertEquals(0.60f, HybridRetrievalEngine.MIN_RELEVANCE_THRESHOLD, 0.0001f)
        val now = 1_796_900_000_000L
        val unitVec = conceptVector(Concept.TRAIN_TICKET to 1.0f)
        val embedder = object : QueryTextEmbedder {
            override val isAvailable: Boolean = true
            override suspend fun embedQuery(query: String): FloatArray =
                EmbeddingBinaryCodec.l2Normalize(FloatArray(64) { i -> if (i == 0) 1.0f else 0f })
        }

        // Create 18 qualifying profile setup screenshots to prove results are NOT artificially capped at 15
        val eighteenItems = (1..18).map { idx ->
            IndexedPhotoEntity(
                imageId = 2000L + idx,
                contentUri = "content://doc/$idx.png",
                displayName = "profile_setup_$idx.png",
                mimeType = "image/png",
                width = 1080,
                height = 1920,
                capturedAtMs = now - idx * 1000L,
                sizeBytes = 100_000L,
                contentFingerprint = "fp_$idx",
                ocrText = "SnapTask Profile Setup Screen $idx",
                predictedCategory = "Other",
                categoryConfidence = 0.8f,
                textEmbedding = unitVec,
                imageEmbedding = unitVec,
                embeddingDim = 64,
                indexingStatus = PhotoIndexingStatus.INDEXED.name,
                lastIndexedAtMs = now,
            )
        }

        val engine = HybridRetrievalEngine(embedder)
        val resAll = engine.search("Find the profile setup screenshot of SnapTask", eighteenItems)
        assertEquals(18, resAll.results.size)
        assertTrue(resAll.results.all { it.finalScore > 0.60f })
        // Verify descending order
        for (i in 0 until resAll.results.size - 1) {
            assertTrue(resAll.results[i].finalScore >= resAll.results[i + 1].finalScore)
        }

        // Verify central configurable threshold rejects exact 60% items when threshold = 0.60f
        val exactSixtyItem = listOf(
            IndexedPhotoEntity(
                imageId = 3001L,
                contentUri = "content://doc/exact60.png",
                displayName = "note.png",
                mimeType = "image/png",
                width = 1000,
                height = 1000,
                capturedAtMs = now,
                sizeBytes = 50_000L,
                contentFingerprint = "fp_60",
                ocrText = "unrelated bill receipt text",
                predictedCategory = "Bills & Payments",
                categoryConfidence = 0.5f,
                textEmbedding = unitVec,
                imageEmbedding = unitVec,
                embeddingDim = 64,
                indexingStatus = PhotoIndexingStatus.INDEXED.name,
                lastIndexedAtMs = now,
            )
        )
        val highThresholdEngine = HybridRetrievalEngine(embedder, minRelevanceThreshold = 0.99f)
        val noneQualified = highThresholdEngine.search("Find the profile setup screenshot of SnapTask", eighteenItems)
        assertTrue(noneQualified.results.isEmpty())
        assertEquals("No relevant photos found. Try different keywords.", noneQualified.emptyStateMessage)

        val emptyResp = engine.search("Find the profile setup screenshot of SnapTask", exactSixtyItem)
        assertTrue(emptyResp.results.isEmpty())
        assertEquals("No relevant photos found. Try different keywords.", emptyResp.emptyStateMessage)
    }

    @Test
    fun testPrivacyIsolation_noNetworkApiOrServerUploadReferencesInAssistantModule() {
        val assistantFiles = listOf(
            "src/main/java/com/example/snaptask/data/local/ai/IndexedPhotoEntity.kt",
            "src/main/java/com/example/snaptask/data/local/ai/IndexedPhotoDao.kt",
            "src/main/java/com/example/snaptask/data/local/ai/AssistantIndexDatabase.kt",
            "src/main/java/com/example/snaptask/data/ai/assistant/MultimodalEmbedder.kt",
            "src/main/java/com/example/snaptask/data/ai/assistant/PhotoIndexManager.kt",
            "src/main/java/com/example/snaptask/data/ai/assistant/QueryUnderstandingEngine.kt",
            "src/main/java/com/example/snaptask/data/ai/assistant/HybridRetrievalEngine.kt",
            "src/main/java/com/example/snaptask/viewmodel/AiAssistantViewModel.kt",
        )
        for (relPath in assistantFiles) {
            val file = File(relPath).let { if (it.exists()) it else File("app/$relPath") }
            assertTrue("Missing file: $relPath", file.exists())
            val src = file.readText()
            assertFalse("Found ApiService reference in $relPath", src.contains("ApiService"))
            assertFalse("Found Retrofit reference in $relPath", src.contains("Retrofit"))
            assertFalse("Found OpenAI/Gemini API key reference in $relPath", src.contains("openai", ignoreCase = true) || src.contains("generativelanguage"))
        }
    }

    @Test
    fun testMetadataExtractors_parseAmountsAndDestinationsCorrectly() {
        assertEquals(850.0, PhotoIndexManager.extractPrimaryAmount("BESCOM Payable Rs 850.00 Due")!!, 0.01)
        assertEquals(1240.0, PhotoIndexManager.extractPrimaryAmount("Total ₹1,240 paid via UPI")!!, 0.01)
        assertEquals("Bangalore", PhotoIndexManager.extractLocationFromOcr("Boarding Train 12657 To Bangalore City"))
    }
}
