package com.expensetracker.app.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Screen(val route: String, val title: String, val icon: ImageVector) {
    object Home : Screen("home", "Home", Icons.Default.Home)
    object Transactions : Screen("transactions", "Transactions", Icons.Default.Receipt)
    object Reports : Screen("reports", "Reports", Icons.Default.PieChart)
    object Cards : Screen("cards", "Cards", Icons.Default.CreditCard)
    object Groups : Screen("groups", "Groups", Icons.Default.Group)
    object Settings : Screen("settings", "Settings", Icons.Default.Home)
}
