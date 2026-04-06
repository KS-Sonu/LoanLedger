package com.loanledger.app.viewmodel

import android.app.Application
import android.util.Log
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.loanledger.app.data.local.LoanEntity
import com.loanledger.app.data.local.UserEntity
import com.loanledger.app.data.remote.FirebaseDataSource
import com.loanledger.app.data.remote.User
import com.loanledger.app.data.repository.LoanRepository
import com.loanledger.app.data.repository.UserRepository
import com.loanledger.app.utils.DatabaseModule
import com.loanledger.app.utils.LoanCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.*

data class LoanCalculation(val emi: Double, val totalInterest: Double, val totalRepayable: Double)

sealed class LoanCreationState {
    object Idle : LoanCreationState()
    object Loading : LoanCreationState()
    object AlreadyExists : LoanCreationState()
    data class Success(val amount: Double, val emi: Double) : LoanCreationState()
    data class Error(val message: String) : LoanCreationState()
}

class CreateLoanViewModel(application: Application) : AndroidViewModel(application) {

    // DAOs and Repositories
    private val firebaseDataSource = FirebaseDataSource()
    private val firestore = FirebaseFirestore.getInstance()
    private val userDao = DatabaseModule.provideUserDao(application)
    private val loanDao = DatabaseModule.provideLoanDao(application)
    private val repaymentScheduleDao = DatabaseModule.provideRepaymentScheduleDao(application)
    private val loanRepository = LoanRepository(loanDao, firebaseDataSource)
    private val userRepository = UserRepository(userDao)
    private val auth = FirebaseAuth.getInstance()

    // New State System
    var creationState by mutableStateOf<LoanCreationState>(LoanCreationState.Idle)
        private set

    // Form State
    var borrowerPhone by mutableStateOf("")
    var amount by mutableStateOf("")
    var interestRate by mutableStateOf("")
    var durationMonths by mutableStateOf("")
    var notes by mutableStateOf("")
    var interestType by mutableStateOf("Simple")

    // Borrower Search State
    var foundBorrower by mutableStateOf<UserEntity?>(null)
    var searchMessage by mutableStateOf("")

    // Live Calculation
    private val _amountFlow = MutableStateFlow(0.0)
    private val _rateFlow = MutableStateFlow(0.0)
    private val _durationFlow = MutableStateFlow(0)
    private val _interestTypeFlow = MutableStateFlow("Simple")

    val liveCalculation: StateFlow<LoanCalculation> = combine(
        _amountFlow, _rateFlow, _durationFlow, _interestTypeFlow
    ) { amount, rate, duration, type ->
        val interest = if (type == "Simple") {
            LoanCalculator.calculateSimpleInterest(amount, rate, duration)
        } else {
            LoanCalculator.calculateCompoundInterest(amount, rate, duration)
        }
        val totalRepayable = LoanCalculator.calculateTotalRepayable(amount, interest)
        val emi = LoanCalculator.calculateMonthlyEMI(totalRepayable, duration)
        LoanCalculation(emi, interest, totalRepayable)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = LoanCalculation(0.0, 0.0, 0.0)
    )

    init {
        viewModelScope.launch {
            snapshotFlow { amount }.collect { _amountFlow.value = it.toDoubleOrNull() ?: 0.0 }
        }
        viewModelScope.launch {
            snapshotFlow { interestRate }.collect { _rateFlow.value = it.toDoubleOrNull() ?: 0.0 }
        }
        viewModelScope.launch {
            snapshotFlow { durationMonths }.collect { _durationFlow.value = it.toIntOrNull() ?: 0 }
        }
        viewModelScope.launch {
            snapshotFlow { interestType }.collect { _interestTypeFlow.value = it }
        }
    }

