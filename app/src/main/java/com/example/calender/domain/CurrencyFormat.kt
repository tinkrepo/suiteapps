package com.example.calender.domain

import java.text.NumberFormat
import java.util.Locale

object CurrencyFormat {
    private val inrFormat: NumberFormat by lazy {
        NumberFormat.getNumberInstance(Locale.Builder().setLanguage("en").setRegion("IN").build()).apply {
            maximumFractionDigits = 0
        }
    }

    fun formatInr(amount: Double): String {
        if (amount <= 0.0) return "₹0"
        return "₹${inrFormat.format(amount)}"
    }
}
