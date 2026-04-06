package com.loanledger.app.utils

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException

object NotificationHelper {

    private const val FCM_API = "https://fcm.googleapis.com/fcm/send"
    // IMPORTANT: Replace with your actual server key from Firebase Console
    // This should NOT be stored in client-side code in a production app.
    // Use a backend server or Cloud Function to send notifications securely.
    private const val SERVER_KEY = "YOUR_SERVER_KEY_HERE"

    suspend fun sendPushNotification(token: String, title: String, message: String) = withContext(Dispatchers.IO) {
        val client = OkHttpClient()

        val json = JSONObject()
        val notificationJson = JSONObject()
        notificationJson.put("title", title)
        notificationJson.put("body", message)

        json.put("to", token)
        json.put("notification", notificationJson)

        val body = json.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = Request.Builder()
            .url(FCM_API)
            .post(body)
            .addHeader("Authorization", "key=$SERVER_KEY")
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.e("NotificationHelper", "Failed to send notification: ${response.body?.string()}")
                } else {
                    Log.d("NotificationHelper", "Notification sent successfully")
                }
            }
        } catch (e: IOException) {
            Log.e("NotificationHelper", "Error sending notification", e)
        }
    }
}
