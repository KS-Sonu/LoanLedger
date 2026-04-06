package com.loanledger.app.utils

import com.loanledger.app.data.local.RepaymentScheduleEntity
import java.util.Calendar
import java.util.UUID
import kotlin.math.pow
import kotlin.math.floor

object LoanCalculator {

    /**
     * Calculates simple interest.
     */
    fun calculateSimpleInterest(principal: Double, annualRate: Double, months: Int): Double {
        if (principal <= 0 || annualRate <= 0 || months <= 0) return 0.0
        // Formula: (principal * rate * time) / (12 * 100)
        return principal * (annualRate / 100) * (months / 12.0)
    }

    /**
     * Calculates compound interest, compounded monthly.
     */
    fun calculateCompoundInterest(principal: Double, annualRate: Double, months: Int): Double {
        if (principal <= 0 || annualRate <= 0 || months <= 0) return 0.0
        // Formula: P * (1 + r/n)^(nt) - P, where n=12
        val ratePerPeriod = annualRate / 1200.0 // (rate / (12 * 100))
        return principal * (1 + ratePerPeriod).pow(months.toDouble()) - principal
    }

    /**
     * Calculates the total amount to be repaid.
     */
    fun calculateTotalRepayable(principal: Double, interest: Double): Double {
        return principal + interest
    }

    /**
     * Calculates the Equated Monthly Installment (EMI).
     * Rounds DOWN to nearest whole rupee.
     */
    fun calculateMonthlyEMI(totalRepayable: Double, months: Int): Double {
        if (totalRepayable <= 0 || months <= 0) return 0.0
        return floor(totalRepayable / months)
    }

    /**
     * Calculates the last EMI which absorbs rounding differences.
     */
    fun calculateLastEMI(principal: Double, annualRate: Double, interestType: String, months: Int): Double {
        if (principal <= 0 || annualRate <= 0 || months <= 0) return 0.0
        val interest = if (interestType == "Compound") {
            calculateCompoundInterest(principal, annualRate, months)
        } else {
            calculateSimpleInterest(principal, annualRate, months)
        }
        val totalRepayable = calculateTotalRepayable(principal, interest)
        val roundedEMI = calculateMonthlyEMI(totalRepayable, months)
        return totalRepayable - (roundedEMI * (months - 1))
    }

    /**
     * Generates a list of monthly repayment schedule entities for a new loan.
     */
    fun generateRepaymentSchedule(
        loanId: String,
        startDateMillis: Long,
        principal: Double,
        annualRate: Double,
        interestType: String,
        months: Int
    ): List<RepaymentScheduleEntity> {
        if (months <= 0) return emptyList()
        
        val interest = if (interestType == "Compound") {
            calculateCompoundInterest(principal, annualRate, months)
        } else {
            calculateSimpleInterest(principal, annualRate, months)
        }
        val totalRepayable = calculateTotalRepayable(principal, interest)
        val roundedEMI = calculateMonthlyEMI(totalRepayable, months)
        val lastEMI = calculateLastEMI(principal, annualRate, interestType, months)
        
        val scheduleList = mutableListOf<RepaymentScheduleEntity>()
        val calendar = Calendar.getInstance().apply {
            timeInMillis = startDateMillis
        }

        for (i in 1..months) {
            calendar.add(Calendar.MONTH, 1)
            val amount = if (i == months) lastEMI else roundedEMI
            val scheduleItem = RepaymentScheduleEntity(
                id = UUID.randomUUID().toString(),
                loanId = loanId,
                dueDate = calendar.timeInMillis,
                amountDue = amount,
                status = "Pending",
                paidOn = null,
                syncStatus = 1 // Pending sync
            )
            scheduleList.add(scheduleItem)
        }
        return scheduleList
    }
}
