package com.loanledger.app.viewmodel

import android.util.Log
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.loanledger.app.data.remote.User
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.loanledger.app.data.local.UserEntity
import com.loanledger.app.utils.DatabaseProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

class AuthViewModel(application: Application) : AndroidViewModel(application) {
    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()

    private val _isLoading = mutableStateOf(false)
    val isLoading: State<Boolean> = _isLoading

    private val _error = mutableStateOf<String?>(null)
    val error: State<String?> = _error

    fun checkUserSession(onResult: (String?) -> Unit) {
        val currentUser = auth.currentUser
        if (currentUser != null) {
            viewModelScope.launch {
                try {
                    val document = firestore.collection("users").document(currentUser.uid).get().await()
                    val user = document.toObject(User::class.java)

                    // Session Protection: Block suspended users
                    if (user?.accountStatus == "suspended") {
                        auth.signOut()
                        _error.value = "Your account has been suspended"
                        onResult(null)
                        return@launch
                    }

                    // Route Protection: Only allow specific email for Admin role
                    if (user?.role == "Admin" && currentUser.email != "heykssonu@gmail.com") {
                        auth.signOut()
                        _error.value = "Unauthorized access detected"
                        onResult(null)
                    } else {
                        onResult(user?.role)
                    }
                } catch (e: Exception) {
                    onResult(null)
                }
            }
        } else {
            onResult(null)
        }
    }

    fun login(email: String, password: String, onSuccess: (String) -> Unit) {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            try {
                Log.d("AuthViewModel", "Attempting login for: $email")
                val authResult = auth.signInWithEmailAndPassword(email, password).await()
                val firebaseUser = authResult.user ?: throw Exception("Failed to get user")
                val uid = firebaseUser.uid

                val document = firestore.collection("users").document(uid).get().await()
                val user = document.toObject(User::class.java) ?: throw Exception("User profile not found")

                // Login Protection: Block suspended users
                if (user.accountStatus == "suspended") {
                    auth.signOut()
                    throw Exception("Your account has been suspended. Please contact support.")
                }

                // Route Protection: Only allow specific email for Admin role
                if (user.role == "Admin" && firebaseUser.email != "heykssonu@gmail.com") {
                    auth.signOut()
                    throw Exception("Unauthorized access detected")
                }

                Log.d("AuthViewModel", "Login successful, role: ${user.role}")
                onSuccess(user.role)
            } catch (e: Exception) {
                Log.e("AuthViewModel", "Login error", e)
                val msg = e.message ?: ""
                _error.value = when {
                    msg.contains("suspended", ignoreCase = true) -> msg
                    msg.contains("Unauthorized", ignoreCase = true) -> msg

                    msg.contains("credential", ignoreCase = true) ||
                    msg.contains("password", ignoreCase = true) || 
                    msg.contains("invalid", ignoreCase = true) -> 
                        "Wrong email or password. Please try again."
                    
                    msg.contains("no user", ignoreCase = true) || 
                    msg.contains("user not found", ignoreCase = true) -> 
                        "No account found with this email. Please register first."
                    
                    msg.contains("network", ignoreCase = true) || 
                    msg.contains("internet", ignoreCase = true) -> 
                        "No internet connection. Please check your network."
                    
                    msg.contains("too many requests", ignoreCase = true) || 
                    msg.contains("blocked", ignoreCase = true) -> 
                        "Too many failed attempts. Please try again after some time."
                    
                    else -> "Login failed. Please try again."
                }
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun register(
        name: String,
        phone: String,
        email: String,
        password: String,
        role: String,
        onSuccess: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            try {
                // 1. Phone duplicate check runs BEFORE Firebase Auth creation
                val phoneQuery = firestore.collection("users")
                    .whereEqualTo("phone", phone)
                    .get()
                    .await()

                Log.d("RegisterDebug", "Phone check result: ${phoneQuery.isEmpty}")

                if (!phoneQuery.isEmpty) {
                    throw Exception("Phone number is already registered")
                }

                // 2. Create Firebase Auth account
                val authResult = auth.createUserWithEmailAndPassword(email, password).await()
                val uid = authResult.user?.uid ?: throw Exception("Failed to get UID")

                val user = User(
                    uid = uid,
                    name = name,
                    phone = phone,
                    email = email,
                    role = role,
                    accountStatus = "active"
                )
                
                // 3. Save to Firestore
                firestore.collection("users").document(uid).set(user).await()

                // 4. Wrap Room insert in separate try-catch to prevent registration failure on local DB error
                try {
                    withContext(Dispatchers.IO) {
                        val db = DatabaseProvider.getDatabase(getApplication())
                        val userEntity = UserEntity(
                            id = uid,
                            name = name,
                            phone = phone,
                            email = email,
                            role = role,
                            accountStatus = "active",
                            syncStatus = 0
                        )
                        db.userDao().insert(userEntity)
                    }
                } catch (roomError: Exception) {
                    Log.e("AuthViewModel", "Room insert failed but continuing", roomError)
                }

                // 5. Success callback called after Firestore save regardless of Room
                onSuccess(role)

            } catch (e: Exception) {
                Log.e("RegisterDebug", "Registration error: ${e.message} ${e.cause}")
                Log.e("AuthViewModel", "Registration error", e)
                val msg = e.message ?: ""
                _error.value = when {
                    // 1) Phone Duplicate
                    msg.contains("Phone number is already registered", ignoreCase = true) || 
                    msg.contains("already registered", ignoreCase = true) -> 
                        "This phone number is already registered. Please use a different number."
                    
                    // 2) Email Duplicate
                    msg.contains("email address is already in use", ignoreCase = true) || 
                    msg.contains("already in use", ignoreCase = true) -> 
                        "This email is already registered. Please login instead."
                    
                    // 3) Bad Email Format
                    msg.contains("badly formatted", ignoreCase = true) || 
                    msg.contains("invalid email", ignoreCase = true) -> 
                        "Please enter a valid email address."
                    
                    // 4) Weak Password
                    msg.contains("weak password", ignoreCase = true) || 
                    msg.contains("password should be at least", ignoreCase = true) -> 
                        "Password is too weak. Use at least 8 characters with a special character."
                    
                    // 5) PERMISSION_DENIED
                    msg.contains("PERMISSION_DENIED", ignoreCase = true) -> 
                        "Registration failed. Please try again."
                    
                    // 6) Network Issues
                    msg.contains("network", ignoreCase = true) || 
                    msg.contains("internet", ignoreCase = true) || 
                    msg.contains("timeout", ignoreCase = true) || 
                    msg.contains("Unable to resolve host", ignoreCase = true) -> 
                        "No internet connection. Please check your network."
                    
                    // 7) Default
                    else -> "Registration failed. Please try again."
                }
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun logout(onSuccess: () -> Unit) {
        auth.signOut()
        onSuccess()
    }

    fun clearError() {
        _error.value = null
    }
}
