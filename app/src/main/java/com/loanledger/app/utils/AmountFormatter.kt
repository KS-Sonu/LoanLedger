package com.loanledger.app.utils

import java.text.DecimalFormat
import java.text.NumberFormat
import java.util.Locale

object AmountFormatter {

    /**
     * Formats amounts in Indian style (K for thousands, L for lakhs).
     * 0.0 -> ₹0
     * < 1000 -> ₹999
     * 1000 - 99999 -> ₹50K, ₹5.5K
     * >= 100000 -> ₹1.05L, ₹2.1L
     */
    fun formatIndianAmount(amount: Double): String {
        return when {
            amount == 0.0 -> "₹0"
            amount < 1000 -> "₹${amount.toInt()}"
            amount < 100000 -> {
                val kValue = amount / 1000.0
                "₹${DecimalFormat("#.#").format(kValue)}K"
            }
            else -> {
                val lValue = amount / 100000.0
                "₹${DecimalFormat("#.##").format(lValue)}L"
            }
        }
    }

    /**
     * Formats amounts with Indian currency style (e.g., ₹1,00,000.00).
     */
    fun formatIndianCurrency(amount: Double): String {
        val formatter = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
        formatter.minimumFractionDigits = 2
        formatter.maximumFractionDigits = 2
        return formatter.format(amount)
    }
}
