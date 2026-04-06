package com.loanledger.app.data.remote

data class User(
    val uid: String = "",
    val name: String = "",
    val phone: String = "",
    val email: String = "",
    val role: String = "",
    val accountStatus: String = "active", // active or suspended
    val createdAt: Long = System.currentTimeMillis()
)
