package com.loanledger.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.loanledger.app.data.local.LoanEntity
import com.loanledger.app.utils.DatabaseProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.withContext

data class AllLoanUiModel(
    val loan: LoanEntity,
    val lenderName: String,
    val borrowerName: String
)

data class AllLoansSummary(
    val totalLoans: Int = 0,
    val totalAmount: Double = 0.0
)

class AllLoansViewModel(application: Application) : AndroidViewModel(application) {
    private val database = DatabaseProvider.getDatabase(application)
    private val loanDao = database.loanDao()
    private val userDao = database.userDao()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _selectedStatus = MutableStateFlow("All")
    val selectedStatus = _selectedStatus.asStateFlow()

    val loans: StateFlow<List<AllLoanUiModel>> = combine(
        loanDao.getAllLoans(),
        _searchQuery,
        _selectedStatus
    ) { allLoans, query, status ->
        val filtered = allLoans.filter { loan ->
            val matchesStatus = status == "All" || loan.status.equals(status, ignoreCase = true)
            matchesStatus
        }

        // We'll perform the detailed mapping (name lookup) in a separate step to handle suspend calls correctly
        filtered.map { loan ->
            val lenderName = withContext(Dispatchers.IO) {
                userDao.getUserById(loan.lenderId)?.name ?: "Unknown Lender"
            }
            
            // Check if lender name matches search query if borrower name doesn't
            val isMatch = loan.borrowerName.contains(query, ignoreCase = true) || 
                         lenderName.contains(query, ignoreCase = true)
            
            if (isMatch) AllLoanUiModel(loan, lenderName, loan.borrowerName) else null
        }.filterNotNull()
    }.flowOn(Dispatchers.IO).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val summary: StateFlow<AllLoansSummary> = loans.map { list ->
        AllLoansSummary(
            totalLoans = list.size,
            totalAmount = list.sumOf { it.loan.principalAmount }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AllLoansSummary())

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun onStatusFilterChange(status: String) {
        _selectedStatus.value = status
    }
}
