package com.epsystem.app.data.local

import android.content.Context
import android.content.SharedPreferences
import com.epsystem.app.data.model.AppSettings

/**
 * Helper class for storing settings locally using SharedPreferences
 * Used for quick access by notification service without waiting for Firebase
 */
class SettingsPreferences(context: Context) {
    
    companion object {
        private const val PREFS_NAME = "epsystem_settings"
        private const val KEY_ESP32_IP = "esp32_ip"
        private const val KEY_ESP32_PORT = "esp32_port"
        private const val KEY_NOTIFY_MOTION = "notify_motion"
        private const val KEY_NOTIFY_ACCESS = "notify_access"
        private const val KEY_AUTO_LOCK = "auto_lock"
        private const val KEY_AUTO_LOCK_DELAY = "auto_lock_delay"
        private const val KEY_SOUND_ENABLED = "sound_enabled"
        private const val KEY_SOUND_TYPE = "sound_type"
    }
    
    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    
    /**
     * Save settings to local preferences
     */
    fun saveSettings(settings: AppSettings) {
        prefs.edit().apply {
            putString(KEY_ESP32_IP, settings.esp32IpAddress)
            putInt(KEY_ESP32_PORT, settings.esp32Port)
            putBoolean(KEY_NOTIFY_MOTION, settings.notifyMotion)
            putBoolean(KEY_NOTIFY_ACCESS, settings.notifyAccess)
            putBoolean(KEY_AUTO_LOCK, settings.autoLock)
            putInt(KEY_AUTO_LOCK_DELAY, settings.autoLockDelaySeconds)
            putBoolean(KEY_SOUND_ENABLED, settings.soundEnabled)
            putString(KEY_SOUND_TYPE, settings.soundType)
            apply()
        }
    }
    
    /**
     * Get settings from local preferences
     */
    fun getSettings(): AppSettings {
        return AppSettings(
            esp32IpAddress = prefs.getString(KEY_ESP32_IP, "192.168.1.100") ?: "192.168.1.100",
            esp32Port = prefs.getInt(KEY_ESP32_PORT, 80),
            notifyMotion = prefs.getBoolean(KEY_NOTIFY_MOTION, true),
            notifyAccess = prefs.getBoolean(KEY_NOTIFY_ACCESS, true),
            autoLock = prefs.getBoolean(KEY_AUTO_LOCK, false),
            autoLockDelaySeconds = prefs.getInt(KEY_AUTO_LOCK_DELAY, 30),
            soundEnabled = prefs.getBoolean(KEY_SOUND_ENABLED, true),
            soundType = prefs.getString(KEY_SOUND_TYPE, "default") ?: "default"
        )
    }
    
    // Quick access methods for notification service
    fun isNotifyMotionEnabled(): Boolean = prefs.getBoolean(KEY_NOTIFY_MOTION, true)
    fun isNotifyAccessEnabled(): Boolean = prefs.getBoolean(KEY_NOTIFY_ACCESS, true)
    fun isSoundEnabled(): Boolean = prefs.getBoolean(KEY_SOUND_ENABLED, true)
    fun getSoundType(): String = prefs.getString(KEY_SOUND_TYPE, "default") ?: "default"
}
