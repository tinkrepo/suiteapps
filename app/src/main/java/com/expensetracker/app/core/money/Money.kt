package com.expensetracker.app.core.money

import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

object MoneyFormatter {
    fun format(amountMinor: Long, currencyCode: String = "INR"): String {
        val amountMajor = amountMinor / 100.0
        val format = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
        try {
            format.currency = Currency.getInstance(currencyCode)
        } catch (_: Exception) {
            // fallback if currency string is unrecognized
        }
        return format.format(amountMajor)
    }

    fun parseToMinor(amountString: String): Long {
        val cleaned = amountString.replace("[^0-9.]".toRegex(), "")
        if (cleaned.isEmpty()) return 0L
        val doubleVal = cleaned.toDoubleOrNull() ?: 0.0
        return (doubleVal * 100).toLong()
    }
}
