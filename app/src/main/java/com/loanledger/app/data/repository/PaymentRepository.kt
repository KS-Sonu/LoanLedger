package com.loanledger.app.data.repository

import android.content.Context
import android.util.Log
import androidx.room.withTransaction
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.google.firebase.firestore.FirebaseFirestore
import com.loanledger.app.data.local.*
import com.loanledger.app.data.remote.FirebaseDataSource
import com.loanledger.app.utils.AmountFormatter
import com.loanledger.app.utils.NotificationHelper
import com.loanledger.app.utils.PaymentReminderWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.*
import java.util.concurrent.TimeUnit

class PaymentRepository(
    private val context: Context,
    private val database: AppDatabase,
    private val firebaseDataSource: FirebaseDataSource
) {
    private val paymentDao = database.paymentDao()
    private val scheduleDao = database.repaymentScheduleDao()
    private val loanDao = database.loanDao()

    suspend fun createPayment(payment: PaymentEntity) = withContext(Dispatchers.IO) {
        val schedulesToSync = mutableListOf<RepaymentScheduleEntity>()
        var updatedLoan: LoanEntity? = null
        val firestore = FirebaseFirestore.getInstance()

        database.withTransaction {
            val pendingPayment = payment.copy(syncStatus = 1)
            paymentDao.insert(pendingPayment)
            schedulesToSync.addAll(markEMIAsAwaitingLocal(payment.loanId, payment.amount, payment.paymentDate))
            updatedLoan = checkAndUpdateLoanStatusLocal(payment.loanId)
        }

        try {
            firebaseDataSource.savePayment(payment.copy(syncStatus = 1))
            schedulesToSync.forEach { firebaseDataSource.saveRepaymentSchedule(it) }
            updatedLoan?.let { firebaseDataSource.saveLoan(it) }
            paymentDao.update(payment.copy(syncStatus = 0))

            // Dual Confirmation Notifications
            val loan = loanDao.getLoanById(payment.loanId)
            if (loan != null) {
                val borrowerDoc = firestore.collection("users").document(loan.borrowerId).get().await()
                val lenderDoc = firestore.collection("users").document(loan.lenderId).get().await()
                
                val borrowerToken = borrowerDoc.getString("fcmToken")
                val lenderName = lenderDoc.getString("name") ?: "Lender"
                
                if (!borrowerToken.isNullOrBlank()) {
                    val amountStr = AmountFormatter.formatIndianCurrency(payment.amount)
                    val title = "Payment Confirmation Required"
                    val body = "$lenderName recorded a payment of $amountStr. Please confirm or dispute in your LoanLedger app."

                    NotificationHelper.sendPushNotification(borrowerToken, title, body)

                    database.notificationDao().insert(NotificationEntity(
                        id = UUID.randomUUID().toString(),
                        userId = loan.borrowerId,
                        title = title,
                        message = body,
                        createdAt = System.currentTimeMillis()
                    ))

                    val reminderRequest = OneTimeWorkRequestBuilder<PaymentReminderWorker>()
                        .setInitialDelay(24, TimeUnit.HOURS)
                        .setInputData(workDataOf(
                            "paymentId" to payment.id,
                            "borrowerId" to loan.borrowerId
                        ))
                        .build()
                    WorkManager.getInstance(context).enqueue(reminderRequest)
                }
            }
        } catch (e: Exception) {
            Log.e("PaymentRepository", "Sync or notification failed", e)
        }
    }

    suspend fun confirmEMIPayments(loanId: String, paymentId: String) = withContext(Dispatchers.IO) {
        val schedulesToSync = mutableListOf<RepaymentScheduleEntity>()
        var updatedLoan: LoanEntity? = null

        database.withTransaction {
            val schedules = scheduleDao.getScheduleByLoanIdSync(loanId)
                .filter { it.status.lowercase() == "awaiting" }
            
            schedules.forEach { schedule ->
                val daysBeforeDue = TimeUnit.MILLISECONDS.toDays(schedule.dueDate - (schedule.paidOn ?: System.currentTimeMillis()))
                val finalStatus = if (daysBeforeDue > 30) "paid_early" else "paid"
                
                val updated = schedule.copy(status = finalStatus, syncStatus = 1)
                scheduleDao.updateScheduleRow(updated)
                schedulesToSync.add(updated)
            }
            updatedLoan = checkAndUpdateLoanStatusLocal(loanId)
        }

        schedulesToSync.forEach { firebaseDataSource.saveRepaymentSchedule(it) }
        updatedLoan?.let { firebaseDataSource.saveLoan(it) }
    }

    private suspend fun checkAndUpdateLoanStatusLocal(loanId: String): LoanEntity? {
        val schedules = scheduleDao.getScheduleByLoanIdSync(loanId)
        val allPaid = schedules.isNotEmpty() && schedules.all { 
            it.status.lowercase() == "paid" || it.status.lowercase() == "paid_early" 
        }

        if (allPaid) {
            val loan = loanDao.getLoanById(loanId)
            if (loan != null && loan.status.lowercase() != "completed") {
                val updatedLoan = loan.copy(status = "completed", syncStatus = 1)
                loanDao.update(updatedLoan)
                return updatedLoan
            }
        }
        return null
    }

    private suspend fun markEMIAsAwaitingLocal(loanId: String, paymentAmount: Double, paymentDate: Long): List<RepaymentScheduleEntity> {
        val updatedSchedules = mutableListOf<RepaymentScheduleEntity>()
        var remainingPayment = paymentAmount
        
        val unpaidSchedules = scheduleDao.getScheduleByLoanIdSync(loanId)
            .filter { it.status.lowercase() in listOf("pending", "partial", "overdue") }
            .sortedBy { it.dueDate }

        for (schedule in unpaidSchedules) {
            if (remainingPayment <= 0) break
            val amountNeeded = schedule.amountDue - schedule.amountPaid

            if (remainingPayment >= amountNeeded - 0.5) {
                val updatedSchedule = schedule.copy(
                    status = "awaiting",
                    paidOn = paymentDate,
                    amountPaid = schedule.amountDue,
                    amountRemaining = 0.0,
                    syncStatus = 1
                )
                scheduleDao.updateScheduleRow(updatedSchedule)
                updatedSchedules.add(updatedSchedule)
                remainingPayment -= amountNeeded
            } else {
                val newAmountPaid = schedule.amountPaid + remainingPayment
                val updatedSchedule = schedule.copy(
                    status = "partial",
                    amountPaid = newAmountPaid,
                    amountRemaining = schedule.amountDue - newAmountPaid,
                    notes = "Paid ${AmountFormatter.formatIndianCurrency(newAmountPaid)} of ${AmountFormatter.formatIndianCurrency(schedule.amountDue)}",
                    syncStatus = 1
                )
                scheduleDao.updateScheduleRow(updatedSchedule)
                updatedSchedules.add(updatedSchedule)
                remainingPayment = 0.0
            }
        }
        return updatedSchedules
    }

    fun getPaymentsByLoanId(loanId: String): Flow<List<PaymentEntity>> {
        return paymentDao.getPaymentsByLoanId(loanId)
    }
}
