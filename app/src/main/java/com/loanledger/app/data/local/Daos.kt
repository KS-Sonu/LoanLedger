package com.loanledger.app.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(user: UserEntity): Long

    @Update
    fun update(user: UserEntity): Int

    @Delete
    fun delete(user: UserEntity): Int

    @Query("SELECT * FROM users WHERE id = :id")
    fun getUserById(id: String): UserEntity?

    @Query("SELECT * FROM users")
    fun getAllUsers(): Flow<List<UserEntity>>
}

@Dao
interface LoanDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(loan: LoanEntity): Long

    @Update
    fun update(loan: LoanEntity): Int

    @Query("UPDATE loans SET status = :newStatus WHERE id = :loanId")
    fun updateLoanStatus(loanId: String, newStatus: String): Int

    @Delete
    fun delete(loan: LoanEntity): Int

    @Query("SELECT * FROM loans WHERE id = :id")
    fun getLoanById(id: String): LoanEntity?

    @Query("SELECT * FROM loans")
    fun getAllLoans(): Flow<List<LoanEntity>>

    @Query("SELECT * FROM loans WHERE lenderId = :lenderId")
    fun getLoansByLenderId(lenderId: String): Flow<List<LoanEntity>>

    @Query("SELECT * FROM loans WHERE borrowerId = :borrowerId")
    fun getLoansByBorrowerId(borrowerId: String): Flow<List<LoanEntity>>

    @Query("SELECT * FROM loans WHERE syncStatus != 0")
    fun getPendingSyncLoansList(): List<LoanEntity>

    @Query("SELECT * FROM loans WHERE syncStatus != 0")
    fun getPendingSyncLoans(): Flow<List<LoanEntity>>
}

@Dao
interface PaymentDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(payment: PaymentEntity): Long

    @Update
    fun update(payment: PaymentEntity): Int

    @Delete
    fun delete(payment: PaymentEntity): Int

    @Query("SELECT * FROM payments")
    fun getAllPayments(): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments WHERE id = :id")
    fun getPaymentById(id: String): PaymentEntity?

    @Query("SELECT * FROM payments WHERE loanId = :loanId")
    fun getPaymentsByLoanId(loanId: String): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments WHERE loanId IN (:loanIds)")
    fun getPaymentsForLoanIds(loanIds: List<String>): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments WHERE syncStatus != 0")
    fun getPendingSyncPaymentsList(): List<PaymentEntity>

    @Query("SELECT * FROM payments WHERE syncStatus != 0")
    fun getPendingSyncPayments(): Flow<List<PaymentEntity>>
}

@Dao
interface RepaymentScheduleDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(schedule: RepaymentScheduleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertAll(schedules: List<RepaymentScheduleEntity>): List<Long>

    @Update
    fun update(schedule: RepaymentScheduleEntity): Int

    @Update
    fun updateScheduleRow(schedule: RepaymentScheduleEntity): Int

    @Delete
    fun delete(schedule: RepaymentScheduleEntity): Int

    @Query("SELECT * FROM repayment_schedules WHERE loanId = :loanId")
    fun getScheduleByLoanId(loanId: String): Flow<List<RepaymentScheduleEntity>>

    @Query("SELECT * FROM repayment_schedules WHERE loanId = :loanId")
    fun getScheduleByLoanIdSync(loanId: String): List<RepaymentScheduleEntity>

    @Query("SELECT * FROM repayment_schedules WHERE status = 'Overdue'")
    fun getOverdueSchedules(): Flow<List<RepaymentScheduleEntity>>

    @Query("SELECT * FROM repayment_schedules WHERE status = 'Pending'")
    fun getPendingSchedules(): Flow<List<RepaymentScheduleEntity>>

    @Query("SELECT * FROM repayment_schedules WHERE status = 'Pending' OR status = 'partial' OR status = 'overdue'")
    fun getPendingSchedulesList(): List<RepaymentScheduleEntity>

    @Query("SELECT * FROM repayment_schedules WHERE syncStatus != 0")
    fun getPendingSyncSchedulesList(): List<RepaymentScheduleEntity>
}

@Dao
interface DisputeDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(dispute: DisputeEntity): Long

    @Update
    fun update(dispute: DisputeEntity): Int

    @Delete
    fun delete(dispute: DisputeEntity): Int

    @Query("SELECT * FROM disputes WHERE loanId = :loanId")
    fun getDisputesByLoanId(loanId: String): Flow<List<DisputeEntity>>

    @Query("SELECT * FROM disputes WHERE loanId = :loanId")
    fun getDisputesByLoanIdSync(loanId: String): List<DisputeEntity>

    @Query("SELECT * FROM disputes WHERE paymentId = :paymentId AND status = 'Open' LIMIT 1")
    fun getOpenDisputeByPaymentId(paymentId: String): DisputeEntity?

    @Query("SELECT * FROM disputes")
    fun getAllDisputes(): Flow<List<DisputeEntity>>

    @Query("SELECT * FROM disputes WHERE syncStatus != 0")
    fun getPendingSyncDisputesList(): List<DisputeEntity>

    @Query("SELECT * FROM disputes WHERE syncStatus != 0")
    fun getPendingSyncDisputes(): Flow<List<DisputeEntity>>

    @Query("UPDATE disputes SET lenderResponse = :lenderResponse, borrowerResponse = :borrowerResponse, status = 'Open', syncStatus = 1 WHERE id = :disputeId")
    fun updateDisputeResponse(disputeId: String, lenderResponse: String, borrowerResponse: String): Int
}

@Dao
interface NotificationDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(notification: NotificationEntity): Long

    @Update
    fun update(notification: NotificationEntity): Int

    @Delete
    fun delete(notification: NotificationEntity): Int

    @Query("SELECT * FROM notifications WHERE userId = :userId")
    fun getNotificationsByUserId(userId: String): Flow<List<NotificationEntity>>

    @Query("UPDATE notifications SET isRead = 1 WHERE id = :id")
    fun markAsRead(id: String): Int
}
