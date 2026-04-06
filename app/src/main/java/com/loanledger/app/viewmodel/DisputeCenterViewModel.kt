package com.loanledger.app.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestore
import com.loanledger.app.data.local.*
import com.loanledger.app.utils.AmountFormatter
import com.loanledger.app.utils.DatabaseProvider
import com.loanledger.app.utils.NotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.UUID

data class DisputeUiModel(
    val dispute: DisputeEntity,
    val borrowerName: String,
    val lenderName: String,
    val loan: LoanEntity? = null,
    val payment: PaymentEntity? = null
)

class DisputeCenterViewModel(application: Application) : AndroidViewModel(application) {
    private val database = DatabaseProvider.getDatabase(application)
    private val disputeDao = database.disputeDao()
    private val loanDao = database.loanDao()
    private val userDao = database.userDao()
    private val paymentDao = database.paymentDao()
    private val scheduleDao = database.repaymentScheduleDao()
    private val notificationDao = database.notificationDao()
    private val firestore = FirebaseFirestore.getInstance()

    val selectedFilter = MutableStateFlow("All")

    private val _disputes = MutableStateFlow<List<DisputeUiModel>>(emptyList())
    
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val filteredDisputes: Flow<List<DisputeUiModel>> = combine(_disputes, selectedFilter) { list, filter ->
        when (filter) {
            "Open" -> list.filter { it.dispute.status.equals("Open", ignoreCase = true) }
            "Resolved" -> list.filter { it.dispute.status.equals("admin-resolved", ignoreCase = true) || it.dispute.status.equals("self-resolved", ignoreCase = true) }
            "Pending Info" -> list.filter { it.dispute.status.equals("pending-info", ignoreCase = true) }
            else -> list
        }
    }.flowOn(Dispatchers.IO)

