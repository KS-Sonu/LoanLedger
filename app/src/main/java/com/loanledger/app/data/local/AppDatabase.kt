package com.loanledger.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.Transaction

@Database(
    entities = [
        UserEntity::class,
        LoanEntity::class,
        PaymentEntity::class,
        RepaymentScheduleEntity::class,
        DisputeEntity::class,
        NotificationEntity::class
    ],
    version = 9, // Incremented to 9 for User accountStatus
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun loanDao(): LoanDao
    abstract fun paymentDao(): PaymentDao
    abstract fun repaymentScheduleDao(): RepaymentScheduleDao
    abstract fun disputeDao(): DisputeDao
    abstract fun notificationDao(): NotificationDao

    @Transaction
    suspend fun runInTransaction(block: suspend () -> Unit) {
        block()
    }
}
