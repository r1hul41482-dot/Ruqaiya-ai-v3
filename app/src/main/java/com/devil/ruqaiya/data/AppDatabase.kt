package com.devil.ruqaiya.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "memories")
data class MemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val keyLabel: String,
    val valueText: String,
    val category: String = "fact",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val threadId: String = "default",
    val role: String, // "user" or "assistant"
    val content: String,
    val modelUsed: String = "devil-brain",
    val timestampMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "todos")
data class TodoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val kind: String = "todo", // "reminder", "todo", "note", "alarm"
    val triggerAtMs: Long = 0L,
    val isDone: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "budget_entries")
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val amount: Double,
    val type: String = "expense", // "expense" or "income"
    val timestampMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "learned_items")
data class LearnedHabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val topic: String,
    val detail: String,
    val habitCount: Int = 1,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "action_logs")
data class ActionLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val actionTitle: String,
    val detail: String,
    val undoPayload: String = "",
    val undone: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis()
)

@Dao
interface MemoryDao {
    @Query("SELECT * FROM memories ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<MemoryEntity>>

    @Query("SELECT * FROM memories ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<MemoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: MemoryEntity): Long

    @Delete
    suspend fun delete(item: MemoryEntity)

    @Query("DELETE FROM memories WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM memories")
    suspend fun clearAll()
}

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat_messages ORDER BY timestampMs ASC")
    fun observeAll(): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE content LIKE '%' || :query || '%' ORDER BY timestampMs DESC")
    suspend fun search(query: String): List<ChatMessageEntity>

    @Query("SELECT * FROM chat_messages ORDER BY timestampMs DESC LIMIT :limit")
    suspend fun getRecent(limit: Int = 20): List<ChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(msg: ChatMessageEntity): Long

    @Query("DELETE FROM chat_messages WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM chat_messages")
    suspend fun clearAll()
}

@Dao
interface TodoDao {
    @Query("SELECT * FROM todos ORDER BY isDone ASC, createdAt DESC")
    fun observeAll(): Flow<List<TodoEntity>>

    @Query("SELECT * FROM todos ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<TodoEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: TodoEntity): Long

    @Query("UPDATE todos SET isDone = :done WHERE id = :id")
    suspend fun setDone(id: Long, done: Boolean)

    @Query("DELETE FROM todos WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM todos")
    suspend fun clearAll()
}

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budget_entries ORDER BY timestampMs DESC")
    fun observeAll(): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budget_entries ORDER BY timestampMs DESC")
    suspend fun getAllOnce(): List<BudgetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: BudgetEntity): Long

    @Query("DELETE FROM budget_entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM budget_entries")
    suspend fun clearAll()
}

@Dao
interface LearnedDao {
    @Query("SELECT * FROM learned_items ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<LearnedHabitEntity>>

    @Query("SELECT * FROM learned_items ORDER BY updatedAt DESC")
    suspend fun getAllOnce(): List<LearnedHabitEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: LearnedHabitEntity): Long

    @Query("DELETE FROM learned_items WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM learned_items")
    suspend fun clearAll()
}

@Dao
interface ActionLogDao {
    @Query("SELECT * FROM action_logs ORDER BY timestampMs DESC LIMIT 50")
    fun observeAll(): Flow<List<ActionLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: ActionLogEntity): Long

    @Query("UPDATE action_logs SET undone = 1 WHERE id = :id")
    suspend fun markUndone(id: Long)

    @Query("DELETE FROM action_logs")
    suspend fun clearAll()
}

@Database(
    entities = [
        MemoryEntity::class,
        ChatMessageEntity::class,
        TodoEntity::class,
        BudgetEntity::class,
        LearnedHabitEntity::class,
        ActionLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun memoryDao(): MemoryDao
    abstract fun chatDao(): ChatDao
    abstract fun todoDao(): TodoDao
    abstract fun budgetDao(): BudgetDao
    abstract fun learnedDao(): LearnedDao
    abstract fun actionLogDao(): ActionLogDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val inst = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "khata.db"
                ).fallbackToDestructiveMigration().build()
                INSTANCE = inst
                inst
            }
        }
    }
}
