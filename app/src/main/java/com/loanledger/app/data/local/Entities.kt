package com.loanledger.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val phone: String = "",
    val email: String = "",
    val role: String = "",
    val accountStatus: String = "active", // active or suspended
    val syncStatus: Int = 0, // 0: Synced, 1: Pending, 2: Error
    val fcmToken: String? = null // For Push Notifications
)

@Entity(tableName = "loans")
data class LoanEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val lenderId: String = "",
    val borrowerId: String = "",
    val borrowerName: String = "",
    val borrowerPhone: String = "",
    val principalAmount: Double = 0.0,
    val interestRate: Double = 0.0,
    val interestType: String = "Simple", // e.g., "Simple", "Compound"
    val durationMonths: Int = 0,
    val startDate: Long = System.currentTimeMillis(),
    val dueDate: Long = 0,
    val status: String = "Active", // e.g., "Active", "Paid", "Defaulted"
    val notes: String? = null,
    val syncStatus: Int = 0
)

@Entity(tableName = "payments")
data class PaymentEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val loanId: String = "",
    val amount: Double = 0.0,
    val paymentMode: String = "Cash", // e.g., "UPI", "Cash", "Bank Transfer"
    val proofImageUrl: String? = null,
    val referenceNumber: String? = null,
    val confirmedByLender: Boolean = false,
    val confirmedByBorrower: Boolean = false,
    val paymentDate: Long = System.currentTimeMillis(),
    val notes: String? = null,
    val syncStatus: Int = 0
)

@Entity(tableName = "repayment_schedules")
data class RepaymentScheduleEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val loanId: String = "",
    val dueDate: Long = 0,
    val amountDue: Double = 0.0,
    val status: String = "pending", // pending, paid, paid_early, partial, overdue
    val paidOn: Long? = null,
    val amountPaid: Double = 0.0,
    val amountRemaining: Double = 0.0,
    val notes: String? = null,
    val syncStatus: Int = 0
)

@Entity(tableName = "disputes")
data class DisputeEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val loanId: String = "",
    val paymentId: String = "", // Added to link to a specific payment
    val raisedBy: String = "",
    val reason: String = "",
    val lenderResponse: String = "", // Added for follow up
    val borrowerResponse: String = "", // Added for follow up
    val status: String = "Open", // e.g., "Open", "Resolved", "Dismissed"
    val adminNote: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val syncStatus: Int = 0
)

@Entity(tableName = "notifications")
data class NotificationEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val userId: String = "",
    val title: String = "",
    val message: String = "",
    val isRead: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
