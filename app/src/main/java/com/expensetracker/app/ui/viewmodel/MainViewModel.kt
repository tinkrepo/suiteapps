package com.expensetracker.app.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.expensetracker.app.data.local.database.AppDatabase
import com.expensetracker.app.data.repository.ExpenseRepository
import com.expensetracker.app.domain.model.Budget
import com.expensetracker.app.domain.model.BudgetMode
import com.expensetracker.app.domain.model.CardPayment
import com.expensetracker.app.domain.model.CardStatement
import com.expensetracker.app.domain.model.Category
import com.expensetracker.app.domain.model.CategoryType
import com.expensetracker.app.domain.model.CreditCard
import com.expensetracker.app.domain.model.DashboardSummary
import com.expensetracker.app.domain.model.PaymentMethod
import com.expensetracker.app.domain.model.Transaction
import com.expensetracker.app.domain.model.TransactionType
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ExpenseRepository(AppDatabase.getInstance(application))

    val dashboardSummary: StateFlow<DashboardSummary?> = repository.getDashboardSummaryFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val transactions: StateFlow<List<Transaction>> = repository.getTransactionsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categories: StateFlow<List<Category>> = repository.getCategoriesFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val paymentMethods: StateFlow<List<PaymentMethod>> = repository.getPaymentMethodsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val latestBudget: StateFlow<Budget?> = repository.getLatestBudgetFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val creditCards: StateFlow<List<CreditCard>> = repository.getCreditCardsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun addTransaction(
        amountMinor: Long,
        type: TransactionType,
        categoryId: Long?,
        paymentMethodId: Long?,
        note: String?
    ) {
        viewModelScope.launch {
            repository.addTransaction(
                Transaction(
                    amountMinor = amountMinor,
                    type = type,
                    categoryId = categoryId,
                    paymentMethodId = paymentMethodId,
                    note = note
                )
            )
        }
    }

    fun deleteTransaction(id: Long) {
        viewModelScope.launch {
            repository.deleteTransaction(id)
        }
    }

    fun saveBudget(amountMinor: Long, mode: BudgetMode) {
        viewModelScope.launch {
            repository.saveBudget(amountMinor, mode)
        }
    }

    fun addCreditCard(displayName: String, creditLimitMinor: Long, closingDay: Int, dueDay: Int) {
        viewModelScope.launch {
            repository.addCreditCard(
                CreditCard(
                    displayName = displayName,
                    creditLimitMinor = creditLimitMinor,
                    statementClosingDay = closingDay,
                    paymentDueDay = dueDay
                )
            )
        }
    }

    fun addCardStatement(cardId: Long, statementBalanceMinor: Long, statementStart: String, statementEnd: String, dueDate: String) {
        viewModelScope.launch {
            repository.addCardStatement(
                CardStatement(
                    cardId = cardId,
                    statementStart = statementStart,
                    statementEnd = statementEnd,
                    statementBalanceMinor = statementBalanceMinor,
                    dueDate = dueDate
                )
            )
        }
    }

    fun addCardPayment(statementId: Long?, amountMinor: Long, note: String?) {
        viewModelScope.launch {
            repository.addCardPayment(
                CardPayment(
                    statementId = statementId,
                    amountMinor = amountMinor,
                    note = note
                )
            )
        }
    }

    fun addCategory(name: String, type: CategoryType) {
        viewModelScope.launch {
            repository.addCategory(name, type)
        }
    }
}
