package com.avisame.data.repo

import com.avisame.data.remote.PhoneRequest
import com.avisame.data.remote.RemindersRequest
import com.avisame.data.remote.VerifyRequest
import com.avisame.data.remote.WhatsappApi

class RetrofitWhatsappRepository(
    private val api: WhatsappApi,
    private val appKey: String,
    private val deviceId: () -> String
) : WhatsappRepository {

    override suspend fun startVerification(phone: String): WaResult {
        return try {
            val response = api.verifyStart(appKey, deviceId(), PhoneRequest(phone))
            if (response.isSuccessful) WaResult.Ok
            else WaResult.Error("API_ERROR")
        } catch (e: Exception) {
            WaResult.Error("NETWORK")
        }
    }

    override suspend fun checkCode(phone: String, code: String): WaResult {
        return try {
            val response = api.verifyCheck(appKey, deviceId(), VerifyRequest(phone, code))
            if (response.isSuccessful) WaResult.Ok
            else WaResult.Error("API_ERROR")
        } catch (e: Exception) {
            WaResult.Error("NETWORK")
        }
    }

    override suspend fun disconnect(): WaResult {
        return try {
            val response = api.disconnect(appKey, deviceId())
            if (response.isSuccessful) WaResult.Ok
            else WaResult.Error("API_ERROR")
        } catch (e: Exception) {
            WaResult.Error("NETWORK")
        }
    }
}

class RetrofitRemoteReminders(
    private val api: WhatsappApi,
    private val appKey: String,
    private val deviceId: () -> String
) : RemoteReminders {

    override suspend fun upsert(id: String, title: String, dueAt: Long, sends: List<Long>, isNew: Boolean): Boolean {
        return try {
            val req = RemindersRequest(id, title, dueAt, sends)
            val response = if (isNew) {
                api.createReminder(appKey, deviceId(), req)
            } else {
                api.updateReminder(appKey, deviceId(), id, req)
            }
            response.isSuccessful
        } catch (e: Exception) {
            false
        }
    }

    override suspend fun delete(id: String): Boolean {
        return try {
            api.deleteReminder(appKey, deviceId(), id).isSuccessful
        } catch (e: Exception) {
            false
        }
    }

    override suspend fun statuses(ids: List<String>): Map<String, String> {
        if (ids.isEmpty()) return emptyMap()
        return try {
            val response = api.getStatuses(appKey, deviceId(), ids.joinToString(","))
            if (response.isSuccessful) {
                response.body() ?: emptyMap()
            } else {
                emptyMap()
            }
        } catch (e: Exception) {
            emptyMap()
        }
    }
}
