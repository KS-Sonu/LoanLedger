package com.loanledger.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.loanledger.app.data.local.*
import com.loanledger.app.utils.DatabaseProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

data class PlatformSummary(
    val totalUsers: Int = 0,
    val totalLoans: Int = 0,
    val platformVolume: Double = 0.0,
    val recoveryRate: Float = 0f
)

data class StatusBreakdown(
    val status: String,
    val count: Int,
    val percentage: Float
)

data class MonthlyActivity(
    val monthName: String,
    val count: Int
)

data class TopLender(
    val name: String,
    val totalLent: Double,
    val loanCount: Int
)

data class DisputeStats(
    val total: Int = 0,
    val open: Int = 0,
    val resolved: Int = 0,
    val resolutionRate: Float = 0f
)

class AnalyticsViewModel(application: Application) : AndroidViewModel(application) {
    private val database = DatabaseProvider.getDatabase(application)
    private val loanDao = database.loanDao()
    private val userDao = database.userDao()
    private val disputeDao = database.disputeDao()
    private val paymentDao = database.paymentDao()

    val summary: StateFlow<PlatformSummary> = combine(
        userDao.getAllUsers(),
        loanDao.getAllLoans(),
        paymentDao.getAllPayments()
    ) { users, loans, payments ->
        withContext(Dispatchers.IO) {
            val totalLent = loans.sumOf { it.principalAmount }
            val confirmedPaid = payments.filter { it.confirmedByLender && it.confirmedByBorrower }.sumOf { it.amount }
            
            PlatformSummary(
                totalUsers = users.size,
                totalLoans = loans.size,
                platformVolume = totalLent,
                recoveryRate = if (totalLent > 0) ((confirmedPaid / totalLent) * 100).toFloat() else 0f
            )
        }
    }.flowOn(Dispatchers.IO).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PlatformSummary())

    val statusBreakdown: StateFlow<List<StatusBreakdown>> = loanDao.getAllLoans().map { loans ->
        withContext(Dispatchers.IO) {
            val total = loans.size
            if (total == 0) return@withContext emptyList<StatusBreakdown>()
            
            val groups = loans.groupBy { it.status.lowercase() }
            listOf("active", "completed", "overdue", "disputed").map { status ->
                val count = groups[status]?.size ?: 0
                StatusBreakdown(status.replaceFirstChar { it.uppercase() }, count, (count.toFloat() / total) * 100f)
            }
        }
    }.flowOn(Dispatchers.IO).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val monthlyActivity: StateFlow<List<MonthlyActivity>> = loanDao.getAllLoans().map { loans ->
        withContext(Dispatchers.IO) {
            val calendar = Calendar.getInstance()
            val last6Months = mutableListOf<Pair<Int, Int>>()
            for (i in 5 downTo 0) {
                val tempCal = Calendar.getInstance()
                tempCal.add(Calendar.MONTH, -i)
                last6Months.add(tempCal.get(Calendar.YEAR) to tempCal.get(Calendar.MONTH))
            }

            last6Months.map { (year, month) ->
                val monthName = SimpleDateFormat("MMM", Locale.getDefault()).format(Calendar.getInstance().apply {
                    set(Calendar.YEAR, year)
                    set(Calendar.MONTH, month)
                }.time)
                
                val count = loans.count { loan ->
                    val loanCal = Calendar.getInstance().apply { timeInMillis = loan.startDate }
                    loanCal.get(Calendar.YEAR) == year && loanCal.get(Calendar.MONTH) == month
                }
                MonthlyActivity(monthName, count)
            }
        }
    }.flowOn(Dispatchers.IO).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val topLenders: StateFlow<List<TopLender>> = combine(
        userDao.getAllUsers(),
        loanDao.getAllLoans()
    ) { users, loans ->
        withContext(Dispatchers.IO) {
            users.filter { it.role.equals("Lender", ignoreCase = true) }
                .map { lender ->
                    val lenderLoans = loans.filter { it.lenderId == lender.id }
                    TopLender(lender.name, lenderLoans.sumOf { it.principalAmount }, lenderLoans.size)
                }
                .sortedByDescending { it.totalLent }
                .take(3)
        }
    }.flowOn(Dispatchers.IO).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val disputeStats: StateFlow<DisputeStats> = disputeDao.getAllDisputes().map { disputes ->
        withContext(Dispatchers.IO) {
            val total = disputes.size
            val open = disputes.count { it.status.equals("Open", ignoreCase = true) }
            val resolved = total - open
            DisputeStats(total, open, resolved, if (total > 0) (resolved.toFloat() / total) * 100f else 0f)
        }
    }.flowOn(Dispatchers.IO).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DisputeStats())
}
