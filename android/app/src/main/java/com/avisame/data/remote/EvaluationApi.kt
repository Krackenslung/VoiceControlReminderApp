package com.avisame.data.remote

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

@Serializable
data class EventDto(
    val localId: Long,
    val reminderId: String?,
    val type: String,
    val at: Long,
    val payload: JsonObject,
)

@Serializable
data class EventsRequest(val events: List<EventDto>)

interface EvaluationApi {
    @POST("/evaluation/events")
    suspend fun upload(
        @Header("X-App-Key") appKey: String,
        @Header("X-Device-Id") deviceId: String,
        @Body request: EventsRequest,
    ): Response<Unit>
}
