package com.epsystem.app.data.model

/**
 * Data class representing a user in the system
 */
data class User(
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val createdAt: Long = System.currentTimeMillis()
)
