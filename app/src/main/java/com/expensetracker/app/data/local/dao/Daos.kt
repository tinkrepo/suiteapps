package com.expensetracker.app.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.expensetracker.app.data.local.entity.BudgetEntity
import com.expensetracker.app.data.local.entity.CardPaymentEntity
import com.expensetracker.app.data.local.entity.CardStatementEntity
import com.expensetracker.app.data.local.entity.CategoryEntity
import com.expensetracker.app.data.local.entity.CreditCardEntity
import com.expensetracker.app.data.local.entity.DailyBudgetLedgerEntity
import com.expensetracker.app.data.local.entity.PaymentMethodEntity
import com.expensetracker.app.data.local.entity.TransactionEntity
import com.expensetracker.app.domain.model.TransactionType
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(transaction: TransactionEntity): Long

    @Update
    suspend fun update(transaction: TransactionEntity)

    @Delete
    suspend fun delete(transaction: TransactionEntity)

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getById(id: Long): TransactionEntity?

    @Query("SELECT * FROM transactions ORDER BY occurredAt DESC")
    fun getAllFlow(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE occurredAt BETWEEN :startTimestamp AND :endTimestamp ORDER BY occurredAt DESC")
    fun getBetweenDatesFlow(startTimestamp: Long, endTimestamp: Long): Flow<List<TransactionEntity>>

    @Query("SELECT SUM(amountMinor) FROM transactions WHERE type = :type AND occurredAt BETWEEN :startTimestamp AND :endTimestamp")
    fun getSumByTypeAndDatesFlow(type: TransactionType, startTimestamp: Long, endTimestamp: Long): Flow<Long?>

    @Query("SELECT SUM(amountMinor) FROM transactions WHERE type = :type AND occurredAt BETWEEN :startTimestamp AND :endTimestamp")
    suspend fun getSumByTypeAndDates(type: TransactionType, startTimestamp: Long, endTimestamp: Long): Long?
}

@Dao
interface CategoryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(category: CategoryEntity): Long

    @Query("SELECT * FROM categories WHERE isArchived = 0 ORDER BY name ASC")
    fun getAllFlow(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE isArchived = 0 ORDER BY name ASC")
    suspend fun getAll(): List<CategoryEntity>
}

@Dao
interface PaymentMethodDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(method: PaymentMethodEntity): Long

    @Query("SELECT * FROM payment_methods WHERE isArchived = 0 ORDER BY name ASC")
    fun getAllFlow(): Flow<List<PaymentMethodEntity>>

    @Query("SELECT * FROM payment_methods WHERE isArchived = 0 ORDER BY name ASC")
    suspend fun getAll(): List<PaymentMethodEntity>
}

@Dao
interface BudgetDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(budget: BudgetEntity): Long

    @Update
    suspend fun update(budget: BudgetEntity)

    @Query("SELECT * FROM budgets ORDER BY id DESC LIMIT 1")
    fun getLatestBudgetFlow(): Flow<BudgetEntity?>

    @Query("SELECT * FROM budgets ORDER BY id DESC LIMIT 1")
    suspend fun getLatestBudget(): BudgetEntity?
}

@Dao
interface DailyBudgetLedgerDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(ledger: DailyBudgetLedgerEntity)

    @Query("SELECT * FROM daily_budget_ledger WHERE localDate = :localDate")
    suspend fun getByDate(localDate: String): DailyBudgetLedgerEntity?

    @Query("SELECT SUM(discardedUnderspendMinor) FROM daily_budget_ledger WHERE localDate < :currentLocalDate")
    suspend fun getCumulativeDiscardedUnderspendBefore(currentLocalDate: String): Long?
}

@Dao
interface CreditCardDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(card: CreditCardEntity): Long

    @Update
    suspend fun update(card: CreditCardEntity)

    @Query("SELECT * FROM credit_cards WHERE isArchived = 0 ORDER BY displayName ASC")
    fun getAllFlow(): Flow<List<CreditCardEntity>>

    @Query("SELECT * FROM credit_cards WHERE id = :id")
    suspend fun getById(id: Long): CreditCardEntity?
}

@Dao
interface CardStatementDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(statement: CardStatementEntity): Long

    @Update
    suspend fun update(statement: CardStatementEntity)

    @Query("SELECT * FROM card_statements WHERE cardId = :cardId ORDER BY dueDate DESC")
    fun getStatementsForCardFlow(cardId: Long): Flow<List<CardStatementEntity>>
}

@Dao
interface CardPaymentDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(payment: CardPaymentEntity): Long

    @Query("SELECT * FROM card_payments WHERE statementId = :statementId ORDER BY paidAt DESC")
    fun getPaymentsForStatementFlow(statementId: Long): Flow<List<CardPaymentEntity>>

    @Query("SELECT SUM(amountMinor) FROM card_payments WHERE statementId = :statementId")
    fun getSumPaymentsForStatementFlow(statementId: Long): Flow<Long?>
}
