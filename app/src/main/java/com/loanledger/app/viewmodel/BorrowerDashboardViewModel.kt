package com.loanledger.app.viewmodel

import android.app.Application
import android.util.Log
import android.widget.Toast
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.loanledger.app.data.local.*
import com.loanledger.app.data.remote.FirebaseDataSource
import com.loanledger.app.data.remote.User
import com.loanledger.app.utils.AmountFormatter
import com.loanledger.app.utils.DatabaseModule
import com.loanledger.app.utils.LoanCalculator
import com.loanledger.app.utils.NotificationHelper
import com.loanledger.app.data.repository.PaymentRepository
import com.loanledger.app.utils.DatabaseProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.UUID

data class PendingConfirmation(
    val payment: PaymentEntity,
    val lenderName: String
)

class BorrowerDashboardViewModel(application: Application) : AndroidViewModel(application) {
    private val database = DatabaseProvider.getDatabase(application)
    private val loanDao = database.loanDao()
    private val paymentDao = database.paymentDao()
    private val scheduleDao = database.repaymentScheduleDao()
    private val disputeDao = database.disputeDao()
    
    private val firebaseDataSource = FirebaseDataSource()
    private val paymentRepository = PaymentRepository(application, database, firebaseDataSource)
    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()

    private val _userName = MutableStateFlow("Borrower")
    val userName: StateFlow<String> = _userName.asStateFlow()

    private val borrowerId = auth.currentUser?.uid ?: ""

    private val activeLoans: Flow<List<LoanEntity>> = if (borrowerId.isNotEmpty()) {
        loanDao.getLoansByBorrowerId(borrowerId).map { loans ->
            loans.filter { it.status.lowercase() in listOf("active", "overdue", "disputed") }
        }
    } else flowOf(emptyList())

    // 1. TOTAL DEBT
    val totalDebt: Flow<Double> = activeLoans.map { loans ->
        loans.sumOf { loan ->
            val interest = if (loan.interestType == "Compound") {
                LoanCalculator.calculateCompoundInterest(loan.principalAmount, loan.interestRate, loan.durationMonths)
            } else {
                LoanCalculator.calculateSimpleInterest(loan.principalAmount, loan.interestRate, loan.durationMonths)
            }
            loan.principalAmount + interest
        }
    }.flowOn(Dispatchers.IO)

    // 2. NEXT DUE
    val nextDue: Flow<Pair<Double, Long>?> = activeLoans.flatMapLatest { loans ->
        if (loans.isEmpty()) return@flatMapLatest flowOf(null)
        val scheduleFlows = loans.map { scheduleDao.getScheduleByLoanId(it.id) }
        combine(scheduleFlows) { allSchedules ->
            allSchedules.flatMap { it }
                .filter { it.status.lowercase() == "pending" || it.status.lowercase() == "partial" }
                .minByOrNull { it.dueDate }
                ?.let { 
                    val amount = if (it.status.lowercase() == "partial") it.amountRemaining else it.amountDue
                    amount to it.dueDate
                }
        }
    }.flowOn(Dispatchers.IO)

    // 3. OVERDUE
    val overdueAmount: Flow<Double> = activeLoans.flatMapLatest { loans ->
        if (loans.isEmpty()) return@flatMapLatest flowOf(0.0)
        val scheduleFlows = loans.map { scheduleDao.getScheduleByLoanId(it.id) }
        combine(scheduleFlows) { allSchedules ->
            allSchedules.flatMap { it }
                .filter { it.status.lowercase() == "overdue" }
                .sumOf { it.amountRemaining }
        }
    }.flowOn(Dispatchers.IO)

    // 4. PENDING CONFIRMATIONS
    val pendingConfirmations: Flow<List<PendingConfirmation>> = activeLoans.flatMapLatest { loans ->
        if (loans.isEmpty()) return@flatMapLatest flowOf(emptyList())
        val loanIds = loans.map { it.id }
        paymentDao.getPaymentsForLoanIds(loanIds).map { payments ->
            payments.filter { it.confirmedByLender && !it.confirmedByBorrower }.map { payment ->
                val loan = loans.find { it.id == payment.loanId }
                PendingConfirmation(payment, loan?.borrowerName ?: "Lender")
            }
        }
    }.flatMapLatest { confirmations ->
        flow {
            val enriched = confirmations.map { conf ->
                val lenderName = fetchLenderName(conf.payment.loanId)
                conf.copy(lenderName = lenderName)
            }
            emit(enriched)
        }
    }.flowOn(Dispatchers.IO)

    // 5. RECENT ACTIVITY
    val recentActivity: Flow<List<PaymentEntity>> = activeLoans.flatMapLatest { loans ->
        if (loans.isEmpty()) return@flatMapLatest flowOf(emptyList())
        val loanIds = loans.map { it.id }
        paymentDao.getPaymentsForLoanIds(loanIds).map { payments ->
            payments.filter { it.confirmedByLender && it.confirmedByBorrower }
                .sortedByDescending { it.paymentDate }
                .take(3)
        }
    }.flowOn(Dispatchers.IO)

