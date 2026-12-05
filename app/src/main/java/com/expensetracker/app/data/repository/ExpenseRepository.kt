package com.expensetracker.app.data.repository

import com.expensetracker.app.data.local.database.AppDatabase
import com.expensetracker.app.data.local.entity.BudgetEntity
import com.expensetracker.app.data.local.entity.CardPaymentEntity
import com.expensetracker.app.data.local.entity.CardStatementEntity
import com.expensetracker.app.data.local.entity.CategoryEntity
import com.expensetracker.app.data.local.entity.CreditCardEntity
import com.expensetracker.app.data.local.entity.PaymentMethodEntity
import com.expensetracker.app.data.local.entity.TransactionEntity
import com.expensetracker.app.domain.engine.BudgetEngine
import com.expensetracker.app.domain.model.Budget
import com.expensetracker.app.domain.model.BudgetMode
import com.expensetracker.app.domain.model.CardPayment
import com.expensetracker.app.domain.model.CardStatement
import com.expensetracker.app.domain.model.Category
import com.expensetracker.app.domain.model.CreditCard
import com.expensetracker.app.domain.model.DailyAllowanceResult
import com.expensetracker.app.domain.model.DashboardSummary
import com.expensetracker.app.domain.model.PaymentMethod
import com.expensetracker.app.domain.model.Transaction
import com.expensetracker.app.domain.model.TransactionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class ExpenseRepository(private val db: AppDatabase) {

    fun getTransactionsFlow(): Flow<List<Transaction>> {
        return combine(
            db.transactionDao().getAllFlow(),
            db.categoryDao().getAllFlow(),
            db.paymentMethodDao().getAllFlow()
        ) { txList, catList, methodList ->
            val catMap = catList.associateBy { it.id }
            val methodMap = methodList.associateBy { it.id }
            txList.map { entity ->
                Transaction(
                    id = entity.id,
                    amountMinor = entity.amountMinor,
                    currencyCode = entity.currencyCode,
                    type = entity.type,
                    categoryId = entity.categoryId,
                    categoryName = entity.categoryId?.let { catMap[it]?.name },
                    paymentMethodId = entity.paymentMethodId,
                    paymentMethodName = entity.paymentMethodId?.let { methodMap[it]?.name },
                    note = entity.note,
                    occurredAt = entity.occurredAt,
                    createdAt = entity.createdAt,
                    updatedAt = entity.updatedAt
                )
            }
        }
    }

    suspend fun addTransaction(transaction: Transaction): Long {
        return db.transactionDao().insert(
            TransactionEntity(
                amountMinor = transaction.amountMinor,
                currencyCode = transaction.currencyCode,
                type = transaction.type,
                categoryId = transaction.categoryId,
                paymentMethodId = transaction.paymentMethodId,
                note = transaction.note,
                occurredAt = transaction.occurredAt
            )
        )
    }

    suspend fun deleteTransaction(id: Long) {
        val existing = db.transactionDao().getById(id) ?: return
        db.transactionDao().delete(existing)
    }

    fun getCategoriesFlow(): Flow<List<Category>> {
        return db.categoryDao().getAllFlow().map { list ->
            list.map { Category(it.id, it.name, it.type, it.iconKey, it.isDefault, it.isArchived) }
        }
    }

    suspend fun addCategory(name: String, type: com.expensetracker.app.domain.model.CategoryType): Long {
        return db.categoryDao().insert(CategoryEntity(name = name, type = type))
    }

    fun getPaymentMethodsFlow(): Flow<List<PaymentMethod>> {
        return db.paymentMethodDao().getAllFlow().map { list ->
            list.map { PaymentMethod(it.id, it.name, it.kind, it.isArchived) }
        }
    }

    fun getLatestBudgetFlow(): Flow<Budget?> {
        return db.budgetDao().getLatestBudgetFlow().map { entity ->
            entity?.let {
                Budget(
                    id = it.id,
                    periodStart = it.periodStart,
                    periodEnd = it.periodEnd,
                    amountMinor = it.amountMinor,
                    mode = it.mode,
                    dailyAmountMinor = it.dailyAmountMinor
                )
            }
        }
    }

    suspend fun saveBudget(amountMinor: Long, mode: BudgetMode) {
        val today = LocalDate.now()
        val ym = YearMonth.from(today)
        val periodStart = ym.atDay(1).toString()
        val periodEnd = ym.atEndOfMonth().toString()

        val existing = db.budgetDao().getLatestBudget()
        if (existing != null) {
            db.budgetDao().update(
                existing.copy(
                    periodStart = periodStart,
                    periodEnd = periodEnd,
                    amountMinor = amountMinor,
                    mode = mode,
                    updatedAt = System.currentTimeMillis()
                )
            )
        } else {
            db.budgetDao().insert(
                BudgetEntity(
                    periodStart = periodStart,
                    periodEnd = periodEnd,
                    amountMinor = amountMinor,
                    mode = mode
                )
            )
        }
    }

    fun getDashboardSummaryFlow(): Flow<DashboardSummary> {
        val now = LocalDate.now()
        val ym = YearMonth.from(now)
        val monthStartTimestamp = ym.atDay(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val monthEndTimestamp = ym.atEndOfMonth().atTime(23, 59, 59).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

        val todayStartTimestamp = now.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val todayEndTimestamp = now.atTime(23, 59, 59).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

        return combine(
            getTransactionsFlow(),
            getLatestBudgetFlow()
        ) { txs, budget ->
            val monthExpenses = txs.filter { it.type == TransactionType.EXPENSE && it.occurredAt in monthStartTimestamp..monthEndTimestamp }
            val monthIncome = txs.filter { it.type == TransactionType.INCOME && it.occurredAt in monthStartTimestamp..monthEndTimestamp }

            val monthToDateSpend = monthExpenses.sumOf { it.amountMinor }
            val monthToDateIncome = monthIncome.sumOf { it.amountMinor }

            val todayExpenses = monthExpenses.filter { it.occurredAt in todayStartTimestamp..todayEndTimestamp }
            val todaySpend = todayExpenses.sumOf { it.amountMinor }

            val priorExpenses = monthExpenses.filter { it.occurredAt < todayStartTimestamp }
            val priorSpend = priorExpenses.sumOf { it.amountMinor }

            val daysInMonth = ym.lengthOfMonth()
            val daysRemaining = daysInMonth - now.dayOfMonth + 1

            val dailyAllowanceResult = BudgetEngine.calculateDailyAllowance(
                budget = budget,
                totalDaysInPeriod = daysInMonth,
                daysRemaining = daysRemaining,
                spentTodayMinor = todaySpend,
                spentPriorToTodayMinor = priorSpend
            )

            DashboardSummary(
                todaySpendMinor = todaySpend,
                dailyAllowance = dailyAllowanceResult,
                monthToDateSpendMinor = monthToDateSpend,
                monthToDateIncomeMinor = monthToDateIncome,
                recentTransactions = txs.take(10)
            )
        }
    }

    // Cards
    fun getCreditCardsFlow(): Flow<List<CreditCard>> {
        return db.creditCardDao().getAllFlow().map { list ->
            list.map {
                CreditCard(
                    id = it.id,
                    displayName = it.displayName,
                    creditLimitMinor = it.creditLimitMinor,
                    statementClosingDay = it.statementClosingDay,
                    paymentDueDay = it.paymentDueDay,
                    currencyCode = it.currencyCode,
                    isArchived = it.isArchived
                )
            }
        }
    }

    suspend fun addCreditCard(card: CreditCard): Long {
        return db.creditCardDao().insert(
            CreditCardEntity(
                displayName = card.displayName,
                creditLimitMinor = card.creditLimitMinor,
                statementClosingDay = card.statementClosingDay,
                paymentDueDay = card.paymentDueDay,
                currencyCode = card.currencyCode
            )
        )
    }

    fun getStatementsForCardFlow(cardId: Long): Flow<List<CardStatement>> {
        return db.cardStatementDao().getStatementsForCardFlow(cardId).map { list ->
            list.map {
                CardStatement(
                    id = it.id,
                    cardId = it.cardId,
                    statementStart = it.statementStart,
                    statementEnd = it.statementEnd,
                    statementBalanceMinor = it.statementBalanceMinor,
                    dueDate = it.dueDate,
                    status = it.status
                )
            }
        }
    }

    suspend fun addCardStatement(statement: CardStatement): Long {
        return db.cardStatementDao().insert(
            CardStatementEntity(
                cardId = statement.cardId,
                statementStart = statement.statementStart,
                statementEnd = statement.statementEnd,
                statementBalanceMinor = statement.statementBalanceMinor,
                dueDate = statement.dueDate,
                status = statement.status
            )
        )
    }

    fun getPaymentsForStatementFlow(statementId: Long): Flow<List<CardPayment>> {
        return db.cardPaymentDao().getPaymentsForStatementFlow(statementId).map { list ->
            list.map {
                CardPayment(
                    id = it.id,
                    statementId = it.statementId,
                    amountMinor = it.amountMinor,
                    paidAt = it.paidAt,
                    note = it.note
                )
            }
        }
    }

    suspend fun addCardPayment(payment: CardPayment): Long {
        return db.cardPaymentDao().insert(
            CardPaymentEntity(
                statementId = payment.statementId,
                amountMinor = payment.amountMinor,
                paidAt = payment.paidAt,
                note = payment.note
            )
        )
    }
}
