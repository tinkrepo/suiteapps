package com.expensetracker.app.domain.engine

import com.expensetracker.app.domain.model.Budget
import com.expensetracker.app.domain.model.BudgetMode
import org.junit.Assert.assertEquals
import org.junit.Test

class BudgetEngineTest {

    @Test
    fun testStaticBudgetEngine() {
        // ₹15,000 budget for 30 days = ₹500/day (50,000 paise/day)
        val budget = Budget(
            periodStart = "2025-03-01",
            periodEnd = "2025-03-30",
            amountMinor = 1500000L, // 15,000.00
            mode = BudgetMode.STATIC
        )

        val result = BudgetEngine.calculateDailyAllowance(
            budget = budget,
            totalDaysInPeriod = 30,
            daysRemaining = 25,
            spentTodayMinor = 60000L, // spent 600 today
            spentPriorToTodayMinor = 200000L
        )

        assertEquals(50000L, result.dailyAllowanceMinor)
        assertEquals(-10000L, result.remainingTodayMinor) // 500 - 600 = -100
    }

    @Test
    fun testDynamicSavingBudgetEngine() {
        val budget = Budget(
            periodStart = "2025-03-01",
            periodEnd = "2025-03-30",
            amountMinor = 1500000L, // 15,000.00
            mode = BudgetMode.DYNAMIC_SAVING
        )

        // Day 1: 15,000 / 30 = 500/day
        // User spends 400 (100 under). Discarded underspend = 100 (10,000 paise).
        // Day 2: pool = 15,000 - 400 (prior spent) - 100 (discarded underspend) = 14,500
        // Days remaining = 29. Day 2 allowance = 14,500 / 29 = 500/day (underspend not added to future daily allowance!)
        val resultDay2 = BudgetEngine.calculateDailyAllowance(
            budget = budget,
            totalDaysInPeriod = 30,
            daysRemaining = 29,
            spentTodayMinor = 0L,
            spentPriorToTodayMinor = 40000L,
            cumulativeDiscardedUnderspendMinor = 10000L
        )

        assertEquals(50000L, resultDay2.dailyAllowanceMinor)
    }

    @Test
    fun testDynamicBudgetEngineOverAndUnderspend() {
        val budget = Budget(
            periodStart = "2025-03-01",
            periodEnd = "2025-03-30",
            amountMinor = 1500000L, // 15,000.00
            mode = BudgetMode.DYNAMIC_BUDGET
        )

        // Day 1 spent 400 (100 under).
        // Day 2: remaining pool = 15,000 - 400 = 14,600. Days remaining = 29.
        // Day 2 allowance = 14,600 / 29 = ~503.44 (50,344 paise).
        val resultDay2 = BudgetEngine.calculateDailyAllowance(
            budget = budget,
            totalDaysInPeriod = 30,
            daysRemaining = 29,
            spentTodayMinor = 0L,
            spentPriorToTodayMinor = 40000L
        )

        assertEquals(50344L, resultDay2.dailyAllowanceMinor)
    }
}
