package com.expensetracker.app.domain.model

enum class TransactionType {
    EXPENSE, INCOME
}

enum class CategoryType {
    EXPENSE, INCOME, BOTH
}

enum class PaymentMethodKind {
    CASH, UPI, BANK, CREDIT_CARD, DEBIT_CARD, OTHER
}

enum class BudgetMode {
    STATIC, DYNAMIC_SAVING, DYNAMIC_BUDGET
}

enum class StatementStatus {
    OPEN, PARTIALLY_PAID, PAID, OVERDUE
}

data class Category(
    val id: Long = 0,
    val name: String,
    val type: CategoryType,
    val iconKey: String? = null,
    val isDefault: Boolean = false,
    val isArchived: Boolean = false
)

data class PaymentMethod(
    val id: Long = 0,
    val name: String,
    val kind: PaymentMethodKind,
    val isArchived: Boolean = false
)

data class Transaction(
    val id: Long = 0,
    val amountMinor: Long,
    val currencyCode: String = "INR",
    val type: TransactionType,
    val categoryId: Long?,
    val categoryName: String? = null,
    val paymentMethodId: Long?,
    val paymentMethodName: String? = null,
    val note: String? = null,
    val occurredAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class Budget(
    val id: Long = 0,
    val periodStart: String, // YYYY-MM-DD
    val periodEnd: String,   // YYYY-MM-DD
    val amountMinor: Long,
    val mode: BudgetMode = BudgetMode.STATIC,
    val dailyAmountMinor: Long? = null
)

data class DailyAllowanceResult(
    val mode: BudgetMode,
    val dailyAllowanceMinor: Long,
    val spentTodayMinor: Long,
    val remainingTodayMinor: Long,
    val periodBudgetMinor: Long,
    val periodSpentMinor: Long,
    val periodRemainingMinor: Long,
    val daysRemainingInPeriod: Int
)

data class CreditCard(
    val id: Long = 0,
    val displayName: String,
    val creditLimitMinor: Long,
    val statementClosingDay: Int, // e.g. 15th
    val paymentDueDay: Int,        // e.g. 5th
    val currencyCode: String = "INR",
    val isArchived: Boolean = false
)

data class CardStatement(
    val id: Long = 0,
    val cardId: Long,
    val statementStart: String,
    val statementEnd: String,
    val statementBalanceMinor: Long,
    val dueDate: String,
    val status: StatementStatus = StatementStatus.OPEN
)

data class CardPayment(
    val id: Long = 0,
    val statementId: Long?,
    val amountMinor: Long,
    val paidAt: Long = System.currentTimeMillis(),
    val note: String? = null
)

data class DashboardSummary(
    val todaySpendMinor: Long,
    val dailyAllowance: DailyAllowanceResult,
    val monthToDateSpendMinor: Long,
    val monthToDateIncomeMinor: Long,
    val recentTransactions: List<Transaction>
)
