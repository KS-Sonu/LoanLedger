package com.loanledger.app.data.remote

import com.google.firebase.firestore.FirebaseFirestore
import com.loanledger.app.data.local.*
import kotlinx.coroutines.tasks.await

class FirebaseDataSource {
    private val firestore = FirebaseFirestore.getInstance()

    suspend fun saveUser(user: UserEntity): Result<Unit> = try {
        firestore.collection("users").document(user.id).set(user).await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun saveLoan(loan: LoanEntity): Result<Unit> = try {
        firestore.collection("loans").document(loan.id).set(loan).await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun savePayment(payment: PaymentEntity): Result<Unit> = try {
        firestore.collection("payments").document(payment.id).set(payment).await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun saveRepaymentSchedule(schedule: RepaymentScheduleEntity): Result<Unit> = try {
        firestore.collection("repayment_schedules").document(schedule.id).set(schedule).await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun saveDispute(dispute: DisputeEntity): Result<Unit> = try {
        firestore.collection("disputes").document(dispute.id).set(dispute).await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun fetchLoansByLenderId(lenderId: String): Result<List<LoanEntity>> = try {
        val snapshot = firestore.collection("loans")
            .whereEqualTo("lenderId", lenderId)
            .get()
            .await()
        val loans = snapshot.toObjects(LoanEntity::class.java)
        Result.success(loans)
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun fetchLoansByBorrowerId(borrowerId: String): Result<List<LoanEntity>> = try {
        val snapshot = firestore.collection("loans")
            .whereEqualTo("borrowerId", borrowerId)
            .get()
            .await()
        val loans = snapshot.toObjects(LoanEntity::class.java)
        Result.success(loans)
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun findBorrowerByPhone(phone: String): Result<UserEntity?> = try {
        val snapshot = firestore.collection("users")
            .whereEqualTo("phone", phone)
            .whereEqualTo("role", "Borrower")
            .get()
            .await()
        if (snapshot.isEmpty) {
            Result.success(null)
        } else {
            val user = snapshot.documents[0].toObject(User::class.java)
            // Map User remote to UserEntity local
            val entity = user?.let {
                UserEntity(
                    id = it.uid,
                    name = it.name,
                    phone = it.phone,
                    email = it.email,
                    role = it.role
                )
            }
            Result.success(entity)
        }
    } catch (e: Exception) {
        Result.failure(e)
    }
}
