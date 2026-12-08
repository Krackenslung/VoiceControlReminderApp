package com.avisame.data.remote

import com.avisame.domain.Severity
import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

@Serializable
data class ParseRequest(
    val text: String,
    val now: String,
    val timezone: String
)

@Serializable
data class ParseResponse(
    val title: String,
    val dueAt: String?,
    val severity: Severity,
    val explanation: String,
    val missing: List<String>
)

interface AvisameApi {
    @POST("/parse")
    suspend fun parse(
        @Header("X-App-Key") appKey: String,
        @Header("X-Device-Id") deviceId: String,
        @Body request: ParseRequest
    ): Response<ParseResponse>
}
