package com.avisame.data.repo

import com.avisame.data.remote.AvisameApi
import com.avisame.data.remote.ParseRequest
import com.avisame.domain.Severity
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class RetrofitReminderParser(
    private val api: AvisameApi,
    private val appKey: String,
    private val deviceId: () -> String,
    private val clock: () -> Instant = { Instant.now() },
    private val zoneId: () -> ZoneId = { ZoneId.systemDefault() }
) : ReminderParser {

    override suspend fun parse(text: String): ParseResult {
        return try {
            val nowStr = DateTimeFormatter.ISO_INSTANT.format(clock())
            val request = ParseRequest(
                text = text,
                now = nowStr,
                timezone = zoneId().id
            )
            val response = api.parse(appKey, deviceId(), request)

            if (response.isSuccessful) {
                val body = response.body() ?: return ParseResult.Error("API_ERROR")
                ParseResult.Ok(
                    ParsedReminder(
                        title = body.title,
                        dueAt = body.dueAt?.let { Instant.parse(it).toEpochMilli() },
                        severity = body.severity,
                        explanation = body.explanation,
                        missing = body.missing
                    )
                )
            } else {
                val errorBody = response.errorBody()?.string()
                val code = try {
                    if (errorBody != null) {
                        Json.parseToJsonElement(errorBody).jsonObject["error"]?.jsonPrimitive?.content ?: "HTTP_${response.code()}"
                    } else {
                        "HTTP_${response.code()}"
                    }
                } catch (e: Exception) {
                    "HTTP_${response.code()}"
                }
                ParseResult.Error(code)
            }
        } catch (e: SocketTimeoutException) {
            ParseResult.Error("TIMEOUT")
        } catch (e: IOException) {
            ParseResult.Error("NETWORK")
        } catch (e: HttpException) {
            ParseResult.Error("HTTP_${e.code()}")
        }
    }
}