    val openDisputeCount: StateFlow<Int> = _disputes.map { list ->
        list.count { it.dispute.status.equals("Open", ignoreCase = true) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val _selectedDisputeId = MutableStateFlow<String?>(null)
    
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val selectedDispute: StateFlow<DisputeUiModel?> = _selectedDisputeId.flatMapLatest { id ->
        if (id == null) flowOf(null)
        else {
            flow<DisputeUiModel?> {
                val dispute = withContext(Dispatchers.IO) { database.disputeDao().getAllDisputes().firstOrNull()?.find { it.id == id } }
                if (dispute != null) {
                    val loan = withContext(Dispatchers.IO) { loanDao.getLoanById(dispute.loanId) }
                    val borrower = withContext(Dispatchers.IO) { userDao.getUserById(dispute.raisedBy) }
                    val lender = if (loan != null) withContext(Dispatchers.IO) { userDao.getUserById(loan.lenderId) } else null
                    
                    val payment = getPaymentForDispute(dispute.paymentId)
                    
                    emit(DisputeUiModel(
                        dispute = dispute,
                        borrowerName = borrower?.name ?: "Borrower",
                        lenderName = lender?.name ?: "Lender",
                        loan = loan,
                        payment = payment
                    ))
                } else {
                    emit(null)
                }
            }
        }
    }.flowOn(Dispatchers.IO).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    init {
        loadDisputes()
    }

    private fun loadDisputes() {
        viewModelScope.launch(Dispatchers.IO) {
            disputeDao.getAllDisputes().collect { disputes ->
                val uiModels = disputes.map { dispute ->
                    val loan = loanDao.getLoanById(dispute.loanId)
                    val raiser = userDao.getUserById(dispute.raisedBy)
                    val borrowerName = raiser?.name ?: "Borrower"
                    val lenderName = if (loan != null) userDao.getUserById(loan.lenderId)?.name ?: "Lender" else "Lender"
                    
                    val payment = if (!dispute.paymentId.isNullOrBlank()) {
                        paymentDao.getPaymentById(dispute.paymentId)
                    } else null

                    DisputeUiModel(
                        dispute = dispute,
                        borrowerName = borrowerName,
                        lenderName = lenderName,
                        loan = loan,
                        payment = payment
                    )
                }
                _disputes.value = uiModels.sortedByDescending { it.dispute.createdAt }
            }
        }
    }

    fun setSelectedDispute(id: String?) {
        _selectedDisputeId.value = id
    }

    suspend fun getPaymentForDispute(paymentId: String): PaymentEntity? = withContext(Dispatchers.IO) {
        if (paymentId.isBlank()) return@withContext null
        
        var payment = paymentDao.getPaymentById(paymentId)
        
        if (payment == null) {
            try {
                val doc = firestore.collection("payments").document(paymentId).get().await()
                if (doc.exists()) {
                    payment = PaymentEntity(
                        id = doc.id,
                        loanId = doc.getString("loanId") ?: "",
                        amount = doc.getDouble("amount") ?: 0.0,
                        paymentMode = doc.getString("paymentMode") ?: "Cash",
                        proofImageUrl = doc.getString("proofImageUrl"),
                        referenceNumber = doc.getString("referenceNumber"),
                        confirmedByLender = doc.getBoolean("confirmedByLender") ?: false,
                        confirmedByBorrower = doc.getBoolean("confirmedByBorrower") ?: false,
                        paymentDate = doc.getLong("paymentDate") ?: System.currentTimeMillis(),
                        notes = doc.getString("notes"),
                        syncStatus = 0
                    )
                    paymentDao.insert(payment!!)
                }
            } catch (e: Exception) {
                Log.e("DisputeCenterVM", "Error fetching payment from Firestore", e)
            }
        }
        payment
    }

    fun ruleInFavorOfLender(disputeId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val dispute = withContext(Dispatchers.IO) { database.disputeDao().getAllDisputes().first().find { it.id == disputeId } } ?: return@launch
                val loanId = dispute.loanId
                val paymentId = dispute.paymentId

                val payment = getPaymentForDispute(paymentId)
                if (payment != null) {
                    val confirmedPayment = payment.copy(
                        confirmedByLender = true,
                        confirmedByBorrower = true,
                        syncStatus = 1
                    )
                    paymentDao.update(confirmedPayment)
                    firestore.collection("payments").document(paymentId).set(confirmedPayment).await()

                    val schedules = scheduleDao.getScheduleByLoanIdSync(loanId)
                    schedules.filter { it.status.lowercase() == "awaiting" }.forEach { schedule ->
                        val confirmedSchedule = schedule.copy(status = "paid", syncStatus = 1)
                        scheduleDao.updateScheduleRow(confirmedSchedule)
                        firestore.collection("repayment_schedules").document(schedule.id).set(confirmedSchedule).await()
                    }
                }

                val updatedDispute = dispute.copy(status = "admin-resolved", adminNote = "Admin ruled in favor of lender", syncStatus = 1)
                disputeDao.update(updatedDispute)
                firestore.collection("disputes").document(disputeId).set(updatedDispute).await()

                val loan = loanDao.getLoanById(loanId)
                if (loan != null) {
                    val updatedLoan = loan.copy(status = "active", syncStatus = 1)
                    loanDao.update(updatedLoan)
                    firestore.collection("loans").document(loanId).set(updatedLoan).await()
                }

                checkAndUpdateLoanStatus(loanId)

                val amountStr = if (payment != null) AmountFormatter.formatIndianCurrency(payment.amount) else "the disputed payment"
                val borrower = userDao.getUserById(dispute.raisedBy)
                val lender = if (loan != null) userDao.getUserById(loan.lenderId) else null
                
                val finalUiModel = DisputeUiModel(updatedDispute, borrower?.name ?: "Borrower", lender?.name ?: "Lender", loan, payment)
                
                sendResolutionNotifications(
                    uiModel = finalUiModel,
                    lenderTitle = "Dispute Resolved in Your Favor",
                    lenderMsg = "Admin confirmed your payment record of $amountStr is correct. Payment is now fully confirmed.",
                    borrowerTitle = "Dispute Resolved",
                    borrowerMsg = "Admin reviewed and confirmed the payment of $amountStr recorded by lender is correct. Your account has been updated."
                )

            } catch (e: Exception) {
                Log.e("DisputeCenterVM", "Error ruling for lender", e)
            }
        }
    }

