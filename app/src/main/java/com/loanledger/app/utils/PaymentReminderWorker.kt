package com.loanledger.app.utils

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.loanledger.app.data.local.AppDatabase
import com.loanledger.app.data.remote.FirebaseDataSource
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

class PaymentReminderWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        val paymentId = inputData.getString("paymentId") ?: return Result.failure()
        val borrowerId = inputData.getString("borrowerId") ?: return Result.failure()
        val database = DatabaseProvider.getDatabase(applicationContext)
        val firestore = FirebaseFirestore.getInstance()

        return try {
            // 1. Check if payment is still pending confirmation
            val payment = database.paymentDao().getPendingSyncPaymentsList()
                .find { it.id == paymentId } ?: return Result.success() // Already synced or gone

            if (!payment.confirmedByBorrower) {
                // 2. Fetch Borrower Token from Firestore
                val userDoc = firestore.collection("users").document(borrowerId).get().await()
                val token = userDoc.getString("fcmToken")

                if (!token.isNullOrBlank()) {
                    // 3. Send Reminder Notification
                    NotificationHelper.sendPushNotification(
                        token,
                        "Payment Reminder",
                        "You have a pending payment confirmation. Please open LoanLedger to confirm."
                    )
                }
            }
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}
