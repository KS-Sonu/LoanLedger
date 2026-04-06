package com.loanledger.app.utils

import android.content.Context
import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.loanledger.app.data.local.LoanEntity
import com.loanledger.app.data.local.RepaymentScheduleEntity
import com.loanledger.app.data.local.UserEntity
import com.loanledger.app.data.remote.FirebaseDataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class SyncManager(private val context: Context) {
    private val database = DatabaseProvider.getDatabase(context)
    private val firebaseDataSource = FirebaseDataSource()
    private val firestore = FirebaseFirestore.getInstance()

    suspend fun syncPendingData() = withContext(Dispatchers.IO) {
        syncUsersFromFirestore() // 1. Sync users first
        syncLoans()
        syncPayments()
        syncRepaymentSchedules()
        syncDisputes()
        checkOverdueSchedules()
    }

    private suspend fun syncUsersFromFirestore() {
        try {
            val snapshot = firestore.collection("users").get().await()
            snapshot.documents.forEach { doc ->
                val data = doc.data
                if (data != null) {
                    val userEntity = UserEntity(
                        id = doc.id,
                        name = data["name"] as? String ?: "",
                        phone = data["phone"] as? String ?: "",
                        email = data["email"] as? String ?: "",
                        role = data["role"] as? String ?: "",
                        fcmToken = data["fcmToken"] as? String ?: "",
                        syncStatus = 0
                    )
                    database.userDao().insert(userEntity)
                    Log.d("SyncManager", "Synced user: ${userEntity.name}")
                }
            }
        } catch (e: Exception) {
            Log.e("SyncManager", "User sync failed", e)
        }
    }

    private suspend fun syncLoans() {
        val pendingLoans = database.loanDao().getPendingSyncLoansList()
        pendingLoans.forEach { loan ->
            val result = firebaseDataSource.saveLoan(loan)
            if (result.isSuccess) {
                database.loanDao().update(loan.copy(syncStatus = 0))
                Log.d("SyncManager", "Synced loan: ${loan.id}")
            }
        }
    }

    private suspend fun syncPayments() {
        val pendingPayments = database.paymentDao().getPendingSyncPaymentsList()
        pendingPayments.forEach { payment ->
            val result = firebaseDataSource.savePayment(payment)
            if (result.isSuccess) {
                database.paymentDao().update(payment.copy(syncStatus = 0))
                Log.d("SyncManager", "Synced payment: ${payment.id}")
            }
        }
    }

    private suspend fun syncRepaymentSchedules() {
        val pendingSchedules = database.repaymentScheduleDao().getPendingSyncSchedulesList()
        pendingSchedules.forEach { schedule ->
            val result = firebaseDataSource.saveRepaymentSchedule(schedule)
            if (result.isSuccess) {
                database.repaymentScheduleDao().update(schedule.copy(syncStatus = 0))
                Log.d("SyncManager", "Synced schedule: ${schedule.id}")
            }
        }
    }

    private suspend fun syncDisputes() {
        val pendingDisputes = database.disputeDao().getPendingSyncDisputesList()
        pendingDisputes.forEach { dispute ->
            val result = firebaseDataSource.saveDispute(dispute)
            if (result.isSuccess) {
                database.disputeDao().update(dispute.copy(syncStatus = 0))
                Log.d("SyncManager", "Synced dispute: ${dispute.id}")
            }
        }
    }

    private suspend fun checkOverdueSchedules() {
        val today = System.currentTimeMillis()
        val pendingSchedules = database.repaymentScheduleDao().getPendingSchedulesList()

        pendingSchedules.forEach { schedule ->
            if (schedule.dueDate < today) {
                val updatedSchedule = schedule.copy(status = "overdue", syncStatus = 1)
                database.repaymentScheduleDao().update(updatedSchedule)
                firebaseDataSource.saveRepaymentSchedule(updatedSchedule)

                val loan = database.loanDao().getLoanById(schedule.loanId)
                if (loan != null && loan.status == "Active") {
                    val updatedLoan = loan.copy(status = "overdue", syncStatus = 1)
                    database.loanDao().update(updatedLoan)
                    firebaseDataSource.saveLoan(updatedLoan)
                    sendOverdueNotifications(updatedLoan, updatedSchedule)
                }
            }
        }
    }

    private suspend fun sendOverdueNotifications(loan: LoanEntity, schedule: com.loanledger.app.data.local.RepaymentScheduleEntity) {
        val amount = AmountFormatter.formatIndianAmount(schedule.amountDue)
        val message = "Payment of $amount for loan with ${loan.borrowerName} is now overdue."

        val lender = database.userDao().getUserById(loan.lenderId)
        val borrower = database.userDao().getUserById(loan.borrowerId)

        lender?.fcmToken?.let { token ->
            NotificationHelper.sendPushNotification(token, "Payment Overdue", message)
        }
        borrower?.fcmToken?.let { token ->
            NotificationHelper.sendPushNotification(token, "Payment Overdue", message)
        }
    }
}