    fun ruleInFavorOfBorrower(disputeId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val dispute = withContext(Dispatchers.IO) { database.disputeDao().getAllDisputes().first().find { it.id == disputeId } } ?: return@launch
                val loanId = dispute.loanId
                val paymentId = dispute.paymentId

                val payment = getPaymentForDispute(paymentId)
                if (payment != null) {
                    val invalidatedPayment = payment.copy(
                        confirmedByLender = false,
                        confirmedByBorrower = false,
                        syncStatus = 1
                    )
                    paymentDao.update(invalidatedPayment)
                    firestore.collection("payments").document(paymentId).set(invalidatedPayment).await()

                    val schedules = scheduleDao.getScheduleByLoanIdSync(loanId)
                    schedules.filter { 
                        it.status.lowercase() == "awaiting" || (it.paidOn != null && Math.abs(it.paidOn!! - payment.paymentDate) < 10000)
                    }.forEach { schedule ->
                        val reverted = schedule.copy(
                            status = "pending",
                            paidOn = null,
                            amountPaid = 0.0,
                            amountRemaining = schedule.amountDue,
                            syncStatus = 1
                        )
                        scheduleDao.updateScheduleRow(reverted)
                        firestore.collection("repayment_schedules").document(reverted.id).set(reverted).await()
                    }
                }

                val updatedDispute = dispute.copy(status = "admin-resolved", adminNote = "Admin ruled in favor of borrower", syncStatus = 1)
                disputeDao.update(updatedDispute)
                firestore.collection("disputes").document(disputeId).set(updatedDispute).await()

                val loan = loanDao.getLoanById(loanId)
                if (loan != null) {
                    val updatedLoan = loan.copy(status = "active", syncStatus = 1)
                    loanDao.update(updatedLoan)
                    firestore.collection("loans").document(loanId).set(updatedLoan).await()
                }

                val amountStr = if (payment != null) AmountFormatter.formatIndianCurrency(payment.amount) else "the disputed payment"
                val borrower = userDao.getUserById(dispute.raisedBy)
                val lender = if (loan != null) userDao.getUserById(loan.lenderId) else null
                
                val finalUiModel = DisputeUiModel(updatedDispute, borrower?.name ?: "Borrower", lender?.name ?: "Lender", loan, payment)
                
                sendResolutionNotifications(
                    uiModel = finalUiModel,
                    lenderTitle = "Dispute Resolved — Action Required",
                    lenderMsg = "Admin ruled in favor of borrower. Your payment record of $amountStr for ${finalUiModel.borrowerName} has been invalidated. Please re-record the correct payment amount in the app.",
                    borrowerTitle = "Dispute Resolved in Your Favor",
                    borrowerMsg = "Admin ruled in your favor. The payment record of $amountStr has been removed. Your remaining balance is updated. The lender will re-record the correct amount."
                )

            } catch (e: Exception) {
                Log.e("DisputeCenterVM", "Error ruling for borrower", e)
            }
        }
    }

    fun requestMoreInfo(disputeId: String, infoNeeded: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val dispute = withContext(Dispatchers.IO) { database.disputeDao().getAllDisputes().first().find { it.id == disputeId } } ?: return@launch
                val updatedDispute = dispute.copy(
                    status = "pending-info",
                    adminNote = infoNeeded,
                    syncStatus = 1
                )
                disputeDao.update(updatedDispute)
                firestore.collection("disputes").document(disputeId).set(updatedDispute).await()
                
                val loan = withContext(Dispatchers.IO) { loanDao.getLoanById(dispute.loanId) }
                val borrower = withContext(Dispatchers.IO) { userDao.getUserById(dispute.raisedBy) }
                val lender = if (loan != null) withContext(Dispatchers.IO) { userDao.getUserById(loan.lenderId) } else null
                val payment = getPaymentForDispute(dispute.paymentId)
                
                val uiModel = DisputeUiModel(dispute, borrower?.name ?: "Borrower", lender?.name ?: "Lender", loan, payment)
                sendResolutionNotifications(
                    uiModel, 
                    "Dispute Center Update",
                    "Information Required: Admin is requesting more information regarding dispute: $infoNeeded",
                    "Dispute Center Update",
                    "Information Required: Admin is requesting more information regarding your dispute: $infoNeeded"
                )
            } catch (e: Exception) {
                Log.e("DisputeCenterVM", "Error requesting info", e)
            }
        }
    }

    fun submitFollowUpResponse(disputeId: String, response: String, role: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val dispute = withContext(Dispatchers.IO) { database.disputeDao().getAllDisputes().first().find { it.id == disputeId } } ?: return@launch

                val updatedDispute = if (role.equals("Lender", ignoreCase = true)) {
                    dispute.copy(lenderResponse = response, status = "Open", syncStatus = 1)
                } else {
                    dispute.copy(borrowerResponse = response, status = "Open", syncStatus = 1)
                }

                disputeDao.update(updatedDispute)
                firestore.collection("disputes").document(disputeId).set(updatedDispute).await()

                Log.d("DisputeCenterVM", "Follow-up submitted by $role. Status set back to Open.")
            } catch (e: Exception) {
                Log.e("DisputeCenterVM", "Error submitting follow-up", e)
            }
        }
    }

    private fun getDisputeById(id: String): DisputeUiModel? {
        return _disputes.value.find { it.dispute.id == id }
    }

    private suspend fun sendResolutionNotifications(
        uiModel: DisputeUiModel, 
        lenderTitle: String, 
        lenderMsg: String, 
        borrowerTitle: String, 
        borrowerMsg: String
    ) {
        val loan = loanDao.getLoanById(uiModel.dispute.loanId) ?: return
        val lender = userDao.getUserById(loan.lenderId)
        val borrower = userDao.getUserById(loan.borrowerId)
        
        // Push notifications
        lender?.fcmToken?.let { NotificationHelper.sendPushNotification(it, lenderTitle, lenderMsg) }
        borrower?.fcmToken?.let { NotificationHelper.sendPushNotification(it, borrowerTitle, borrowerMsg) }

        // Local records
        notificationDao.insert(NotificationEntity(id = UUID.randomUUID().toString(), userId = loan.lenderId, title = lenderTitle, message = lenderMsg, createdAt = System.currentTimeMillis()))
        notificationDao.insert(NotificationEntity(id = UUID.randomUUID().toString(), userId = loan.borrowerId, title = borrowerTitle, message = borrowerMsg, createdAt = System.currentTimeMillis()))
    }

    private suspend fun checkAndUpdateLoanStatus(loanId: String) {
        val schedules = scheduleDao.getScheduleByLoanIdSync(loanId)
        val allPaid = schedules.isNotEmpty() && schedules.all { 
            it.status.lowercase() == "paid" || it.status.lowercase() == "paid_early" 
        }

        if (allPaid) {
            val loan = loanDao.getLoanById(loanId)
            if (loan != null && loan.status.lowercase() != "completed") {
                val updatedLoan = loan.copy(status = "completed", syncStatus = 1)
                loanDao.update(updatedLoan)
                firestore.collection("loans").document(loanId).set(updatedLoan).await()
            }
        }
    }

    private suspend fun checkAndResetLoanStatus(loanId: String) {
        val remainingOpen = disputeDao.getDisputesByLoanIdSync(loanId)
            .filter { it.status.equals("Open", ignoreCase = true) || it.status.equals("pending-info", ignoreCase = true) }
        
        if (remainingOpen.isEmpty()) {
            val loan = loanDao.getLoanById(loanId)
            if (loan?.status?.lowercase() == "disputed") {
                loanDao.updateLoanStatus(loanId, "Active")
                firestore.collection("loans").document(loanId).update("status", "Active").await()
            }
        }
    }
}