    private suspend fun fetchLenderName(loanId: String): String {
        return try {
            val loan = loanDao.getLoanById(loanId)
            val lenderId = loan?.lenderId ?: return "Lender"
            val doc = firestore.collection("users").document(lenderId).get().await()
            doc.getString("name") ?: "Lender"
        } catch (e: Exception) {
            "Lender"
        }
    }

    init {
        fetchUserInfo()
    }

    private fun fetchUserInfo() {
        if (borrowerId.isEmpty()) return
        viewModelScope.launch {
            try {
                val doc = firestore.collection("users").document(borrowerId).get().await()
                _userName.value = doc.getString("name") ?: "Borrower"
            } catch (e: Exception) {
                Log.e("BorrowerDashboardVM", "Error fetching user info", e)
            }
        }
    }

    fun confirmPayment(payment: PaymentEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                // 1. Confirm Payment
                val updatedPayment = payment.copy(confirmedByBorrower = true, syncStatus = 1)
                paymentDao.update(updatedPayment)
                firebaseDataSource.savePayment(updatedPayment)

                // 2. Confirm linked EMIs in repayment schedule
                paymentRepository.confirmEMIPayments(payment.loanId, payment.id)

                // 3. Check for Open Disputes to Auto-Resolve specifically for THIS payment
                val openDispute = disputeDao.getOpenDisputeByPaymentId(payment.id)
                
                if (openDispute != null) {
                    val resolvedDispute = openDispute.copy(
                        status = "self-resolved",
                        adminNote = "Borrower confirmed payment after raising dispute — auto resolved",
                        syncStatus = 1
                    )
                    disputeDao.update(resolvedDispute)
                    firestore.collection("disputes").document(resolvedDispute.id).set(resolvedDispute).await()

                    // Check if any other open disputes remain for this loan
                    val remainingOpenDisputes = disputeDao.getDisputesByLoanIdSync(payment.loanId)
                        .filter { it.status.lowercase() == "open" }
                    
                    // Only reset loan status if THIS was the last open dispute
                    if (remainingOpenDisputes.isEmpty()) {
                        val loan = loanDao.getLoanById(payment.loanId)
                        if (loan?.status?.lowercase() == "disputed") {
                            loanDao.updateLoanStatus(payment.loanId, "Active")
                            firebaseDataSource.saveLoan(loan.copy(status = "Active"))
                        }
                    }

                    withContext(Dispatchers.Main) {
                        Toast.makeText(getApplication(), "Payment confirmed. Dispute auto-resolved.", Toast.LENGTH_LONG).show()
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(getApplication(), "Payment confirmed successfully", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                Log.e("BorrowerVM", "Confirmation error", e)
            }
        }
    }

    var showDisputeDialog by mutableStateOf(false)
    var selectedPaymentForDispute by mutableStateOf<PaymentEntity?>(null)
    var disputeReason by mutableStateOf("")

    fun raiseDispute() {
        val payment = selectedPaymentForDispute ?: return
        if (disputeReason.isBlank()) return
        
        viewModelScope.launch(Dispatchers.IO) {
            try {
                // 1. Save Dispute with paymentId
                val dispute = DisputeEntity(
                    id = UUID.randomUUID().toString(),
                    loanId = payment.loanId,
                    paymentId = payment.id,
                    raisedBy = borrowerId,
                    reason = disputeReason,
                    status = "Open",
                    createdAt = System.currentTimeMillis(),
                    syncStatus = 1
                )
                disputeDao.insert(dispute)
                firestore.collection("disputes").document(dispute.id).set(dispute).await()

                // 2. Update Loan Status
                loanDao.updateLoanStatus(payment.loanId, "disputed")
                val loan = loanDao.getLoanById(payment.loanId)
                loan?.let { firebaseDataSource.saveLoan(it.copy(status = "disputed")) }

                // 3. Send Notification
                if (loan != null) {
                    val lenderDoc = firestore.collection("users").document(loan.lenderId).get().await()
                    val lenderToken = lenderDoc.getString("fcmToken")
                    
                    if (!lenderToken.isNullOrBlank()) {
                        val amountStr = AmountFormatter.formatIndianAmount(payment.amount)
                        val title = "Payment Disputed"
                        val body = "${userName.value} disputed your payment record of $amountStr. Please review."
                        NotificationHelper.sendPushNotification(lenderToken, title, body)
                    }
                }

                // 4. Revert any 'awaiting' schedules back to 'pending'
                val schedules = scheduleDao.getScheduleByLoanIdSync(payment.loanId)
                schedules.filter { it.status.lowercase() == "awaiting" }.forEach { schedule ->
                    val revertedSchedule = schedule.copy(status = "pending", syncStatus = 1)
                    scheduleDao.updateScheduleRow(revertedSchedule)
                    firebaseDataSource.saveRepaymentSchedule(revertedSchedule)
                }

                withContext(Dispatchers.Main) {
                    showDisputeDialog = false
                    disputeReason = ""
                    selectedPaymentForDispute = null
                }
            } catch (e: Exception) {
                Log.e("BorrowerDashboardVM", "Error raising dispute", e)
            }
        }
    }
}
