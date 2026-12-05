package com.expensetracker.app.domain.engine

import kotlin.math.max

object CardEngine {

    /**
     * Calculates estimated statement amount due.
     * estimatedAmountDue = max(0, statementBalance - paymentsAllocated)
     */
    fun calculateEstimatedAmountDue(
        statementBalanceMinor: Long,
        paymentsAllocatedMinor: Long
    ): Long {
        return max(0L, statementBalanceMinor - paymentsAllocatedMinor)
    }

    /**
     * Calculates available credit estimate.
     * availableCredit = max(0, creditLimit - currentOutstanding)
     */
    fun calculateAvailableCredit(
        creditLimitMinor: Long,
        currentOutstandingMinor: Long
    ): Long {
        return max(0L, creditLimitMinor - currentOutstandingMinor)
    }
}
