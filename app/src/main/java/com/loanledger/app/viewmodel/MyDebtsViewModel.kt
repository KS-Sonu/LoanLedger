package com.loanledger.app.viewmodel

import android.app.Application
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.loanledger.app.data.local.*
import com.loanledger.app.utils.DatabaseModule
import com.loanledger.app.utils.LoanCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

data class DebtUiModel(
    val loan: LoanEntity,
    val lenderName: String,
    val totalPaid: Double,
    val totalRepayable: Double,
    val nextDueDate: Long?,
    val monthlyEmi: Double
)

class MyDebtsViewModel(application: Application) : AndroidViewModel(application) {
    private val loanDao = DatabaseModule.provideLoanDao(application)
    private val paymentDao = DatabaseModule.providePaymentDao(application)
    private val scheduleDao = DatabaseModule.provideRepaymentScheduleDao(application)
    private val userDao = DatabaseModule.provideUserDao(application)
    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()

    private val borrowerId = auth.currentUser?.uid ?: ""

    val selectedFilter = MutableStateFlow("All")

    private val _debts = MutableStateFlow<List<DebtUiModel>>(emptyList())
    
    val filteredDebts: Flow<List<DebtUiModel>> = combine(_debts, selectedFilter) { debts, filter ->
        when (filter) {
            "Active" -> debts.filter { it.loan.status.lowercase() == "active" }
            "Completed" -> debts.filter { it.loan.status.lowercase() == "completed" }
            "Overdue" -> debts.filter { it.loan.status.lowercase() == "overdue" }
            "Disputed" -> debts.filter { it.loan.status.lowercase() == "disputed" }
            else -> debts
        }
    }.flowOn(Dispatchers.IO)

    init {
        if (borrowerId.isNotEmpty()) {
            loadDebts()
        }
    }

    private fun loadDebts() {
        viewModelScope.launch(Dispatchers.IO) {
            loanDao.getLoansByBorrowerId(borrowerId).collect { loans ->
                val uiModels = loans.map { loan ->
                    val isCompleted = loan.status.lowercase() == "completed"
                    
                    val interest = if (loan.interestType == "Compound") {
                        LoanCalculator.calculateCompoundInterest(loan.principalAmount, loan.interestRate, loan.durationMonths)
                    } else {
                        LoanCalculator.calculateSimpleInterest(loan.principalAmount, loan.interestRate, loan.durationMonths)
                    }
                    val totalRepayable = loan.principalAmount + interest
                    val emi = LoanCalculator.calculateMonthlyEMI(totalRepayable, loan.durationMonths)

                    // 1. Fix totalPaid calculation for completed loans
                    val confirmedPaid = if (isCompleted) {
                        totalRepayable
                    } else {
                        val payments = paymentDao.getPaymentsByLoanId(loan.id).first()
                        payments.filter { it.confirmedByLender && it.confirmedByBorrower }.sumOf { it.amount }
                    }

                    val schedules = scheduleDao.getScheduleByLoanId(loan.id).first()
                    val nextDue = schedules
                        .filter { it.status.lowercase() == "pending" || it.status.lowercase() == "partial" || it.status.lowercase() == "overdue" }
                        .minByOrNull { it.dueDate }?.dueDate

                    var lenderName = userDao.getUserById(loan.lenderId)?.name ?: "Lender"
                    if (lenderName == "Lender") {
                        fetchAndCacheLenderName(loan.lenderId)
                    }

                    DebtUiModel(
                        loan = loan,
                        lenderName = lenderName,
                        totalPaid = confirmedPaid,
                        totalRepayable = totalRepayable,
                        nextDueDate = nextDue,
                        monthlyEmi = emi
                    )
                }
                _debts.value = uiModels
            }
        }
    }

    private suspend fun fetchAndCacheLenderName(lenderId: String) {
        try {
            val doc = firestore.collection("users").document(lenderId).get().await()
            val name = doc.getString("name")
            if (name != null) {
                val email = doc.getString("email") ?: ""
                val phone = doc.getString("phone") ?: ""
                val role = doc.getString("role") ?: "Lender"
                userDao.insert(UserEntity(id = lenderId, name = name, email = email, phone = phone, role = role))
            }
        } catch (e: Exception) {}
    }
}
