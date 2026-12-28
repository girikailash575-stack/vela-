package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface WakeWordDao {
    @Query("SELECT * FROM wake_words ORDER BY isDefault DESC, createdAt ASC")
    fun observeAll(): Flow<List<WakeWordEntity>>

    @Query("SELECT * FROM wake_words WHERE isEnabled = 1 ORDER BY isDefault DESC, createdAt ASC")
    suspend fun getEnabledOnce(): List<WakeWordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(wakeWord: WakeWordEntity): Long

    @Update
    suspend fun update(wakeWord: WakeWordEntity)

    @Query("UPDATE wake_words SET isEnabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    @Query("UPDATE wake_words SET matchCount = matchCount + 1 WHERE id = :id")
    suspend fun incrementMatchCount(id: Long)

    @Query("DELETE FROM wake_words WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface RoutineDao {
    @Query("SELECT * FROM routines ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<RoutineEntity>>

    @Query("SELECT * FROM routines WHERE isEnabled = 1 ORDER BY createdAt ASC")
    suspend fun getEnabledOnce(): List<RoutineEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(routine: RoutineEntity): Long

    @Update
    suspend fun update(routine: RoutineEntity)

    @Query("UPDATE routines SET isEnabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    @Query("UPDATE routines SET lastRunAt = :timestamp WHERE id = :id")
    suspend fun markRun(id: Long, timestamp: Long)

    @Query("DELETE FROM routines WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface CommandHistoryDao {
    @Query("SELECT * FROM command_history ORDER BY timestamp DESC LIMIT 200")
    fun observeRecent(): Flow<List<CommandHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: CommandHistoryEntity): Long

    @Query("DELETE FROM command_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM command_history")
    suspend fun clearAll()
}

@Dao
interface ContactAliasDao {
    @Query("SELECT * FROM contact_aliases ORDER BY alias ASC")
    fun observeAll(): Flow<List<ContactAliasEntity>>

    @Query("SELECT * FROM contact_aliases ORDER BY alias ASC")
    suspend fun getAllOnce(): List<ContactAliasEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(alias: ContactAliasEntity): Long

    @Update
    suspend fun update(alias: ContactAliasEntity)

    @Query("DELETE FROM contact_aliases WHERE id = :id")
    suspend fun deleteById(id: Long)
}
