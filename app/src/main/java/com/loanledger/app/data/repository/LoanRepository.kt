package com.loanledger.app.data.repository

import android.util.Log
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FirebaseFirestore
import com.loanledger.app.data.local.LoanDao
import com.loanledger.app.data.local.LoanEntity
import com.loanledger.app.data.remote.FirebaseDataSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LoanRepository(
    private val loanDao: LoanDao,
    private val firebaseDataSource: FirebaseDataSource
) {
    private val firestore = FirebaseFirestore.getInstance()

    suspend fun createLoan(loan: LoanEntity) = withContext(Dispatchers.IO) {
        val pendingLoan = loan.copy(syncStatus = 1)
        loanDao.insert(pendingLoan)

        val result = firebaseDataSource.saveLoan(pendingLoan)
        if (result.isSuccess) {
            loanDao.update(pendingLoan.copy(syncStatus = 0))
        }
    }

    fun getLenderLoans(lenderId: String): Flow<List<LoanEntity>> {
        return loanDao.getLoansByLenderId(lenderId)
    }

    fun getBorrowerLoans(borrowerId: String): Flow<List<LoanEntity>> {
        return loanDao.getLoansByBorrowerId(borrowerId)
    }

    suspend fun updateLoanStatus(loan: LoanEntity, newStatus: String) = withContext(Dispatchers.IO) {
        val updatedLoan = loan.copy(status = newStatus, syncStatus = 1)
        loanDao.update(updatedLoan)

        val result = firebaseDataSource.saveLoan(updatedLoan)
        if (result.isSuccess) {
            loanDao.update(updatedLoan.copy(syncStatus = 0))
        }
    }

    /**
     * Real-time sync from Firestore to Room
     */
    fun syncLoansFromFirestore(lenderId: String, scope: CoroutineScope) {
        firestore.collection("loans")
            .whereEqualTo("lenderId", lenderId)
            .addSnapshotListener { snapshots, e ->
                if (e != null) {
                    Log.w("LoanRepository", "Listen failed.", e)
                    return@addSnapshotListener
                }

                snapshots?.documentChanges?.forEach { dc ->
                    val loan = dc.document.toObject(LoanEntity::class.java)
                    
                    scope.launch(Dispatchers.IO) {
                        when (dc.type) {
                            DocumentChange.Type.ADDED, DocumentChange.Type.MODIFIED -> {
                                // Update local Room with remote truth, set syncStatus to 0
                                loanDao.insert(loan.copy(syncStatus = 0))
                                Log.d("LoanRepository", "Synced (Added/Modified): ${loan.id}")
                            }
                            DocumentChange.Type.REMOVED -> {
                                loanDao.delete(loan)
                                Log.d("LoanRepository", "Synced (Removed): ${loan.id}")
                            }
                        }
                    }
                }
            }
    }
}
