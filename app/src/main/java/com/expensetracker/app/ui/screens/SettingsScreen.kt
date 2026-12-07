package com.expensetracker.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.expensetracker.app.core.money.MoneyFormatter
import com.expensetracker.app.domain.model.Budget
import com.expensetracker.app.domain.model.BudgetMode

@Composable
fun SettingsScreen(
    currentBudget: Budget?,
    onSaveBudget: (amountMinor: Long, mode: BudgetMode) -> Unit,
    onNavigateToHome: () -> Unit
) {
    var budgetAmountText by remember(currentBudget) {
        mutableStateOf(currentBudget?.let { (it.amountMinor / 100).toString() } ?: "15000")
    }
    var selectedMode by remember(currentBudget) {
        mutableStateOf(currentBudget?.mode ?: BudgetMode.STATIC)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Settings & Budget Config",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Monthly Spending Budget",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                OutlinedTextField(
                    value = budgetAmountText,
                    onValueChange = { budgetAmountText = it },
                    label = { Text("Monthly Budget Amount (e.g. 15000)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Select Budget Mode:",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedMode == BudgetMode.STATIC,
                        onClick = { selectedMode = BudgetMode.STATIC },
                        label = { Text("Static Daily Budget (Fixed daily allowance)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    FilterChip(
                        selected = selectedMode == BudgetMode.DYNAMIC_SAVING,
                        onClick = { selectedMode = BudgetMode.DYNAMIC_SAVING },
                        label = { Text("Dynamic Saving (Overspend reduces future allowance)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    FilterChip(
                        selected = selectedMode == BudgetMode.DYNAMIC_BUDGET,
                        onClick = { selectedMode = BudgetMode.DYNAMIC_BUDGET },
                        label = { Text("Dynamic Budget (Over & underspend adjust future allowance)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = {
                        val amountMinor = MoneyFormatter.parseToMinor(budgetAmountText)
                        if (amountMinor > 0) {
                            onSaveBudget(amountMinor, selectedMode)
                            onNavigateToHome()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Save Budget Settings")
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("App Info", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                Text("Expense Tracker v1.0.0 (MVP)", style = MaterialTheme.typography.bodySmall)
                Text("Offline-first • Privacy-focused", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
