package com.avisame.data.repo

import com.avisame.data.db.EvaluationDao
import com.avisame.data.db.EvaluationEventEntity
import com.avisame.data.db.FeedbackEntity
import com.avisame.data.prefs.SettingsRepository
import com.avisame.domain.Insistence
import com.avisame.domain.Severity
import com.avisame.evaluation.EventLogger
import com.avisame.evaluation.EventType
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Evaluation events and feedback, stored in Room. Logging never throws. */
class EvaluationRepository(
    private val dao: EvaluationDao,
    private val settings: SettingsRepository,
    private val now: () -> Long = System::currentTimeMillis,
) : EventLogger {

    override suspend fun log(type: String, reminderId: String?, payload: Map<String, JsonElement>) {
        runCatching {
            dao.insert(
                EvaluationEventEntity(
                    participantId = settings.current().participantId,
                    reminderId = reminderId,
                    type = type,
                    at = now(),
                    payload = JsonObject(payload).toString(),
                ),
            )
        }
    }

    suspend fun saveFeedback(reminderId: String, insistence: Insistence, importance: Severity, helped: Boolean?) {
        dao.upsertFeedback(FeedbackEntity(reminderId, insistence.name, importance, helped, now()))
        log(
            EventType.FEEDBACK, reminderId,
            mapOf(
                "insistence" to JsonPrimitive(insistence.name),
                "userImportance" to JsonPrimitive(importance.name),
                "helped" to (helped?.let(::JsonPrimitive) ?: JsonNull),
            ),
        )
    }

    suspend fun events() = dao.all()
    suspend fun feedback() = dao.allFeedback()

    /** Deletes events and feedback, not reminders. */
    suspend fun clear() {
        dao.clear()
        dao.clearFeedback()
        settings.clearFeedbackPrompted()
    }
}
