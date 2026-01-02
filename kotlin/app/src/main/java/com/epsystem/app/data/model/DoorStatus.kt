package com.epsystem.app.data.model

/**
 * Data class representing the current status of the door
 */
data class DoorStatus(
    val isLocked: Boolean = true,
    val lastUpdated: Long = System.currentTimeMillis(),
    val lastUpdatedBy: String = "",
    val isOnline: Boolean = false
) {
    companion object {
        fun fromMap(map: Map<String, Any?>): DoorStatus {
            return DoorStatus(
                isLocked = map["isLocked"] as? Boolean ?: true,
                lastUpdated = (map["lastUpdated"] as? Long) ?: System.currentTimeMillis(),
                lastUpdatedBy = map["lastUpdatedBy"] as? String ?: "",
                isOnline = map["isOnline"] as? Boolean ?: false
            )
        }
    }
    
    fun toMap(): Map<String, Any?> {
        return mapOf(
            "isLocked" to isLocked,
            "lastUpdated" to lastUpdated,
            "lastUpdatedBy" to lastUpdatedBy,
            "isOnline" to isOnline
        )
    }
}