    fun findBorrower() {
        val rawPhone = borrowerPhone.trim()
        if (rawPhone.isEmpty()) return

        viewModelScope.launch {
            try {
                searchMessage = "Searching..."
                foundBorrower = null

                val searchVariations = mutableListOf(rawPhone)
                if (!rawPhone.startsWith("+91")) searchVariations.add("+91$rawPhone")
                if (rawPhone.startsWith("0")) searchVariations.add("+91${rawPhone.substring(1)}")

                var userFound: UserEntity? = null
                for (phoneToSearch in searchVariations.distinct()) {
                    val snapshot = firestore.collection("users")
                        .whereEqualTo("phone", phoneToSearch)
                        .whereEqualTo("role", "Borrower")
                        .get()
                        .await()

                    if (!snapshot.isEmpty) {
                        val remoteUser = snapshot.documents[0].toObject(User::class.java)
                        if (remoteUser != null) {
                            userFound = UserEntity(
                                id = remoteUser.uid,
                                name = remoteUser.name,
                                phone = remoteUser.phone,
                                email = remoteUser.email,
                                role = remoteUser.role
                            )
                            break
                        }
                    }
                }
                foundBorrower = userFound
                searchMessage = if (userFound == null) "Borrower not found" else "Borrower: ${userFound.name}"
            } catch (e: Exception) {
                Log.e("BorrowerSearch", "Search error", e)
                searchMessage = "Error: ${e.localizedMessage}"
            }
        }
    }

    fun createLoan() {
        if (creationState is LoanCreationState.Loading) return
        
        val borrower = foundBorrower ?: return
        val lenderId = auth.currentUser?.uid ?: return
        val pAmount = amount.toDoubleOrNull() ?: 0.0
        val duration = durationMonths.toIntOrNull() ?: 0
        
        if (duration <= 0) {
            creationState = LoanCreationState.Error("Duration must be greater than 0")
            return
        }

        viewModelScope.launch {
            try {
                creationState = LoanCreationState.Loading

                withContext(Dispatchers.IO) {
                    // Check for duplicate within 10 seconds
                    val recentTime = System.currentTimeMillis() - 10000
                    val allLoans = loanDao.getAllLoans().first()
                    val existingLoan = allLoans.find { 
                        it.lenderId == lenderId && 
                        it.borrowerId == borrower.id && 
                        it.principalAmount == pAmount &&
                        it.startDate > recentTime
                    }

                    if (existingLoan != null) {
                        withContext(Dispatchers.Main) {
                            creationState = LoanCreationState.AlreadyExists
                        }
                        return@withContext
                    }
                    
                    val loanId = UUID.randomUUID().toString()
                    val loan = LoanEntity(
                        id = loanId,
                        lenderId = lenderId,
                        borrowerId = borrower.id,
                        borrowerName = borrower.name,
                        borrowerPhone = borrower.phone,
                        principalAmount = pAmount,
                        interestRate = interestRate.toDoubleOrNull() ?: 0.0,
                        interestType = interestType,
                        durationMonths = duration,
                        startDate = System.currentTimeMillis(),
                        dueDate = System.currentTimeMillis() + (duration.toLong() * 30 * 24 * 60 * 60 * 1000L),
                        status = "Active",
                        notes = notes,
                        syncStatus = 1
                    )
                    
                    // 1. Save Loan locally and remotely
                    loanRepository.createLoan(loan)

                    // 2. Generate and save schedule
                    val scheduleList = LoanCalculator.generateRepaymentSchedule(
                        loanId = loanId,
                        startDateMillis = loan.startDate,
                        principal = loan.principalAmount,
                        annualRate = loan.interestRate,
                        interestType = loan.interestType,
                        months = loan.durationMonths
                    )
                    
                    if (scheduleList.isNotEmpty()) {
                        // Save to local Room
                        repaymentScheduleDao.insertAll(scheduleList)
                        Log.d("CreateLoan", "Generated ${scheduleList.size} schedule rows for loanId: $loanId")
                        Log.d("CreateLoan", "Schedule saved to Room successfully")

                        // Save to remote Firestore
                        scheduleList.forEach { scheduleItem ->
                            firebaseDataSource.saveRepaymentSchedule(scheduleItem)
                        }
                        Log.d("CreateLoan", "Schedule sync to Firestore initiated")
                    }

                    withContext(Dispatchers.Main) {
                        creationState = LoanCreationState.Success(pAmount, liveCalculation.value.emi)
                    }
                }

            } catch (e: Exception) {
                Log.e("CreateLoan", "Critical failure", e)
                withContext(Dispatchers.Main) {
                    creationState = LoanCreationState.Error(e.localizedMessage ?: "Failed to create loan")
                }
            }
        }
    }

    fun resetState() {
        creationState = LoanCreationState.Idle
    }
}
