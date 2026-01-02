package com.epsystem.app.data.model

/**
 * Data class representing app settings stored locally and in Firebase
 */
data class AppSettings(
    val esp32IpAddress: String = "192.168.1.100",
    val esp32Port: Int = 80,
    val notifyMotion: Boolean = true,
    val notifyAccess: Boolean = true,
    val autoLock: Boolean = false,
    val autoLockDelaySeconds: Int = 30,
    val soundEnabled: Boolean = true,
    val soundType: String = "default"
) {
    companion object {
        fun fromMap(map: Map<String, Any?>): AppSettings {
            return AppSettings(
                esp32IpAddress = map["esp32IpAddress"] as? String ?: "192.168.1.100",
                esp32Port = (map["esp32Port"] as? Long)?.toInt() ?: 80,
                notifyMotion = map["notifyMotion"] as? Boolean ?: true,
                notifyAccess = map["notifyAccess"] as? Boolean ?: true,
                autoLock = map["autoLock"] as? Boolean ?: false,
                autoLockDelaySeconds = (map["autoLockDelaySeconds"] as? Long)?.toInt() ?: 30,
                soundEnabled = map["soundEnabled"] as? Boolean ?: true,
                soundType = map["soundType"] as? String ?: "default"
            )
        }
    }
    
    fun toMap(): Map<String, Any?> {
        return mapOf(
            "esp32IpAddress" to esp32IpAddress,
            "esp32Port" to esp32Port,
            "notifyMotion" to notifyMotion,
            "notifyAccess" to notifyAccess,
            "autoLock" to autoLock,
            "autoLockDelaySeconds" to autoLockDelaySeconds,
            "soundEnabled" to soundEnabled,
            "soundType" to soundType
        )
    }
    
    fun getCameraStreamUrl(): String {
        return "http://$esp32IpAddress:$esp32Port/stream"
    }
    
    fun getCaptureUrl(): String {
        return "http://$esp32IpAddress:$esp32Port/capture"
    }
}
