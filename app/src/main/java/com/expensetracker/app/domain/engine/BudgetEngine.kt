package com.expensetracker.app.domain.engine

import com.expensetracker.app.domain.model.Budget
import com.expensetracker.app.domain.model.BudgetMode
import com.expensetracker.app.domain.model.DailyAllowanceResult
import kotlin.math.max

object BudgetEngine {

    /**
     * Calculates the daily allowance result for today given a budget and spending details.
     *
     * @param budget Active budget configuration
     * @param totalDaysInPeriod Total number of days in budget period
     * @param daysRemaining Including today through period end (e.g. 1 to totalDays)
     * @param spentToday Expenses incurred today (minor units)
     * @param spentPriorToToday Expenses incurred in the period prior to today (minor units)
     * @param cumulativeDiscardedUnderspend Cumulative underspend discarded on prior days (for Dynamic Saving)
     */
    fun calculateDailyAllowance(
        budget: Budget?,
        totalDaysInPeriod: Int,
        daysRemaining: Int,
        spentTodayMinor: Long,
        spentPriorToTodayMinor: Long,
        cumulativeDiscardedUnderspendMinor: Long = 0L
    ): DailyAllowanceResult {
        if (budget == null || budget.amountMinor <= 0L || totalDaysInPeriod <= 0 || daysRemaining <= 0) {
            return DailyAllowanceResult(
                mode = BudgetMode.STATIC,
                dailyAllowanceMinor = 0L,
                spentTodayMinor = spentTodayMinor,
                remainingTodayMinor = -spentTodayMinor,
                periodBudgetMinor = budget?.amountMinor ?: 0L,
                periodSpentMinor = spentPriorToTodayMinor + spentTodayMinor,
                periodRemainingMinor = (budget?.amountMinor ?: 0L) - (spentPriorToTodayMinor + spentTodayMinor),
                daysRemainingInPeriod = max(0, daysRemaining)
            )
        }

        val totalPeriodSpent = spentPriorToTodayMinor + spentTodayMinor
        val periodRemaining = budget.amountMinor - totalPeriodSpent

        val dailyAllowance: Long = when (budget.mode) {
            BudgetMode.STATIC -> {
                budget.dailyAmountMinor ?: (budget.amountMinor / totalDaysInPeriod)
            }
            BudgetMode.DYNAMIC_SAVING -> {
                // Future pool = Monthly Budget - Prior Spent - Cumulative Discarded Underspend
                val pool = budget.amountMinor - spentPriorToTodayMinor - cumulativeDiscardedUnderspendMinor
                max(0L, pool / daysRemaining)
            }
            BudgetMode.DYNAMIC_BUDGET -> {
                // Remaining Pool = Monthly Budget - Prior Spent
                val pool = budget.amountMinor - spentPriorToTodayMinor
                max(0L, pool / daysRemaining)
            }
        }

        val remainingToday = dailyAllowance - spentTodayMinor

        return DailyAllowanceResult(
            mode = budget.mode,
            dailyAllowanceMinor = dailyAllowance,
            spentTodayMinor = spentTodayMinor,
            remainingTodayMinor = remainingToday,
            periodBudgetMinor = budget.amountMinor,
            periodSpentMinor = totalPeriodSpent,
            periodRemainingMinor = periodRemaining,
            daysRemainingInPeriod = daysRemaining
        )
    }
}
