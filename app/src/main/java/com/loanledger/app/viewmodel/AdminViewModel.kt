package com.loanledger.app.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.loanledger.app.data.local.*
import com.loanledger.app.utils.DatabaseModule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AdminStats(
    val totalUsers: Int = 0,
    val totalLoans: Int = 0,
    val totalLent: Double = 0.0,
    val activeDisputes: Int = 0
)

class AdminViewModel(application: Application) : AndroidViewModel(application) {
    private val loanDao = DatabaseModule.provideLoanDao(application)
    private val userDao = DatabaseModule.provideUserDao(application)
    private val disputeDao = DatabaseModule.provideDisputeDao(application)
    
    // Stats State
    val stats: StateFlow<AdminStats> = combine(
        userDao.getAllUsers(),
        loanDao.getAllLoans(),
        disputeDao.getAllDisputes()
    ) { users, loans, disputes ->
        AdminStats(
            totalUsers = users.size,
            totalLoans = loans.size,
            totalLent = loans.sumOf { it.principalAmount },
            activeDisputes = disputes.count { it.status.equals("Open", ignoreCase = true) }
        )
    }.flowOn(Dispatchers.IO).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AdminStats())

    // Recent Disputes
    val recentDisputes: StateFlow<List<DisputeEntity>> = disputeDao.getAllDisputes()
        .map { list -> list.sortedByDescending { it.createdAt }.take(5) }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Platform Activity
    val platformActivity: StateFlow<List<LoanEntity>> = loanDao.getAllLoans()
        .map { list -> list.sortedByDescending { it.startDate }.take(5) }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // User lookup helper - Fixed: Added withContext(Dispatchers.IO) to prevent Main Thread crash
    suspend fun getUserName(userId: String): String = withContext(Dispatchers.IO) {
        userDao.getUserById(userId)?.name ?: "Unknown"
    }
}
