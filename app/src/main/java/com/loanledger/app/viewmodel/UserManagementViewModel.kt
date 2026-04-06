package com.loanledger.app.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestore
import com.loanledger.app.data.local.*
import com.loanledger.app.utils.DatabaseProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

data class UserUiModel(
    val user: UserEntity,
    val totalLoans: Int,
    val totalAmount: Double,
    val totalRecoveredOrPaid: Double
)

class UserManagementViewModel(application: Application) : AndroidViewModel(application) {
    private val database = DatabaseProvider.getDatabase(application)
    private val userDao = database.userDao()
    private val loanDao = database.loanDao()
    private val paymentDao = database.paymentDao()
    private val firestore = FirebaseFirestore.getInstance()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _selectedRole = MutableStateFlow("All")
    val selectedRole = _selectedRole.asStateFlow()

    val users: StateFlow<List<UserUiModel>> = combine(
        userDao.getAllUsers(),
        _searchQuery,
        _selectedRole
    ) { allUsers, query, role ->
        val filtered = allUsers.filter { user ->
            val matchesQuery = user.name.contains(query, ignoreCase = true) || 
                             user.phone.contains(query)
            val matchesRole = role == "All" || user.role.equals(role.removeSuffix("s"), ignoreCase = true)
            matchesQuery && matchesRole
        }

        filtered.map { user ->
            val loans = if (user.role.equals("Lender", ignoreCase = true)) {
                loanDao.getLoansByLenderId(user.id).first()
            } else {
                loanDao.getLoansByBorrowerId(user.id).first()
            }

            val totalAmount = loans.sumOf { it.principalAmount }
            var recoveredOrPaid = 0.0
            
            loans.forEach { loan ->
                val payments = paymentDao.getPaymentsByLoanId(loan.id).first()
                recoveredOrPaid += payments.filter { it.confirmedByLender && it.confirmedByBorrower }.sumOf { it.amount }
            }

            UserUiModel(user, loans.size, totalAmount, recoveredOrPaid)
        }
    }.flowOn(Dispatchers.IO).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        fetchAllUsersFromFirestore()
    }

    private fun fetchAllUsersFromFirestore() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val snapshot = firestore.collection("users").get().await()
                snapshot.documents.forEach { doc ->
                    val data = doc.data
                    if (data != null) {
                        val userEntity = UserEntity(
                            id = doc.id,
                            name = data["name"] as? String ?: "",
                            phone = data["phone"] as? String ?: "",
                            email = data["email"] as? String ?: "",
                            role = data["role"] as? String ?: "",
                            accountStatus = data["accountStatus"] as? String ?: "active",
                            fcmToken = data["fcmToken"] as? String ?: "",
                            syncStatus = 0
                        )
                        userDao.insert(userEntity)
                    }
                }
                Log.d("UserManagementVM", "Users refreshed from Firestore")
            } catch (e: Exception) {
                Log.e("UserManagementVM", "Manual user fetch failed", e)
            }
        }
    }

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun onRoleFilterChange(role: String) {
        _selectedRole.value = role
    }

    fun toggleUserSuspension(user: UserEntity) {
        val newStatus = if (user.accountStatus == "active") "suspended" else "active"
        viewModelScope.launch(Dispatchers.IO) {
            try {
                // 1. Update local DB
                userDao.update(user.copy(accountStatus = newStatus))
                
                // 2. Update Firestore
                firestore.collection("users").document(user.id).update("accountStatus", newStatus).await()
                
                Log.d("UserManagementVM", "User ${user.name} status updated to $newStatus")
            } catch (e: Exception) {
                Log.e("UserManagementVM", "Failed to toggle suspension", e)
            }
        }
    }
}
