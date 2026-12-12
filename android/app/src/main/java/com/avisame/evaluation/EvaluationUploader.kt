package com.avisame.evaluation

import android.content.Context
import com.avisame.data.db.EvaluationDao
import com.avisame.data.db.EvaluationEventEntity
import com.avisame.data.remote.EvaluationApi
import com.avisame.data.remote.EventDto
import com.avisame.data.remote.EventsRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

sealed interface SendResult {
    /** The server stored the events. */
    data object Ok : SendResult
    /** Network or server problem: try again later. */
    data object Retry : SendResult
    /** The server refuses these events for good (bad data). */
    data object Rejected : SendResult
}

interface EvaluationRemote {
    suspend fun send(events: List<EvaluationEventEntity>): SendResult
}

/** Remembers the id of the last event the server has. */
interface UploadCursor {
    fun get(): Long
    fun set(value: Long)
}

class PrefsUploadCursor(context: Context) : UploadCursor {
    private val prefs = context.getSharedPreferences("evaluation_upload", Context.MODE_PRIVATE)
    override fun get() = prefs.getLong("last_uploaded_id", 0L)
    override fun set(value: Long) = prefs.edit().putLong("last_uploaded_id", value).apply()
}

class RetrofitEvaluationRemote(
    private val api: EvaluationApi,
    private val appKey: String,
    private val deviceId: () -> String,
) : EvaluationRemote {
    override suspend fun send(events: List<EvaluationEventEntity>): SendResult = try {
        val dtos = events.map {
            val payload = runCatching { Json.parseToJsonElement(it.payload).jsonObject }.getOrDefault(JsonObject(emptyMap()))
            EventDto(it.id, it.reminderId, it.type, it.at, payload)
        }
        val res = api.upload(appKey, deviceId(), EventsRequest(dtos))
        when {
            res.isSuccessful -> SendResult.Ok
            res.code() == 400 || res.code() == 422 -> SendResult.Rejected
            else -> SendResult.Retry // 401, 503 (server without database), 5xx
        }
    } catch (e: Exception) {
        SendResult.Retry
    }
}

/**
 * Uploads the evaluation events saved in Room to the backend, oldest first.
 * Never throws. If something fails it stops and the next call continues from the same event.
 */
class EvaluationUploader(
    private val dao: EvaluationDao,
    private val remote: EvaluationRemote,
    private val cursor: UploadCursor,
    private val batchSize: Int = 200,
) {
    private val mutex = Mutex()

    suspend fun sync() = mutex.withLock {
        runCatching {
            while (true) {
                val batch = dao.after(cursor.get(), batchSize)
                if (batch.isEmpty()) return@runCatching
                when (remote.send(batch)) {
                    SendResult.Ok -> cursor.set(batch.last().id)
                    SendResult.Retry -> return@runCatching
                    // One bad event must not block the rest: find it by sending one at a time.
                    SendResult.Rejected -> for (e in batch) {
                        when (remote.send(listOf(e))) {
                            SendResult.Retry -> return@runCatching
                            else -> cursor.set(e.id) // Ok, or skipped for good
                        }
                    }
                }
            }
        }
        Unit
    }
}

/** Logs to Room and then tries to upload without blocking the caller. */
class UploadingEventLogger(
    private val inner: EventLogger,
    private val uploader: EvaluationUploader,
    private val scope: CoroutineScope,
) : EventLogger {
    override suspend fun log(type: String, reminderId: String?, payload: Map<String, JsonElement>) {
        inner.log(type, reminderId, payload)
        scope.launch { uploader.sync() }
    }
}
