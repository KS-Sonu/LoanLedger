package com.loanledger.app.utils

import android.content.Context
import com.loanledger.app.data.local.*

object DatabaseModule {
    
    private fun getDatabase(context: Context): AppDatabase {
        return DatabaseProvider.getDatabase(context)
    }

    fun provideUserDao(context: Context): UserDao = getDatabase(context).userDao()
    
    fun provideLoanDao(context: Context): LoanDao = getDatabase(context).loanDao()
    
    fun providePaymentDao(context: Context): PaymentDao = getDatabase(context).paymentDao()
    
    fun provideRepaymentScheduleDao(context: Context): RepaymentScheduleDao = 
        getDatabase(context).repaymentScheduleDao()
    
    fun provideDisputeDao(context: Context): DisputeDao = getDatabase(context).disputeDao()
    
    fun provideNotificationDao(context: Context): NotificationDao = 
        getDatabase(context).notificationDao()
}
