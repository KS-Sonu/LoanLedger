package com.loanledger.app.viewmodel

import android.app.Application
import android.util.Log
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.loanledger.app.data.local.*
import com.loanledger.app.data.remote.FirebaseDataSource
import com.loanledger.app.data.repository.LoanRepository
import com.loanledger.app.data.repository.PaymentRepository
import com.loanledger.app.data.repository.UserRepository
import com.loanledger.app.utils.AmountFormatter
import com.loanledger.app.utils.DatabaseProvider
import com.loanledger.app.utils.LoanCalculator
import com.loanledger.app.utils.NotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

class LoanDetailViewModel(application: Application) : AndroidViewModel(application) {
    private val database = DatabaseProvider.getDatabase(application)
    private val loanDao = database.loanDao()
    private val paymentDao = database.paymentDao()
    private val scheduleDao = database.repaymentScheduleDao()
    private val notificationDao = database.notificationDao()
    private val userDao = database.userDao()
    private val disputeDao = database.disputeDao()
    
    private val firebaseDataSource = FirebaseDataSource()
    private val loanRepository = LoanRepository(loanDao, firebaseDataSource)
    private val paymentRepository = PaymentRepository(application, database, firebaseDataSource)
    private val userRepository = UserRepository(userDao)

    private val _loanId = MutableStateFlow<String?>(null)
    
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val loan: StateFlow<LoanEntity?> = _loanId.flatMapLatest { id ->
        if (id == null) flowOf<LoanEntity?>(null)
        else flow { emit(loanDao.getLoanById(id)) }.flowOn(Dispatchers.IO)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val lenderName: StateFlow<String> = loan.flatMapLatest { l ->
        if (l == null) flowOf("Lender")
        else flow { emit(userDao.getUserById(l.lenderId)?.name ?: "Lender") }.flowOn(Dispatchers.IO)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "Lender")

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val schedule: StateFlow<List<RepaymentScheduleEntity>> = _loanId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList())
        else scheduleDao.getScheduleByLoanId(id).flowOn(Dispatchers.IO)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val payments: StateFlow<List<PaymentEntity>> = _loanId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList())
        else paymentDao.getPaymentsByLoanId(id).flowOn(Dispatchers.IO)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val disputes: StateFlow<List<DisputeEntity>> = _loanId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList())
        else disputeDao.getDisputesByLoanId(id).flowOn(Dispatchers.IO)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalPaid: StateFlow<Double> = combine(loan, payments) { currentLoan, list ->
        if (currentLoan == null) return@combine 0.0
        
        // Fix: If loan is completed, total paid equals the full repayable amount
        if (currentLoan.status.lowercase() == "completed") {
            val interest = if (currentLoan.interestType == "Compound") {
                LoanCalculator.calculateCompoundInterest(currentLoan.principalAmount, currentLoan.interestRate, currentLoan.durationMonths)
            } else {
                LoanCalculator.calculateSimpleInterest(currentLoan.principalAmount, currentLoan.interestRate, currentLoan.durationMonths)
            }
            return@combine currentLoan.principalAmount + interest
        }

        list.filter { it.confirmedByLender && it.confirmedByBorrower }.sumOf { it.amount }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val remainingBalance: StateFlow<Double> = combine(loan, totalPaid) { currentLoan, paid ->
        if (currentLoan == null) return@combine 0.0
        
        // Fix: If completed, remaining balance is always 0.0
        if (currentLoan.status.lowercase() == "completed") return@combine 0.0

        val interest = if (currentLoan.interestType == "Compound") {
            LoanCalculator.calculateCompoundInterest(currentLoan.principalAmount, currentLoan.interestRate, currentLoan.durationMonths)
        } else {
            LoanCalculator.calculateSimpleInterest(currentLoan.principalAmount, currentLoan.interestRate, currentLoan.durationMonths)
        }
        val totalRepayable = currentLoan.principalAmount + interest
        val remaining = (totalRepayable - paid).coerceAtLeast(0.0)
        
        if (remaining <= 0.5 && currentLoan.status != "completed") {
            completeLoan(currentLoan)
        }
        remaining
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    var showReminderDialog by mutableStateOf(false)

    fun setLoanId(id: String) {
        _loanId.value = id
    }

    private fun completeLoan(loan: LoanEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val updatedLoan = loan.copy(status = "completed", syncStatus = 1)
            loanDao.update(updatedLoan)
            firebaseDataSource.saveLoan(updatedLoan)
            Log.d("LoanDetail", "Loan marked as COMPLETED: ${loan.id}")
        }
    }

    fun generateMissingSchedule() {
        val currentLoan = loan.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val scheduleList = LoanCalculator.generateRepaymentSchedule(
                    loanId = currentLoan.id,
                    startDateMillis = currentLoan.startDate,
                    principal = currentLoan.principalAmount,
                    annualRate = currentLoan.interestRate,
                    interestType = currentLoan.interestType,
                    months = currentLoan.durationMonths
                )

                if (scheduleList.isNotEmpty()) {
                    scheduleDao.insertAll(scheduleList)
                    scheduleList.forEach { firebaseDataSource.saveRepaymentSchedule(it) }
                    
                    withContext(Dispatchers.Main) {
                        Toast.makeText(getApplication(), "Schedule generated successfully", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                Log.e("LoanDetailViewModel", "Failed to generate schedule", e)
            }
        }
    }

    fun sendReminder(type: String) {
        val currentLoan = loan.value ?: return
        val borrowerId = currentLoan.borrowerId

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val borrower = userRepository.getUser(borrowerId)
                val token = borrower?.fcmToken ?: return@launch

                val scheduleItems = schedule.value
                val item = if (type == "Upcoming") {
                    scheduleItems.firstOrNull { it.status == "Pending" }
                } else {
                    scheduleItems.firstOrNull { it.status == "Overdue" }
                }
                item ?: return@launch

                val currencyFormat = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
                val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
                val amount = currencyFormat.format(item.amountDue)
                val date = dateFormat.format(Date(item.dueDate))

                val title = "Payment Reminder from LoanLedger"
                val message = "You have a payment of $amount due on $date. Please arrange payment."

                notificationDao.insert(
                    NotificationEntity(
                        id = UUID.randomUUID().toString(),
                        userId = borrowerId,
                        title = title,
                        message = message,
                        createdAt = System.currentTimeMillis()
                    )
                )
                
                NotificationHelper.sendPushNotification(token, title, message)
            } catch (e: Exception) {
                Log.e("LoanDetailViewModel", "Failed to send reminder", e)
            }
        }
    }
}
