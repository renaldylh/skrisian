package com.epsystem.app.data.repository

import com.epsystem.app.data.model.DoorStatus
import com.epsystem.app.data.model.LogEntry
import com.epsystem.app.data.model.AppSettings
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.*
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Repository for door-related Firebase operations
 */
@Suppress("UNCHECKED_CAST")
class DoorRepository {
    
    private val database = FirebaseDatabase.getInstance()
    private val auth = FirebaseAuth.getInstance()
    
    private val doorStatusRef = database.getReference("doorStatus")
    private val logsRef = database.getReference("logs")
    private val settingsRef = database.getReference("settings")
    private val commandsRef = database.getReference("commands")
    
    /**
     * Observe door status in real-time
     */
    fun observeDoorStatus(): Flow<DoorStatus> = callbackFlow {
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val map = snapshot.value as? Map<String, Any?> ?: emptyMap()
                val status = DoorStatus.fromMap(map)
                trySend(status)
            }
            
            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }
        
        doorStatusRef.addValueEventListener(listener)
        
        awaitClose {
            doorStatusRef.removeEventListener(listener)
        }
    }
    
    /**
     * Get door status once
     */
    suspend fun getDoorStatus(): Result<DoorStatus> {
        return try {
            val snapshot = doorStatusRef.get().await()
            val map = snapshot.value as? Map<String, Any?> ?: emptyMap()
            Result.success(DoorStatus.fromMap(map))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    /**
     * Send lock command to ESP32
     */
    suspend fun lockDoor(): Result<Unit> {
        return try {
            val userId = auth.currentUser?.uid ?: ""
            val command = mapOf(
                "action" to "LOCK",
                "timestamp" to ServerValue.TIMESTAMP,
                "userId" to userId
            )
            commandsRef.push().setValue(command).await()
            
            // Update door status
            doorStatusRef.updateChildren(
                mapOf(
                    "isLocked" to true,
                    "lastUpdated" to ServerValue.TIMESTAMP,
                    "lastUpdatedBy" to userId
                )
            ).await()
            
            // Add log entry
            addLogEntry(LogEntry.LogType.DOOR_LOCKED, "Pintu dikunci melalui aplikasi")
            
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    /**
     * Send unlock command to ESP32
     */
    suspend fun unlockDoor(): Result<Unit> {
        return try {
            val userId = auth.currentUser?.uid ?: ""
            val command = mapOf(
                "action" to "UNLOCK",
                "timestamp" to ServerValue.TIMESTAMP,
                "userId" to userId
            )
            commandsRef.push().setValue(command).await()
            
            // Update door status
            doorStatusRef.updateChildren(
                mapOf(
                    "isLocked" to false,
                    "lastUpdated" to ServerValue.TIMESTAMP,
                    "lastUpdatedBy" to userId
                )
            ).await()
            
            // Add log entry
            addLogEntry(LogEntry.LogType.DOOR_OPENED, "Pintu dibuka melalui aplikasi")
            
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    /**
     * Observe logs in real-time
     */
    fun observeLogs(limit: Int = 50): Flow<List<LogEntry>> = callbackFlow {
        val query = logsRef.orderByChild("timestamp").limitToLast(limit)
        
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val logs = mutableListOf<LogEntry>()
                snapshot.children.forEach { child ->
                    val map = child.value as? Map<String, Any?>
                    if (map != null) {
                        logs.add(LogEntry.fromMap(child.key ?: "", map))
                    }
                }
                // Sort by timestamp descending (newest first)
                logs.sortByDescending { it.timestamp }
                trySend(logs)
            }
            
            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }
        
        query.addValueEventListener(listener)
        
        awaitClose {
            query.removeEventListener(listener)
        }
    }
    
    /**
     * Add a log entry
     */
    suspend fun addLogEntry(type: LogEntry.LogType, message: String, imageUrl: String? = null): Result<Unit> {
        return try {
            val userId = auth.currentUser?.uid ?: ""
            val entry = LogEntry(
                type = type,
                message = message,
                timestamp = System.currentTimeMillis(),
                userId = userId,
                imageUrl = imageUrl
            )
            logsRef.push().setValue(entry.toMap()).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    /**
     * Get settings
     */
    suspend fun getSettings(): Result<AppSettings> {
        return try {
            val userId = auth.currentUser?.uid ?: ""
            val snapshot = settingsRef.child(userId).get().await()
            val map = snapshot.value as? Map<String, Any?> ?: emptyMap()
            Result.success(AppSettings.fromMap(map))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    /**
     * Save settings
     */
    suspend fun saveSettings(settings: AppSettings): Result<Unit> {
        return try {
            val userId = auth.currentUser?.uid ?: ""
            settingsRef.child(userId).setValue(settings.toMap()).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    /**
     * Observe settings in real-time
     */
    fun observeSettings(): Flow<AppSettings> = callbackFlow {
        val userId = auth.currentUser?.uid ?: ""
        val ref = settingsRef.child(userId)
        
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val map = snapshot.value as? Map<String, Any?> ?: emptyMap()
                trySend(AppSettings.fromMap(map))
            }
            
            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }
        
        ref.addValueEventListener(listener)
        
        awaitClose {
            ref.removeEventListener(listener)
        }
    }
}
