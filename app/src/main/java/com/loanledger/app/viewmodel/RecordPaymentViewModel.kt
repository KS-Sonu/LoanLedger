package com.loanledger.app.viewmodel

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.loanledger.app.data.local.LoanEntity
import com.loanledger.app.data.local.PaymentEntity
import com.loanledger.app.data.local.RepaymentScheduleEntity
import com.loanledger.app.data.remote.FirebaseDataSource
import com.loanledger.app.data.repository.PaymentRepository
import com.loanledger.app.utils.DatabaseProvider
import com.loanledger.app.utils.LoanCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

sealed class PaymentUiState {
    object Idle : PaymentUiState()
    object Loading : PaymentUiState()
    data class Success(val amountPaid: Double, val affectedSchedules: List<RepaymentScheduleEntity>, val nextSchedule: RepaymentScheduleEntity?) : PaymentUiState()
    data class Error(val message: String) : PaymentUiState()
}

class RecordPaymentViewModel(application: Application) : AndroidViewModel(application) {

    private val database = DatabaseProvider.getDatabase(application)
    private val paymentRepository = PaymentRepository(application, database, FirebaseDataSource())

    // UI State
    var uiState by mutableStateOf<PaymentUiState>(PaymentUiState.Idle)
        private set

    // Loan Info
    var remainingBalance by mutableStateOf(0.0)
    var monthlyEmi by mutableStateOf(0.0)
    private var currentLoan: LoanEntity? = null

    // Form State
    var amount by mutableStateOf("")
    var paymentDate by mutableStateOf(System.currentTimeMillis())
    var paymentMode by mutableStateOf("Cash") // Cash, UPI, Bank Transfer, Cheque
    var referenceNumber by mutableStateOf("")
    var chequeNumber by mutableStateOf("")
    var notes by mutableStateOf("")

    fun loadLoanDetails(loanId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val loan = database.loanDao().getLoanById(loanId)
            currentLoan = loan
            if (loan != null) {
                val interest = if (loan.interestType == "Compound") {
                    LoanCalculator.calculateCompoundInterest(loan.principalAmount, loan.interestRate, loan.durationMonths)
                } else {
                    LoanCalculator.calculateSimpleInterest(loan.principalAmount, loan.interestRate, loan.durationMonths)
                }
                val totalRepayable = loan.principalAmount + interest
                val payments = database.paymentDao().getPaymentsByLoanId(loanId).first()
                val totalPaid = payments.filter { it.confirmedByLender && it.confirmedByBorrower }.sumOf { it.amount }
                
                withContext(Dispatchers.Main) {
                    remainingBalance = (totalRepayable - totalPaid).coerceAtLeast(0.0)
                    monthlyEmi = LoanCalculator.calculateMonthlyEMI(totalRepayable, loan.durationMonths)
                }
            }
        }
    }

    fun savePayment(loanId: String) {
        val paymentAmount = amount.toDoubleOrNull() ?: 0.0
        if (paymentAmount <= 0) return

        viewModelScope.launch(Dispatchers.IO) {
            withContext(Dispatchers.Main) {
                uiState = PaymentUiState.Loading
            }

            try {
                val payment = PaymentEntity(
                    id = UUID.randomUUID().toString(),
                    loanId = loanId,
                    amount = paymentAmount,
                    paymentMode = paymentMode,
                    proofImageUrl = null, // Storage upload disabled
                    referenceNumber = when (paymentMode) {
                        "Bank Transfer" -> referenceNumber
                        "Cheque" -> chequeNumber
                        "UPI" -> referenceNumber // Manual UPI ID
                        else -> null
                    },
                    confirmedByLender = true,
                    confirmedByBorrower = false,
                    paymentDate = paymentDate,
                    notes = notes,
                    syncStatus = 1
                )

                paymentRepository.createPayment(payment)

                val updatedSchedules = database.repaymentScheduleDao()
                    .getScheduleByLoanIdSync(loanId)
                    .sortedBy { it.dueDate }

                val affected = updatedSchedules.filter {
                    it.paidOn != null && (System.currentTimeMillis() - it.paidOn!!) < 300000
                }
                val next = updatedSchedules.find {
                    it.status == "pending" || it.status == "partial" || it.status == "overdue"
                }

                withContext(Dispatchers.Main) {
                    uiState = PaymentUiState.Success(paymentAmount, affected, next)
                }

            } catch (e: Exception) {
                Log.e("RecordPayment", "Failed to save", e)
                withContext(Dispatchers.Main) {
                    uiState = PaymentUiState.Error(
                        e.localizedMessage ?: "Unknown error occurred"
                    )
                }
            }
        }
    }

    fun resetState() {
        uiState = PaymentUiState.Idle
    }
}
