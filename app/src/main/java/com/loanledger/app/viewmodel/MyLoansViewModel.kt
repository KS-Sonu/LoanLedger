package com.loanledger.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.google.firebase.auth.FirebaseAuth
import com.loanledger.app.data.local.LoanEntity
import com.loanledger.app.data.remote.FirebaseDataSource
import com.loanledger.app.data.repository.LoanRepository
import com.loanledger.app.utils.DatabaseModule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf

class MyLoansViewModel(application: Application) : AndroidViewModel(application) {
    private val loanDao = DatabaseModule.provideLoanDao(application)
    private val repository = LoanRepository(loanDao, FirebaseDataSource())
    private val auth = FirebaseAuth.getInstance()

    private val allLenderLoans: Flow<List<LoanEntity>> = auth.currentUser?.uid?.let {
        repository.getLenderLoans(it)
    } ?: flowOf(emptyList())

    val selectedFilter = MutableStateFlow("All")

    val filteredLoans: Flow<List<LoanEntity>> = combine(allLenderLoans, selectedFilter) { loans, filter ->
        val result = when (filter) {
            "Active" -> loans.filter { it.status.equals("active", ignoreCase = true) }
            "Completed" -> loans.filter { it.status.equals("completed", ignoreCase = true) }
            "Overdue" -> loans.filter { it.status.equals("overdue", ignoreCase = true) }
            "Disputed" -> loans.filter { it.status.equals("disputed", ignoreCase = true) }
            else -> loans
        }

        // Apply global sorting: Disputed > Overdue > Active > Completed
        result.sortedWith(compareBy<LoanEntity> {
            when (it.status.lowercase()) {
                "disputed" -> 0
                "overdue" -> 1
                "active" -> 2
                "completed" -> 3
                else -> 4
            }
        }.thenByDescending { it.startDate }) // Sub-sort by date
    }
}
