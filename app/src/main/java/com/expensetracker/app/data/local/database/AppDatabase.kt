package com.expensetracker.app.data.local.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.expensetracker.app.data.local.dao.BudgetDao
import com.expensetracker.app.data.local.dao.CardPaymentDao
import com.expensetracker.app.data.local.dao.CardStatementDao
import com.expensetracker.app.data.local.dao.CategoryDao
import com.expensetracker.app.data.local.dao.CreditCardDao
import com.expensetracker.app.data.local.dao.DailyBudgetLedgerDao
import com.expensetracker.app.data.local.dao.PaymentMethodDao
import com.expensetracker.app.data.local.dao.TransactionDao
import com.expensetracker.app.data.local.entity.BudgetEntity
import com.expensetracker.app.data.local.entity.CardPaymentEntity
import com.expensetracker.app.data.local.entity.CardStatementEntity
import com.expensetracker.app.data.local.entity.CategoryEntity
import com.expensetracker.app.data.local.entity.CreditCardEntity
import com.expensetracker.app.data.local.entity.DailyBudgetLedgerEntity
import com.expensetracker.app.data.local.entity.PaymentMethodEntity
import com.expensetracker.app.data.local.entity.TransactionEntity
import com.expensetracker.app.domain.model.CategoryType
import com.expensetracker.app.domain.model.PaymentMethodKind
import java.util.concurrent.Executors

@Database(
    entities = [
        TransactionEntity::class,
        CategoryEntity::class,
        PaymentMethodEntity::class,
        BudgetEntity::class,
        DailyBudgetLedgerEntity::class,
        CreditCardEntity::class,
        CardStatementEntity::class,
        CardPaymentEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun transactionDao(): TransactionDao
    abstract fun categoryDao(): CategoryDao
    abstract fun paymentMethodDao(): PaymentMethodDao
    abstract fun budgetDao(): BudgetDao
    abstract fun dailyBudgetLedgerDao(): DailyBudgetLedgerDao
    abstract fun creditCardDao(): CreditCardDao
    abstract fun cardStatementDao(): CardStatementDao
    abstract fun cardPaymentDao(): CardPaymentDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "expense_tracker_db"
                ).addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        Executors.newSingleThreadExecutor().execute {
                            prepopulateData(getInstance(context))
                        }
                    }
                }).build()
                INSTANCE = instance
                instance
            }
        }

        private fun prepopulateData(db: AppDatabase) {
            val defaultCategories = listOf(
                CategoryEntity(name = "Food & Dining", type = CategoryType.EXPENSE, isDefault = true),
                CategoryEntity(name = "Groceries", type = CategoryType.EXPENSE, isDefault = true),
                CategoryEntity(name = "Transport", type = CategoryType.EXPENSE, isDefault = true),
                CategoryEntity(name = "Rent & Housing", type = CategoryType.EXPENSE, isDefault = true),
                CategoryEntity(name = "Utilities", type = CategoryType.EXPENSE, isDefault = true),
                CategoryEntity(name = "Shopping", type = CategoryType.EXPENSE, isDefault = true),
                CategoryEntity(name = "Health", type = CategoryType.EXPENSE, isDefault = true),
                CategoryEntity(name = "Entertainment", type = CategoryType.EXPENSE, isDefault = true),
                CategoryEntity(name = "Education", type = CategoryType.EXPENSE, isDefault = true),
                CategoryEntity(name = "Travel", type = CategoryType.EXPENSE, isDefault = true),
                CategoryEntity(name = "Subscriptions", type = CategoryType.EXPENSE, isDefault = true),
                CategoryEntity(name = "Other Expense", type = CategoryType.EXPENSE, isDefault = true),
                CategoryEntity(name = "Salary", type = CategoryType.INCOME, isDefault = true),
                CategoryEntity(name = "Freelance", type = CategoryType.INCOME, isDefault = true),
                CategoryEntity(name = "Business", type = CategoryType.INCOME, isDefault = true),
                CategoryEntity(name = "Interest", type = CategoryType.INCOME, isDefault = true),
                CategoryEntity(name = "Gift", type = CategoryType.INCOME, isDefault = true),
                CategoryEntity(name = "Other Income", type = CategoryType.INCOME, isDefault = true)
            )

            val defaultMethods = listOf(
                PaymentMethodEntity(name = "Cash", kind = PaymentMethodKind.CASH),
                PaymentMethodEntity(name = "UPI", kind = PaymentMethodKind.UPI),
                PaymentMethodEntity(name = "Bank Account", kind = PaymentMethodKind.BANK),
                PaymentMethodEntity(name = "Credit Card", kind = PaymentMethodKind.CREDIT_CARD),
                PaymentMethodEntity(name = "Debit Card", kind = PaymentMethodKind.DEBIT_CARD),
                PaymentMethodEntity(name = "Other", kind = PaymentMethodKind.OTHER)
            )

            db.openHelper.writableDatabase.run {
                defaultCategories.forEach { cat ->
                    execSQL("INSERT INTO categories (name, type, isDefault, isArchived) VALUES ('${cat.name}', '${cat.type.name}', 1, 0)")
                }
                defaultMethods.forEach { method ->
                    execSQL("INSERT INTO payment_methods (name, kind, isArchived) VALUES ('${method.name}', '${method.kind.name}', 0)")
                }
            }
        }
    }
}
