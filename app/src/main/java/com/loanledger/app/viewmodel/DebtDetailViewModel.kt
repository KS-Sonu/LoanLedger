package com.loanledger.app.viewmodel

import android.app.Application
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.loanledger.app.data.local.*
import com.loanledger.app.data.remote.FirebaseDataSource
import com.loanledger.app.data.repository.PaymentRepository
import com.loanledger.app.utils.DatabaseProvider
import com.loanledger.app.utils.LoanCalculator
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.UUID

class DebtDetailViewModel(application: Application) : AndroidViewModel(application) {
    private val database = DatabaseProvider.getDatabase(application)
    private val loanDao = database.loanDao()
    private val paymentDao = database.paymentDao()
    private val scheduleDao = database.repaymentScheduleDao()
    private val disputeDao = database.disputeDao()
    private val userDao = database.userDao()

    private val firebaseDataSource = FirebaseDataSource()
    private val paymentRepository = PaymentRepository(application, database, firebaseDataSource)
    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()

    private val _loanId = MutableStateFlow<String?>(null)

    val loan: StateFlow<LoanEntity?> = _loanId.flatMapLatest { id ->
        if (id == null) flowOf(null)
        else flow { emit(loanDao.getLoanById(id)) }.flowOn(Dispatchers.IO)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val lenderName: StateFlow<String> = loan.flatMapLatest { l ->
        if (l == null) flowOf("Lender")
        else flow { emit(userDao.getUserById(l.lenderId)?.name ?: "Lender") }.flowOn(Dispatchers.IO)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "Lender")

    val schedule: StateFlow<List<RepaymentScheduleEntity>> = _loanId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList())
        else scheduleDao.getScheduleByLoanId(id).flowOn(Dispatchers.IO)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val payments: StateFlow<List<PaymentEntity>> = _loanId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList())
        else paymentDao.getPaymentsByLoanId(id).flowOn(Dispatchers.IO)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val disputes: StateFlow<List<DisputeEntity>> = _loanId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList())
        else disputeDao.getDisputesByLoanId(id).flowOn(Dispatchers.IO)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val financialSummary = combine(loan, payments) { l, pList ->
        if (l == null) return@combine null
        
        val interest = if (l.interestType == "Compound") {
            LoanCalculator.calculateCompoundInterest(l.principalAmount, l.interestRate, l.durationMonths)
        } else {
            LoanCalculator.calculateSimpleInterest(l.principalAmount, l.interestRate, l.durationMonths)
        }
        val totalRepayable = l.principalAmount + interest
        val confirmedPaid = pList.filter { it.confirmedByLender && it.confirmedByBorrower }.sumOf { it.amount }
        val remaining = (totalRepayable - confirmedPaid).coerceAtLeast(0.0)
        
        Triple(totalRepayable, confirmedPaid, remaining)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // Dialog States
    var showDisputeDialog by mutableStateOf(false)
    var selectedPaymentForDispute by mutableStateOf<PaymentEntity?>(null)
    var disputeReason by mutableStateOf("")

    fun setLoanId(id: String) {
        _loanId.value = id
    }

    fun confirmPayment(payment: PaymentEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                // 1. Confirm Payment
                val updatedPayment = payment.copy(confirmedByBorrower = true, syncStatus = 1)
                paymentDao.update(updatedPayment)
                firebaseDataSource.savePayment(updatedPayment)

                // 2. Confirm linked EMIs
                paymentRepository.confirmEMIPayments(payment.loanId, payment.id)

                // 3. Auto-resolve specific dispute
                val openDispute = disputeDao.getOpenDisputeByPaymentId(payment.id)
                if (openDispute != null) {
                    val resolvedDispute = openDispute.copy(
                        status = "self-resolved",
                        adminNote = "Borrower confirmed payment from Detail - auto resolved",
                        syncStatus = 1
                    )
                    disputeDao.update(resolvedDispute)
                    firestore.collection("disputes").document(resolvedDispute.id).set(resolvedDispute).await()

                    val remaining = disputeDao.getDisputesByLoanIdSync(payment.loanId)
                        .filter { it.status.lowercase() == "open" }

                    if (remaining.isEmpty()) {
                        val currentLoan = loan.value
                        if (currentLoan?.status?.lowercase() == "disputed") {
                            loanDao.updateLoanStatus(payment.loanId, "Active")
                            firebaseDataSource.saveLoan(currentLoan.copy(status = "Active"))
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e("DebtDetailVM", "Confirm error", e)
            }
        }
    }

    fun raiseDispute() {
        val payment = selectedPaymentForDispute ?: return
        val currentLoanId = _loanId.value ?: return
        if (disputeReason.isBlank()) return

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val dispute = DisputeEntity(
                    id = UUID.randomUUID().toString(),
                    loanId = currentLoanId,
                    paymentId = payment.id,
                    raisedBy = auth.currentUser?.uid ?: "",
                    reason = disputeReason,
                    status = "Open",
                    createdAt = System.currentTimeMillis(),
                    syncStatus = 1
                )
                disputeDao.insert(dispute)
                firestore.collection("disputes").document(dispute.id).set(dispute).await()

                loanDao.updateLoanStatus(currentLoanId, "disputed")
                val l = loanDao.getLoanById(currentLoanId)
                l?.let { firebaseDataSource.saveLoan(it.copy(status = "disputed")) }

                // Revert 'awaiting' EMIs back to 'pending'
                val schedules = scheduleDao.getScheduleByLoanIdSync(currentLoanId)
                schedules.filter { it.status.lowercase() == "awaiting" }.forEach { schedule ->
                    val reverted = schedule.copy(status = "pending", syncStatus = 1)
                    scheduleDao.updateScheduleRow(reverted)
                    firebaseDataSource.saveRepaymentSchedule(reverted)
                }

                withContext(Dispatchers.Main) {
                    showDisputeDialog = false
                    disputeReason = ""
                    selectedPaymentForDispute = null
                }
            } catch (e: Exception) {
                Log.e("DebtDetailVM", "Dispute error", e)
            }
        }
    }
}
