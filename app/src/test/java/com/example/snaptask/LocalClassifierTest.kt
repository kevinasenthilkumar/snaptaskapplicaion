package com.example.snaptask

import com.example.snaptask.data.ai.LocalClassifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalClassifierTest {

    @Test
    fun testClassifyTickets() {
        val text = "BOOKMYSHOW INOX Cinema Screen 2 Row F Seat 12 Ticket Confirmed"
        val result = LocalClassifier.classify(text, "ticket.png")
        assertEquals("Tickets", result.category)
        assertTrue(result.confidence >= 0.65f)
    }

    @Test
    fun testClassifyTravel() {
        val text = "IndiGo Boarding Pass Flight 6E 2045 DEL to BOM Seat 14B PNR XYZ123"
        val result = LocalClassifier.classify(text, "flight.png")
        assertEquals("Travel", result.category)
        assertTrue(result.confidence >= 0.65f)
    }

    @Test
    fun testClassifyBillsAndPayments() {
        val text = "Google Pay UPI Payment Successful Paid ₹1,450 to BESCOM Transaction ID 432891029302"
        val result = LocalClassifier.classify(text, "bill.png")
        assertEquals("Bills & Payments", result.category)
        assertTrue(result.confidence >= 0.65f)
    }

    @Test
    fun testClassifyRecipes() {
        val text = "Garlic Parmesan Pasta: 200g fettuccine, 3 tbsp butter, 1 cup cream, simmer and cook"
        val result = LocalClassifier.classify(text, "pasta.png")
        assertEquals("Food & Recipes", result.category)
    }

    @Test
    fun testEmptyDefaultsToOther() {
        val result = LocalClassifier.classify("", "screenshot.png")
        assertEquals("Other", result.category)
        assertEquals(0.50f, result.confidence, 0.01f)
    }
}
