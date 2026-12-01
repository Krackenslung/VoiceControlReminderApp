package com.avisame.evaluation

import kotlinx.serialization.json.JsonElement

/** Evaluation event types (CLAUDE.md › Evaluación › Eventos). */
object EventType {
    const val REMINDER_CREATED = "reminder_created"
    const val LEVEL_CHANGED = "level_changed"
    const val USER_PRE_RATING = "user_pre_rating"
    const val ALERT_FIRED = "alert_fired"
    const val ALERT_ACTION = "alert_action"
    const val REMINDER_COMPLETED = "reminder_completed"
    const val REMINDER_EXPIRED = "reminder_expired"
    const val FEEDBACK = "feedback"
    const val AI_ERROR = "ai_error"
    const val LEVEL_CONFIG_CHANGED = "level_config_changed"
    const val MISSING_FIELDS = "missing_fields"
}

/** Writes evaluation events. Always on, tagged with the participant code (empty if none). */
interface EventLogger {
    suspend fun log(type: String, reminderId: String?, payload: Map<String, JsonElement>)
}

class NoOpEventLogger : EventLogger {
    override suspend fun log(type: String, reminderId: String?, payload: Map<String, JsonElement>) = Unit
}
