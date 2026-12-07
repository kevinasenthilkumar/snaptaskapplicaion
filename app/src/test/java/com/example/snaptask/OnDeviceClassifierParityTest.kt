package com.example.snaptask

import com.example.snaptask.data.ai.OnDeviceModelClassifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Verifies exact mathematical parity between the pure-Kotlin on-device
 * [OnDeviceModelClassifier] and the trained scikit-learn pipeline (`model.joblib`)
 * without any network dependency.
 */
class OnDeviceClassifierParityTest {

    private data class GoldenCase(
        val text: String,
        val expectedCategory: String,
        val expectedConfidence: Float,
        val expectedAlternativesCount: Int,
    )

    private fun loadClassifier(): OnDeviceModelClassifier {
        val candidates = listOf(
            File("src/main/assets/snaptask_classifier_model.json"),
            File("app/src/main/assets/snaptask_classifier_model.json"),
        )
        val modelFile = candidates.firstOrNull { it.exists() }
            ?: error("Could not locate snaptask_classifier_model.json from ${File(".").absolutePath}")
        return modelFile.inputStream().use { OnDeviceModelClassifier.fromInputStream(it) }
    }

    @Test
    fun `kotlin on-device inference matches python model joblib golden outputs`() {
        val classifier = loadClassifier()

        val goldenCases = listOf(
            GoldenCase(
                "SPI Cinemas Chennai Palazzo Audi 5 Seat C12 C13 Leo Tamil 2D 19:00 Ticket Confirmed Total ₹420 Scan code",
                "Tickets", 0.7122f, 2,
            ),
            GoldenCase(
                "Concert Ticket Sunburn Festival Goa 2026 VIP Pass Stage 1 Entry gate A Admit One #SNB-9920",
                "Tickets", 0.7214f, 1,
            ),
            GoldenCase(
                "BookMyShow: Play Hamlet National School of Drama Auditorium Row B Seat 5 Admit One ₹300",
                "Tickets", 0.8109f, 1,
            ),
            GoldenCase(
                "AirAsia Boarding Pass I5 744 Bangalore BLR to Goa GOX Seat 19F PNR AA-4920 Departs 14:15 Gate 3",
                "Travel", 0.6950f, 1,
            ),
            GoldenCase(
                "Booking.com Reservation Confirmed Marriott Resort Jaipur Check-in 22 Dec 2026 2 Guests Confirmation #39201948",
                "Travel", 0.8145f, 1,
            ),
            GoldenCase(
                "IRCTC Reservation PNR 8291049281 Train 12626 Kerala Express Sleeper S4 Berth 35 CNF Departure 11:30",
                "Travel", 0.8078f, 0,
            ),
            GoldenCase(
                "Paytm UPI Payment of ₹2,800 to ACT Fibernet Broadband successful. Ref No 881920193821 Paid from Axis Bank",
                "Bills & Payments", 0.8328f, 1,
            ),
            GoldenCase(
                "HDFC Credit Card Alert: Payment of ₹9,400.00 received on 22-Nov-26 towards card ending 3912. Available limit ₹1,90,600",
                "Bills & Payments", 0.7952f, 0,
            ),
            GoldenCase(
                "Tata Power DDL Electricity Bill Due Date 15 Dec 2026 Total Payable ₹4,120 Consumer No 00921048",
                "Bills & Payments", 0.7718f, 2,
            ),
            GoldenCase(
                "Swiggy Instamart Delivery Receipt Order #INSTA-9920 Organic Eggs, Whole Milk, Atta Total Paid ₹340 via UPI",
                "Receipts & Orders", 0.7827f, 1,
            ),
            GoldenCase(
                "Amazon Order Delivered Package was handed to resident Order # 408-1928301-3920192 Fire TV Stick 4K",
                "Receipts & Orders", 0.7534f, 2,
            ),
            GoldenCase(
                "Invoice IKEA Home Furnishings Bill #IK-8819 Table Lamp, Cushion Cover GST 18% Total Paid ₹3,490 Credit Card",
                "Receipts & Orders", 0.6214f, 1,
            ),
            GoldenCase("", "Other", 0.2000f, 0),
            GoldenCase("abc", "Other", 0.2000f, 0),
            GoldenCase(
                "IndiGo Boarding Pass PNR XY1234 Gate 14 Seat 22A Delhi to Mumbai 08:45",
                "Travel", 0.6621f, 1,
            ),
            GoldenCase(
                "BESCOM Electricity Bill Consumer ID 99281 Due Date 15 May Amount Rs 1420",
                "Bills & Payments", 0.8931f, 0,
            ),
            GoldenCase(
                "HDFC Bank UPI Paid Rs 540.00 to Zomato Order Ref 419283746",
                "Bills & Payments", 0.5896f, 1,
            ),
        )

        for (case in goldenCases) {
            val result = classifier.classify(case.text)
            assertEquals("Category mismatch for: ${case.text}", case.expectedCategory, result.category)
            assertEquals(
                "Confidence mismatch for: ${case.text}",
                case.expectedConfidence,
                result.confidence,
                0.001f,
            )
            assertEquals(
                "Alternatives count mismatch for: ${case.text}",
                case.expectedAlternativesCount,
                result.alternatives.size,
            )
        }
    }

    @Test
    fun `extracts date metadata locally when present in ocr text`() {
        val classifier = loadClassifier()
        val r1 = classifier.classify("Booking.com Reservation Check-in 22 Dec 2026 Marriott Resort")
        assertEquals("Travel", r1.category)
        assertEquals("2026-12-22", r1.eventDate)

        val r2 = classifier.classify("Ticket confirmed for 2026-11-18 Gate 4 Seat A2")
        assertTrue(r2.eventDate == "2026-11-18")
    }
}
