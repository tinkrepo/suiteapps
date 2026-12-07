package com.expensetracker.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.expensetracker.app.core.money.MoneyFormatter
import com.expensetracker.app.domain.model.Transaction
import com.expensetracker.app.domain.model.TransactionType
import java.util.Calendar

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportsScreen(
    transactions: List<Transaction>
) {
    val expenses = transactions.filter { it.type == TransactionType.EXPENSE }
    val incomes = transactions.filter { it.type == TransactionType.INCOME }

    val totalExpenseMinor = expenses.sumOf { it.amountMinor }
    val totalIncomeMinor = incomes.sumOf { it.amountMinor }
    val netFlowMinor = totalIncomeMinor - totalExpenseMinor

    val categoryGrouped = expenses.groupBy { it.categoryName ?: "Uncategorized" }
        .mapValues { entry -> entry.value.sumOf { it.amountMinor } }
        .toList()
        .sortedByDescending { it.second }

    // Daily expense grouping for the line chart
    val cal = Calendar.getInstance()
    val dailyExpenses = expenses.groupBy { tx ->
        cal.timeInMillis = tx.occurredAt
        cal.get(Calendar.DAY_OF_MONTH)
    }.mapValues { entry -> entry.value.sumOf { it.amountMinor } }

    val chartColors = listOf(
        Color(0xFF6750A4),
        Color(0xFF625B71),
        Color(0xFF7D5260),
        Color(0xFFB3261E),
        Color(0xFF0061A4),
        Color(0xFF2E6B27),
        Color(0xFF825500),
        Color(0xFF006874),
        Color(0xFF984061)
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Financial Reports",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }

        // Summary Card
        item {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Total Income", style = MaterialTheme.typography.bodySmall)
                            Text(
                                MoneyFormatter.format(totalIncomeMinor),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column {
                            Text("Total Expense", style = MaterialTheme.typography.bodySmall)
                            Text(
                                MoneyFormatter.format(totalExpenseMinor),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Net Cash Flow:", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        Text(
                            MoneyFormatter.format(netFlowMinor),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Category Pie Chart Card
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Category Expense Pie Chart",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    if (categoryGrouped.isEmpty() || totalExpenseMinor <= 0) {
                        Text(
                            "No expenses logged to display pie chart.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CategoryPieChart(
                                categoryGrouped = categoryGrouped,
                                totalExpenseMinor = totalExpenseMinor,
                                colors = chartColors
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            // Legend
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                categoryGrouped.forEachIndexed { index, (name, amount) ->
                                    val color = chartColors[index % chartColors.size]
                                    val pct = (amount.toFloat() / totalExpenseMinor.toFloat() * 100).toInt()
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .background(color, CircleShape)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "$name ($pct%)",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Daily Expenditure Line Graph Card
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Daily Expenditure Line Graph",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    if (dailyExpenses.isEmpty()) {
                        Text(
                            "No daily expenses to display line graph.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        DailyExpenseLineGraph(
                            dailyExpenses = dailyExpenses,
                            lineColor = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Category Expense List Breakdown
        item {
            Text(
                text = "Expense Breakdown by Category",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        if (categoryGrouped.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "No expenses recorded for report.",
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else {
            items(categoryGrouped, key = { it.first }) { (categoryName, amountMinor) ->
                val progress = if (totalExpenseMinor > 0) (amountMinor.toFloat() / totalExpenseMinor.toFloat()) else 0f
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(categoryName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                            Text(MoneyFormatter.format(amountMinor), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CategoryPieChart(
    categoryGrouped: List<Pair<String, Long>>,
    totalExpenseMinor: Long,
    colors: List<Color>
) {
    Canvas(
        modifier = Modifier.size(180.dp)
    ) {
        var startAngle = -90f
        categoryGrouped.forEachIndexed { index, (_, amount) ->
            val sweepAngle = (amount.toFloat() / totalExpenseMinor.toFloat()) * 360f
            val color = colors[index % colors.size]
            drawArc(
                color = color,
                startAngle = startAngle,
                sweepAngle = sweepAngle,
                useCenter = true,
                size = Size(size.width, size.height)
            )
            startAngle += sweepAngle
        }
    }
}

@Composable
fun DailyExpenseLineGraph(
    dailyExpenses: Map<Int, Long>,
    lineColor: Color
) {
    val maxDay = 31
    val maxExpense = (dailyExpenses.values.maxOrNull() ?: 1L).coerceAtLeast(100L).toFloat()

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(160.dp)
            .padding(vertical = 8.dp)
    ) {
        val width = size.width
        val height = size.height
        val pointSpacing = width / (maxDay - 1)

        // Draw background grid lines
        for (i in 0..4) {
            val y = height * (i / 4f)
            drawLine(
                color = Color.LightGray.copy(alpha = 0.4f),
                start = Offset(0f, y),
                end = Offset(width, y),
                strokeWidth = 1.dp.toPx()
            )
        }

        val path = Path()
        var firstPoint = true

        for (day in 1..maxDay) {
            val expense = dailyExpenses[day] ?: 0L
            val x = (day - 1) * pointSpacing
            val y = height - ((expense.toFloat() / maxExpense) * (height - 20.dp.toPx())) - 10.dp.toPx()

            if (firstPoint) {
                path.moveTo(x, y)
                firstPoint = false
            } else {
                path.lineTo(x, y)
            }

            // Draw point dot for days with expense
            if (expense > 0) {
                drawCircle(
                    color = lineColor,
                    radius = 4.dp.toPx(),
                    center = Offset(x, y)
                )
            }
        }

        // Draw line chart path
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 3.dp.toPx())
        )
    }
}
