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

@Serializable data class PhoneRequest(val phone: String)
@Serializable data class VerifyRequest(val phone: String, val code: String)
@Serializable data class RemindersRequest(val id: String, val title: String, val dueAt: Long, val sends: List<Long>)

interface WhatsappApi {
    @POST("/whatsapp/verify/start")
    suspend fun verifyStart(
        @Header("X-App-Key") appKey: String,
        @Header("X-Device-Id") deviceId: String,
        @Body req: PhoneRequest
    ): Response<Unit>

    @POST("/whatsapp/verify/check")
    suspend fun verifyCheck(
        @Header("X-App-Key") appKey: String,
        @Header("X-Device-Id") deviceId: String,
        @Body req: VerifyRequest
    ): Response<Unit>

    @DELETE("/whatsapp")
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
