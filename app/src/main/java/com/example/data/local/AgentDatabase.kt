package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "automation_tasks")
data class AutomationTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val triggerType: String, // PERIODIC_SYNC, NOTIFICATION_DIGEST, ACCESSIBILITY_CHECK, NETLIFY_POLL
    val actionType: String,  // SYNC_NETLIFY, SPEAK_SUMMARY, CHECK_COMMANDS
    val payload: String = "",
    val intervalMinutes: Int = 30,
    val isEnabled: Boolean = true,
    val lastRunAt: Long = 0L,
    val lastStatus: String = "Scheduled",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "activity_logs")
data class AgentActivityLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val source: String,   // VOICE, GEMINI, NETLIFY, ACCESSIBILITY, AUTOMATION, WHATSAPP, INSTAGRAM, CALL
    val title: String,
    val detail: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "captured_notifications")
data class CapturedNotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val packageName: String,
    val appLabel: String,
    val title: String,
    val text: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Dao
interface AgentDao {
    @Query("SELECT * FROM automation_tasks ORDER BY createdAt DESC")
    fun observeTasks(): Flow<List<AutomationTaskEntity>>

    @Query("SELECT * FROM automation_tasks WHERE isEnabled = 1")
    suspend fun getEnabledTasks(): List<AutomationTaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: AutomationTaskEntity): Long

    @Update
    suspend fun updateTask(task: AutomationTaskEntity)

    @Query("DELETE FROM automation_tasks WHERE id = :id")
    suspend fun deleteTask(id: Long)

    @Query("SELECT * FROM activity_logs ORDER BY timestamp DESC LIMIT 100")
    fun observeLogs(): Flow<List<AgentActivityLogEntity>>

    @Insert
    suspend fun insertLog(log: AgentActivityLogEntity)

    @Query("DELETE FROM activity_logs")
    suspend fun clearLogs()

    @Query("SELECT * FROM captured_notifications ORDER BY timestamp DESC LIMIT 50")
    fun observeNotifications(): Flow<List<CapturedNotificationEntity>>

    @Query("SELECT * FROM captured_notifications ORDER BY timestamp DESC LIMIT 10")
    suspend fun getRecentNotifications(): List<CapturedNotificationEntity>

    @Insert
    suspend fun insertNotification(notification: CapturedNotificationEntity)

    @Query("DELETE FROM captured_notifications")
    suspend fun clearNotifications()
}

@Database(
    entities = [
        AutomationTaskEntity::class,
        AgentActivityLogEntity::class,
        CapturedNotificationEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AgentDatabase : RoomDatabase() {
    abstract fun agentDao(): AgentDao

    companion object {
        @Volatile
        private var INSTANCE: AgentDatabase? = null

        fun getInstance(context: Context): AgentDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AgentDatabase::class.java,
                    "ai_mobile_agent.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
