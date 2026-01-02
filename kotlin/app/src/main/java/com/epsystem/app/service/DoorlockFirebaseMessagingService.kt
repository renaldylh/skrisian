package com.epsystem.app.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.epsystem.app.R
import com.epsystem.app.data.local.SettingsPreferences
import com.epsystem.app.data.repository.AuthRepository
import com.epsystem.app.ui.main.MainActivity
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Firebase Cloud Messaging service for handling push notifications
 * Integrated with user settings for notification type and sound preferences
 */
class DoorlockFirebaseMessagingService : FirebaseMessagingService() {
    
    private val job = SupervisorJob()
    private val scope = CoroutineScope(Dispatchers.IO + job)
    private val authRepository = AuthRepository()
    
    private lateinit var settingsPrefs: SettingsPreferences
    
    companion object {
        private const val TAG = "DoorlockFCM"
        private const val CHANNEL_ID_DEFAULT = "doorlock_channel"
        private const val CHANNEL_ID_SILENT = "doorlock_channel_silent"
        private const val NOTIFICATION_ID = 1001
    }
    
    override fun onCreate() {
        super.onCreate()
        settingsPrefs = SettingsPreferences(this)
        createNotificationChannels()
    }
    
    override fun onDestroy() {
        super.onDestroy()
        job.cancel()
    }
    
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d(TAG, "New FCM token: $token")
        
        // Save token to Firebase
        scope.launch {
            authRepository.saveFcmToken(token)
        }
    }
    
    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        Log.d(TAG, "Message received from: ${remoteMessage.from}")
        
        // Check if message contains data payload
        remoteMessage.data.isNotEmpty().let {
            Log.d(TAG, "Message data payload: ${remoteMessage.data}")
            handleDataMessage(remoteMessage.data)
        }
        
        // Check if message contains notification payload
        remoteMessage.notification?.let {
            Log.d(TAG, "Message notification body: ${it.body}")
            showNotification(it.title ?: "Doorlock", it.body ?: "", "info")
        }
    }
    
    private fun handleDataMessage(data: Map<String, String>) {
        val type = data["type"] ?: "info"
        val title = data["title"] ?: "Doorlock"
        val message = data["message"] ?: ""
        
        // Check user settings before showing notification
        when (type) {
            "motion_detected" -> {
                // Check if motion notification is enabled
                if (settingsPrefs.isNotifyMotionEnabled()) {
                    showNotification(title, message, type, NotificationCompat.PRIORITY_HIGH)
                } else {
                    Log.d(TAG, "Motion notification disabled by user settings")
                }
            }
            "door_opened", "door_locked" -> {
                // Check if access notification is enabled
                if (settingsPrefs.isNotifyAccessEnabled()) {
                    val priority = if (type == "door_opened") 
                        NotificationCompat.PRIORITY_HIGH 
                    else 
                        NotificationCompat.PRIORITY_DEFAULT
                    showNotification(title, message, type, priority)
                } else {
                    Log.d(TAG, "Access notification disabled by user settings")
                }
            }
            "access_denied" -> {
                // Always show access denied (security critical)
                showNotification(title, message, type, NotificationCompat.PRIORITY_MAX)
            }
            else -> {
                showNotification(title, message, type)
            }
        }
    }
    
    private fun showNotification(
        title: String,
        message: String,
        type: String,
        priority: Int = NotificationCompat.PRIORITY_DEFAULT
    ) {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        
        // Determine channel and sound based on user settings
        val soundEnabled = settingsPrefs.isSoundEnabled()
        val soundType = settingsPrefs.getSoundType()
        val channelId = if (soundEnabled && soundType != "silent") CHANNEL_ID_DEFAULT else CHANNEL_ID_SILENT
        
        val builder = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(priority)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
        
        // Set sound based on user preference
        if (soundEnabled && soundType != "silent") {
            val soundUri = getSoundUri(soundType)
            builder.setSound(soundUri)
        } else {
            builder.setSilent(true)
        }
        
        // Add vibration for high priority
        if (priority >= NotificationCompat.PRIORITY_HIGH) {
            builder.setVibrate(longArrayOf(0, 500, 200, 500))
        }
        
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(NOTIFICATION_ID + type.hashCode() % 100, builder.build())
    }
    
    private fun getSoundUri(soundType: String): Uri {
        return when (soundType) {
            "bell" -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            "alarm" -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            "default" -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            else -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        }
    }
    
    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            
            // Default channel with sound
            val defaultChannel = NotificationChannel(
                CHANNEL_ID_DEFAULT,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = getString(R.string.notification_channel_desc)
                enableLights(true)
                enableVibration(true)
                setSound(
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
            }
            
            // Silent channel
            val silentChannel = NotificationChannel(
                CHANNEL_ID_SILENT,
                "Notifikasi Senyap",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Notifikasi tanpa suara"
                enableLights(true)
                enableVibration(false)
                setSound(null, null)
            }
            
            notificationManager.createNotificationChannel(defaultChannel)
            notificationManager.createNotificationChannel(silentChannel)
        }
    }
}
