package com.loanledger.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.loanledger.app.data.local.*
import com.loanledger.app.utils.DatabaseProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

data class UpcomingPaymentUiModel(
    val schedule: RepaymentScheduleEntity,
    val lenderName: String,
    val principal: Double
)

data class UpcomingPaymentsSummary(
    val totalOutstanding: Double,
    val nextDueDays: Long?
)

class UpcomingPaymentsViewModel(application: Application) : AndroidViewModel(application) {
    private val database = DatabaseProvider.getDatabase(application)
    private val loanDao = database.loanDao()
    private val scheduleDao = database.repaymentScheduleDao()
    private val userDao = database.userDao()
    private val auth = FirebaseAuth.getInstance()

    private val borrowerId = auth.currentUser?.uid ?: ""

    private val borrowerLoans: Flow<List<LoanEntity>> = if (borrowerId.isNotEmpty()) {
        loanDao.getLoansByBorrowerId(borrowerId)
    } else flowOf(emptyList())

    val upcomingPayments: StateFlow<Map<String, List<UpcomingPaymentUiModel>>> = borrowerLoans.flatMapLatest { loans ->
        if (loans.isEmpty()) return@flatMapLatest flowOf(emptyMap())
        
        val scheduleFlows = loans.map { loan ->
            scheduleDao.getScheduleByLoanId(loan.id).map { schedules ->
                // Switch to IO to fetch lender name from database
                withContext(Dispatchers.IO) {
                    schedules.filter { 
                        val s = it.status.lowercase()
                        s == "pending" || s == "partial" || s == "awaiting" || s == "overdue"
                    }.map { 
                        val lender = userDao.getUserById(loan.lenderId)?.name ?: "Lender"
                        UpcomingPaymentUiModel(it, lender, loan.principalAmount)
                    }
                }
            }
        }

        combine(scheduleFlows) { allSchedules ->
            allSchedules.flatMap { it }
                .sortedBy { it.schedule.dueDate }
                .groupBy { 
                    val cal = Calendar.getInstance().apply { timeInMillis = it.schedule.dueDate }
                    SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time)
                }
        }
    }.flowOn(Dispatchers.IO)
     .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val summary: StateFlow<UpcomingPaymentsSummary> = upcomingPayments.map { grouped ->
        val allItems = grouped.values.flatten()
        val total = allItems.sumOf { 
            if (it.schedule.status.lowercase() == "partial") it.schedule.amountRemaining else it.schedule.amountDue 
        }
        val nextDue = allItems.firstOrNull()?.schedule?.dueDate
        val days = nextDue?.let {
            val diff = it - System.currentTimeMillis()
            TimeUnit.MILLISECONDS.toDays(diff)
        }
        UpcomingPaymentsSummary(total, days)
    }.flowOn(Dispatchers.IO)
     .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UpcomingPaymentsSummary(0.0, null))
}
