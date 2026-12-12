package com.avisame.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders WHERE status != 'ELIMINADO' ORDER BY dueAt DESC")
    fun observeAll(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE id = :id")
    fun observe(id: String): Flow<ReminderEntity?>

    @Query("SELECT * FROM reminders WHERE id = :id")
    suspend fun get(id: String): ReminderEntity?

    @Query("SELECT * FROM reminders ORDER BY createdAt")
    suspend fun all(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE status = 'PENDIENTE' AND dueAt < :before")
    suspend fun pendingDueBefore(before: Long): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE status = 'PENDIENTE'")
    suspend fun pending(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE status = 'PENDIENTE' AND whatsappSynced = 0")
    suspend fun unsynced(): List<ReminderEntity>

    /** Finished reminders (completed or expired) not yet asked about, newest first. */
    @Query(
        """SELECT * FROM reminders WHERE status IN ('COMPLETADO','VENCIDO')
           AND id NOT IN (SELECT reminderId FROM feedback) ORDER BY COALESCE(completedAt, dueAt) DESC""",
    )
    suspend fun finishedWithoutFeedback(): List<ReminderEntity>

    @Insert
    suspend fun insert(r: ReminderEntity)

    @Update
    suspend fun update(r: ReminderEntity)
}

@Dao
interface AlertDao {
    @Query("SELECT * FROM alerts WHERE reminderId = :reminderId ORDER BY scheduledAt")
    fun observeFor(reminderId: String): Flow<List<AlertEntity>>

    @Query("SELECT * FROM alerts WHERE reminderId = :reminderId ORDER BY scheduledAt")
    suspend fun forReminder(reminderId: String): List<AlertEntity>

    @Query("SELECT * FROM alerts WHERE id = :id")
    suspend fun get(id: Long): AlertEntity?

    @Query("SELECT * FROM alerts WHERE state = 'PROGRAMADO' AND type IN ('NOTIFICATION','ALARM')")
    suspend fun scheduledLocal(): List<AlertEntity>

    @Query("SELECT * FROM alerts")
    suspend fun all(): List<AlertEntity>

    @Insert
    suspend fun insert(a: AlertEntity): Long

    @Update
    suspend fun update(a: AlertEntity)

    @Query("DELETE FROM alerts WHERE reminderId = :reminderId AND state = 'PROGRAMADO'")
    suspend fun deleteScheduled(reminderId: String)
}

@Dao
interface EvaluationDao {
    @Insert
    suspend fun insert(e: EvaluationEventEntity)

    @Query("SELECT * FROM evaluation_events ORDER BY at, id")
    suspend fun all(): List<EvaluationEventEntity>

    @Query("SELECT * FROM evaluation_events WHERE id > :after ORDER BY id LIMIT :limit")
    suspend fun after(after: Long, limit: Int): List<EvaluationEventEntity>

    @Query("SELECT COUNT(*) FROM evaluation_events")
    fun count(): Flow<Int>

    @Query("DELETE FROM evaluation_events")
    suspend fun clear()

    @Upsert
    suspend fun upsertFeedback(f: FeedbackEntity)

    @Query("SELECT * FROM feedback")
    suspend fun allFeedback(): List<FeedbackEntity>

    @Query("DELETE FROM feedback")
    suspend fun clearFeedback()
}
