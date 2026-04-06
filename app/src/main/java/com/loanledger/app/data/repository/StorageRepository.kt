package com.loanledger.app.data.repository

import android.net.Uri
import android.util.Log
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.tasks.await

class StorageRepository {
    private val storage = FirebaseStorage.getInstance()

    suspend fun uploadPaymentProof(imageUri: Uri, paymentId: String): Result<String> {
        Log.d("StorageRepo", "Starting upload for paymentId: $paymentId")
        return try {
            val ref = storage.reference.child("payment_proofs/$paymentId.jpg")
            ref.putFile(imageUri).await()
            val downloadUrl = ref.downloadUrl.await().toString()
            Log.d("StorageRepo", "Upload successful: $downloadUrl")
            Result.success(downloadUrl)
        } catch (e: Exception) {
            Log.e("StorageRepo", "Upload failed", e)
            Result.failure(e)
        }
    }
}
