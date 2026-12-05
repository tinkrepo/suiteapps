package com.expensetracker.app.domain.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class CardEngineTest {

    @Test
    fun testEstimatedAmountDue() {
        val statementBalance = 2500000L // ₹25,000
        val payments = 1000000L // ₹10,000 paid

        val due = CardEngine.calculateEstimatedAmountDue(statementBalance, payments)
        assertEquals(1500000L, due) // ₹15,000 remaining
    }

    @Test
    fun testAvailableCredit() {
        val limit = 10000000L // ₹1,00,000
        val outstanding = 3500000L // ₹35,000

        val available = CardEngine.calculateAvailableCredit(limit, outstanding)
        assertEquals(6500000L, available) // ₹65,000 available
    }
}
