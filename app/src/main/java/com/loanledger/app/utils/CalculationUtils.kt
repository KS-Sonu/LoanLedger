package com.loanledger.app.utils

import kotlin.math.pow

object CalculationUtils {

    fun calculateSimpleInterest(principal: Double, annualRate: Double, months: Int): Double {
        return (principal * (annualRate / 100) * (months / 12.0))
    }

    fun calculateCompoundInterest(principal: Double, annualRate: Double, months: Int): Double {
        // Compound monthly: A = P(1 + r/n)^(nt)
        val ratePerMonth = (annualRate / 100) / 12
        return principal * (1 + ratePerMonth).pow(months) - principal
    }

    fun calculateEMI(principal: Double, annualRate: Double, months: Int, isCompound: Boolean): Double {
        if (principal <= 0 || annualRate <= 0 || months <= 0) return 0.0
        
        val totalInterest = if (isCompound) {
            calculateCompoundInterest(principal, annualRate, months)
        } else {
            calculateSimpleInterest(principal, annualRate, months)
        }
        
        return (principal + totalInterest) / months
    }
}
