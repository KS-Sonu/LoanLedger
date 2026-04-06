package com.loanledger.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.loanledger.app.data.local.DisputeEntity
import com.loanledger.app.data.local.LoanEntity
import com.loanledger.app.data.local.RepaymentScheduleEntity
import com.loanledger.app.data.remote.FirebaseDataSource
import com.loanledger.app.data.repository.LoanRepository
import com.loanledger.app.data.repository.UserRepository
import com.loanledger.app.utils.DatabaseModule
import com.loanledger.app.utils.LoanCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class LenderViewModel(application: Application) : AndroidViewModel(application) {
    private val loanDao = DatabaseModule.provideLoanDao(application)
    private val paymentDao = DatabaseModule.providePaymentDao(application)
    private val scheduleDao = DatabaseModule.provideRepaymentScheduleDao(application)
    private val userDao = DatabaseModule.provideUserDao(application)
    private val disputeDao = DatabaseModule.provideDisputeDao(application)

    private val loanRepository = LoanRepository(loanDao, FirebaseDataSource())
    private val userRepository = UserRepository(userDao)
    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()

    private val _userName = MutableStateFlow("Lender")
    val userName: StateFlow<String> = _userName.asStateFlow()

    // 1. Reactive Account Status - Fixed with Dispatchers.IO
    val accountStatus: StateFlow<String> = flow {
        val uid = auth.currentUser?.uid
        if (uid != null) {
            emit(userDao.getUserById(uid)?.accountStatus ?: "active")
        } else {
            emit("active")
        }
    }.flowOn(Dispatchers.IO).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "active")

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

    fun startRealtimeSync() {
        val uid = auth.currentUser?.uid
        if (uid != null) {
            loanRepository.syncLoansFromFirestore(uid, viewModelScope)
        }
    }

    private val lenderLoans: Flow<List<LoanEntity>> = auth.currentUser?.uid?.let {
        loanRepository.getLenderLoans(it)
    } ?: flowOf(emptyList())

    val totalLent: Flow<Double> = lenderLoans.map { loans ->
        loans.sumOf { it.principalAmount }
    }.flowOn(Dispatchers.IO)

    val totalRecovered: Flow<Double> = lenderLoans.flatMapLatest { loans ->
        val loanIds = loans.map { it.id }
        if (loanIds.isEmpty()) flowOf(0.0)
        else paymentDao.getPaymentsForLoanIds(loanIds).map { payments ->
            payments.filter { it.confirmedByLender && it.confirmedByBorrower }
                .sumOf { it.amount }
        }
    }.flowOn(Dispatchers.IO)

    val awaitingConfirmationCount: Flow<Int> = lenderLoans.flatMapLatest { loans ->
        val loanIds = loans.map { it.id }
        if (loanIds.isEmpty()) flowOf(0)
        else paymentDao.getPaymentsForLoanIds(loanIds).map { payments ->
            payments.count { it.confirmedByLender && !it.confirmedByBorrower }
        }
    }.flowOn(Dispatchers.IO)

    val totalPending: Flow<Double> = lenderLoans.flatMapLatest { loans ->
        if (loans.isEmpty()) return@flatMapLatest flowOf(0.0)

        val loanIds = loans.map { it.id }
        paymentDao.getPaymentsForLoanIds(loanIds).map { payments ->
            loans.sumOf { loan ->
                val interest = if (loan.interestType == "Compound") {
                    LoanCalculator.calculateCompoundInterest(loan.principalAmount, loan.interestRate, loan.durationMonths)
                } else {
                    LoanCalculator.calculateSimpleInterest(loan.principalAmount, loan.interestRate, loan.durationMonths)
                }
                val totalRepayable = loan.principalAmount + interest
                val confirmedPayments = payments.filter { it.loanId == loan.id && it.confirmedByLender && it.confirmedByBorrower }
                    .sumOf { it.amount }

                (totalRepayable - confirmedPayments).coerceAtLeast(0.0)
            }
        }
    }.flowOn(Dispatchers.IO)

    val upcomingPayments: Flow<List<Pair<LoanEntity, RepaymentScheduleEntity>>> = lenderLoans.flatMapLatest { loans ->
        if (loans.isEmpty()) return@flatMapLatest flowOf(emptyList())

        val scheduleFlows = loans.map { loan ->
            scheduleDao.getScheduleByLoanId(loan.id).map { schedule ->
                val oldestPending = schedule
                    .filter { it.status.lowercase() == "pending" || it.status.lowercase() == "partial" }
                    .minByOrNull { it.dueDate }

                if (oldestPending != null) Pair(loan, oldestPending) else null
            }
        }

        combine(scheduleFlows) { pairs ->
            pairs.filterNotNull()
                .sortedBy { it.second.dueDate }
                .take(5)
        }
    }.flowOn(Dispatchers.IO)

    val activeDisputes: Flow<List<DisputeEntity>> = lenderLoans.flatMapLatest { loans ->
        val loanIds = loans.map { it.id }
        if (loanIds.isEmpty()) flowOf(emptyList())
        else {
            combine(loanIds.map { disputeDao.getDisputesByLoanId(it) }) { disputesLists ->
                disputesLists.flatMap { it }.filter { it.status.equals("Open", ignoreCase = true) }
            }
        }
    }.flowOn(Dispatchers.IO)

    val recentLoans: Flow<List<LoanEntity>> = lenderLoans.map { loans ->
        loans.sortedByDescending { it.startDate }.take(3)
    }.flowOn(Dispatchers.IO)
}
