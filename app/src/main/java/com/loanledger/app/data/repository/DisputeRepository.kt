package com.loanledger.app.data.repository

import com.loanledger.app.data.local.DisputeDao
import com.loanledger.app.data.local.DisputeEntity
import com.loanledger.app.data.remote.FirebaseDataSource
import kotlinx.coroutines.flow.Flow

class DisputeRepository(
    private val disputeDao: DisputeDao,
    private val firebaseDataSource: FirebaseDataSource
) {
    suspend fun raiseDispute(dispute: DisputeEntity) {
        val pendingDispute = dispute.copy(syncStatus = 1)
        disputeDao.insert(pendingDispute)

        val result = firebaseDataSource.saveDispute(pendingDispute)
        if (result.isSuccess) {
            disputeDao.update(pendingDispute.copy(syncStatus = 0))
        }
    }

    suspend fun updateDisputeResponse(disputeId: String, lenderResponse: String, borrowerResponse: String) {
        // 1. Update locally
        disputeDao.updateDisputeResponse(disputeId, lenderResponse, borrowerResponse)

        // 2. Sync with Firebase - Not implemented in this snippet but would fetch, copy, and save
    }

    fun getDisputesByLoanId(loanId: String): Flow<List<DisputeEntity>> {
        return disputeDao.getDisputesByLoanId(loanId)
    }

    fun getAllDisputes(): Flow<List<DisputeEntity>> {
        return disputeDao.getAllDisputes()
    }
}
