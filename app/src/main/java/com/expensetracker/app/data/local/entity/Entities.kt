package com.expensetracker.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.expensetracker.app.domain.model.BudgetMode
import com.expensetracker.app.domain.model.CategoryType
import com.expensetracker.app.domain.model.PaymentMethodKind
import com.expensetracker.app.domain.model.StatementStatus
import com.expensetracker.app.domain.model.TransactionType

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amountMinor: Long,
    val currencyCode: String = "INR",
    val type: TransactionType,
    val categoryId: Long?,
    val paymentMethodId: Long?,
    val note: String? = null,
    val occurredAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: CategoryType,
    val iconKey: String? = null,
    val isDefault: Boolean = false,
    val isArchived: Boolean = false
)

@Entity(tableName = "payment_methods")
data class PaymentMethodEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val kind: PaymentMethodKind,
    val isArchived: Boolean = false
)

@Entity(tableName = "budgets")
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val periodStart: String,
    val periodEnd: String,
    val amountMinor: Long,
    val mode: BudgetMode = BudgetMode.STATIC,
    val dailyAmountMinor: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "daily_budget_ledger", primaryKeys = ["localDate"])
data class DailyBudgetLedgerEntity(
    val localDate: String,
    val openingPoolMinor: Long,
    val allocatedMinor: Long,
    val actualExpenseMinor: Long,
    val closingPoolMinor: Long,
    val discardedUnderspendMinor: Long = 0L,
    val calculationVersion: Int = 1
)

@Entity(tableName = "credit_cards")
data class CreditCardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val displayName: String,
    val creditLimitMinor: Long,
    val statementClosingDay: Int,
    val paymentDueDay: Int,
    val currencyCode: String = "INR",
    val isArchived: Boolean = false
)

@Entity(tableName = "card_statements")
data class CardStatementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cardId: Long,
    val statementStart: String,
    val statementEnd: String,
    val statementBalanceMinor: Long,
    val dueDate: String,
    val status: StatementStatus = StatementStatus.OPEN
)

@Entity(tableName = "card_payments")
data class CardPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val statementId: Long?,
    val amountMinor: Long,
    val paidAt: Long = System.currentTimeMillis(),
    val note: String? = null
)
