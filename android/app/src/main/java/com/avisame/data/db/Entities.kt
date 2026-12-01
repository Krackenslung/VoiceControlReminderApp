package com.avisame.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.avisame.domain.InputMode
import com.avisame.domain.ReminderStatus
import com.avisame.domain.Severity

@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey val id: String,
    val title: String,
    val originalText: String,
    val dueAt: Long,
    val severity: Severity,
    val aiSeverity: Severity,
    val aiExplanation: String,
    val inputMode: InputMode,
    val status: ReminderStatus,
    val calendarEventId: Long?,
    val whatsappSynced: Boolean,
    val createdAt: Long,
    val completedAt: Long?,
    val levelConfigSnapshot: String,
)

@Entity(tableName = "alerts", indices = [Index("reminderId"), Index("state")])
data class AlertEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val reminderId: String,
    /** NOTIFICATION | ALARM | WHATSAPP | CALENDAR */
    val type: String,
    val scheduledAt: Long,
    val firedAt: Long?,
    /** PROGRAMADO | DISPARADO | CANCELADO */
    val state: String,
)

@Entity(tableName = "evaluation_events", indices = [Index("reminderId"), Index("type")])
data class EvaluationEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val participantId: String,
    val reminderId: String?,
    val type: String,
    val at: Long,
    val payload: String,
)

@Entity(tableName = "feedback")
data class FeedbackEntity(
    @PrimaryKey val reminderId: String,
    /** MUY_POCOS | ADECUADOS | DEMASIADOS */
    val insistence: String,
    val userImportance: Severity,
    val helped: Boolean?,
    val answeredAt: Long,
)
