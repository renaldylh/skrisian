package com.epsystem.app.data.model

/**
 * Data class representing a log entry for door access events
 */
data class LogEntry(
    val id: String = "",
    val type: LogType = LogType.UNKNOWN,
    val message: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val userId: String = "",
    val imageUrl: String? = null
) {
    enum class LogType {
        DOOR_OPENED,
        DOOR_LOCKED,
        ACCESS_GRANTED,
        ACCESS_DENIED,
        MOTION_DETECTED,
        UNKNOWN
    }
    
    companion object {
        fun fromMap(id: String, map: Map<String, Any?>): LogEntry {
            return LogEntry(
                id = id,
                type = LogType.entries.find { 
                    it.name == (map["type"] as? String ?: "") 
                } ?: LogType.UNKNOWN,
                message = map["message"] as? String ?: "",
                timestamp = (map["timestamp"] as? Long) ?: System.currentTimeMillis(),
                userId = map["userId"] as? String ?: "",
                imageUrl = map["imageUrl"] as? String
            )
        }
    }
    
    fun toMap(): Map<String, Any?> {
        return mapOf(
            "type" to type.name,
            "message" to message,
            "timestamp" to timestamp,
            "userId" to userId,
            "imageUrl" to imageUrl
        )
    }
    
    fun getDescription(): String {
        return when (type) {
            LogType.DOOR_OPENED -> "Pintu dibuka."
            LogType.DOOR_LOCKED -> "Otomatisasi sistem aktif."
            LogType.ACCESS_GRANTED -> "Akses diberikan melalui verifikasi wajah."
            LogType.ACCESS_DENIED -> "Akses ditolak oleh sistem."
            LogType.MOTION_DETECTED -> "Gerakan terdeteksi di area."
            LogType.UNKNOWN -> message
        }
    }
}
