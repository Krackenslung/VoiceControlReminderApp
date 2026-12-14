package com.avisame.data.remote

import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

@Serializable data class RemindersRequest(val id: String, val title: String, val dueAt: Long, val sends: List<Long>)

/** Answer of POST /telegram/link/start: [url] opens the bot with a one-time code (t.me/<bot>?start=<code>). */
@Serializable data class TelegramLinkResponse(val code: String, val botUsername: String, val url: String, val expiresAt: Long)

/** Answer of GET /telegram/link/status. */
@Serializable data class TelegramStatusResponse(val linked: Boolean, val username: String? = null)

/** Backend endpoints for Telegram linking and the reminders it sends. (Was WhatsappApi.) */
interface BackendApi {
    @POST("/telegram/link/start")
    suspend fun linkStart(
        @Header("X-App-Key") appKey: String,
        @Header("X-Device-Id") deviceId: String
    ): Response<TelegramLinkResponse>

    @GET("/telegram/link/status")
    suspend fun linkStatus(
        @Header("X-App-Key") appKey: String,
        @Header("X-Device-Id") deviceId: String
    ): Response<TelegramStatusResponse>

    @DELETE("/telegram")
    suspend fun disconnect(
        @Header("X-App-Key") appKey: String,
        @Header("X-Device-Id") deviceId: String
    ): Response<Unit>

    @POST("/reminders")
    suspend fun createReminder(
        @Header("X-App-Key") appKey: String,
        @Header("X-Device-Id") deviceId: String,
        @Body req: RemindersRequest
    ): Response<Unit>

    @PUT("/reminders/{id}")
    suspend fun updateReminder(
        @Header("X-App-Key") appKey: String,
        @Header("X-Device-Id") deviceId: String,
        @Path("id") id: String,
        @Body req: RemindersRequest
    ): Response<Unit>

    @DELETE("/reminders/{id}")
    suspend fun deleteReminder(
        @Header("X-App-Key") appKey: String,
        @Header("X-Device-Id") deviceId: String,
        @Path("id") id: String
    ): Response<Unit>

    @GET("/reminders/status")
    suspend fun getStatuses(
        @Header("X-App-Key") appKey: String,
        @Header("X-Device-Id") deviceId: String,
        @Query("ids") ids: String
    ): Response<Map<String, String>>
}
