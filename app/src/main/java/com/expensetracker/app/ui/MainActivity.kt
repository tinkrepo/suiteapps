package com.expensetracker.app.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.expensetracker.app.ui.navigation.Screen
import com.expensetracker.app.ui.screens.AddTransactionSheet
import com.expensetracker.app.ui.screens.CardsScreen
import com.expensetracker.app.ui.screens.GroupsPlaceholderScreen
import com.expensetracker.app.ui.screens.HomeScreen
import com.expensetracker.app.ui.screens.ReportsScreen
import com.expensetracker.app.ui.screens.SettingsScreen
import com.expensetracker.app.ui.screens.TransactionsScreen
import com.expensetracker.app.ui.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val navController = rememberNavController()
                    val navBackStackEntry by navController.currentBackStackEntryAsState()
                    val currentRoute = navBackStackEntry?.destination?.route

                    val dashboardSummary by viewModel.dashboardSummary.collectAsStateWithLifecycle()
                    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
                    val categories by viewModel.categories.collectAsStateWithLifecycle()
                    val paymentMethods by viewModel.paymentMethods.collectAsStateWithLifecycle()
                    val latestBudget by viewModel.latestBudget.collectAsStateWithLifecycle()
                    val creditCards by viewModel.creditCards.collectAsStateWithLifecycle()

                    var showAddTransactionSheet by remember { mutableStateOf(false) }
                    val sheetState = rememberModalBottomSheetState()

                    val bottomNavItems = listOf(
                        Screen.Home,
                        Screen.Transactions,
                        Screen.Reports,
                        Screen.Cards,
                        Screen.Groups
                    )

                    Scaffold(
                        topBar = {
                            TopAppBar(
                                title = { Text("Expense Tracker") },
                                actions = {
                                    IconButton(onClick = { navController.navigate(Screen.Settings.route) }) {
                                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                                    }
                                }
                            )
                        },
                        bottomBar = {
                            NavigationBar {
                                bottomNavItems.forEach { item ->
                                    NavigationBarItem(
                                        selected = currentRoute == item.route,
                                        onClick = {
                                            if (currentRoute != item.route) {
                                                navController.navigate(item.route) {
                                                    popUpTo(Screen.Home.route) { saveState = true }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            }
                                        },
                                        icon = { Icon(item.icon, contentDescription = item.title) },
                                        label = { Text(item.title) }
                                    )
                                }
                            }
                        }
                    ) { innerPadding ->
                        NavHost(
                            navController = navController,
                            startDestination = Screen.Home.route,
                            modifier = Modifier.padding(innerPadding)
                        ) {
                            composable(Screen.Home.route) {
                                HomeScreen(
                                    summary = dashboardSummary,
                                    onQuickAddClick = { showAddTransactionSheet = true },
                                    onDeleteTransaction = { id -> viewModel.deleteTransaction(id) },
                                    onNavigateToSettings = { navController.navigate(Screen.Settings.route) }
                                )
                            }
                            composable(Screen.Transactions.route) {
                                TransactionsScreen(
                                    transactions = transactions,
                                    onDeleteTransaction = { id -> viewModel.deleteTransaction(id) }
                                )
                            }
                            composable(Screen.Reports.route) {
                                ReportsScreen(transactions = transactions)
                            }
                            composable(Screen.Cards.route) {
                                CardsScreen(
                                    cards = creditCards,
                                    onAddCard = { name, limit, closing, due ->
                                        viewModel.addCreditCard(name, limit, closing, due)
                                    }
                                )
                            }
                            composable(Screen.Groups.route) {
                                GroupsPlaceholderScreen()
                            }
                            composable(Screen.Settings.route) {
                                SettingsScreen(
                                    currentBudget = latestBudget,
                                    onSaveBudget = { amount, mode ->
                                        viewModel.saveBudget(amount, mode)
                                    },
                                    onNavigateToHome = {
                                        navController.navigate(Screen.Home.route) {
                                            popUpTo(Screen.Home.route) { inclusive = true }
                                        }
                                    }
                                )
                            }
                        }
                    }

                    if (showAddTransactionSheet) {
                        AddTransactionSheet(
                            sheetState = sheetState,
                            categories = categories,
                            paymentMethods = paymentMethods,
                            onDismiss = { showAddTransactionSheet = false },
                            onSave = { amountMinor, type, categoryId, paymentMethodId, note ->
                                viewModel.addTransaction(
                                    amountMinor = amountMinor,
                                    type = type,
                                    categoryId = categoryId,
                                    paymentMethodId = paymentMethodId,
                                    note = note
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}
