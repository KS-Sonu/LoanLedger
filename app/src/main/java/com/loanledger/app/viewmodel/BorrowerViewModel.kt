package com.loanledger.app.viewmodel

import android.app.Application
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.loanledger.app.data.local.LoanEntity
import com.loanledger.app.data.remote.FirebaseDataSource
import com.loanledger.app.data.repository.LoanRepository
import com.loanledger.app.data.repository.UserRepository
import com.loanledger.app.utils.DatabaseModule
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class BorrowerViewModel(application: Application) : AndroidViewModel(application) {
    private val loanDao = DatabaseModule.provideLoanDao(application)
    private val paymentDao = DatabaseModule.providePaymentDao(application)
    private val userDao = DatabaseModule.provideUserDao(application)

    private val loanRepository = LoanRepository(loanDao, FirebaseDataSource())
    private val userRepository = UserRepository(userDao)
    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()

    private val _userName = MutableStateFlow("Borrower")
    val userName: StateFlow<String> = _userName.asStateFlow()

    init {
        fetchCurrentUserName()
    }

    fun fetchCurrentUserName() {
        val uid = auth.currentUser?.uid
        if (uid != null) {
            viewModelScope.launch {
                try {
                    val localUser = userRepository.getUser(uid)
                    if (localUser != null) {
                        _userName.value = localUser.name
                    }
                    val document = firestore.collection("users").document(uid).get().await()
                    val name = document.getString("name")
                    if (name != null) {
                        _userName.value = name
                    }
                } catch (e: Exception) {}
            }
        }
    }

    private val borrowerLoans: Flow<List<LoanEntity>> = auth.currentUser?.uid?.let {
        loanRepository.getBorrowerLoans(it)
    } ?: flowOf(emptyList())

    val totalDebt: Flow<Double> = borrowerLoans.map { loans ->
        loans.sumOf { it.principalAmount }
    }

    val overdueAmount: Flow<Double> = borrowerLoans.map { loans ->
        loans.filter { it.status == "Overdue" }.sumOf { it.principalAmount }
    }

    val nextDueDate: Flow<Long?> = borrowerLoans.map { loans ->
        loans.filter { it.status == "Active" }
            .minOfOrNull { it.dueDate }
    }

    val recentLoans: Flow<List<LoanEntity>> = borrowerLoans.map { loans ->
        loans.sortedByDescending { it.startDate }.take(3)
    }
}
