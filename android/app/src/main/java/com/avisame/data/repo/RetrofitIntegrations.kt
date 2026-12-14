package com.avisame.data.repo

import com.avisame.data.remote.RemindersRequest
import com.avisame.data.remote.BackendApi

class RetrofitTelegramRepository(
    private val api: BackendApi,
    private val appKey: String,
    private val deviceId: () -> String
) : TelegramRepository {

    override suspend fun startLink(): LinkStart {
        return try {
            val response = api.linkStart(appKey, deviceId())
            val body = response.body()
            if (response.isSuccessful && body != null) LinkStart.Ready(body.url)
            else LinkStart.Error("API_ERROR")
        } catch (e: Exception) {
            LinkStart.Error("NETWORK")
        }
    }

    override suspend fun linkStatus(): LinkStatus? {
        return try {
            val response = api.linkStatus(appKey, deviceId())
            val body = response.body()
            if (response.isSuccessful && body != null) LinkStatus(body.linked, body.username) else null
        } catch (e: Exception) {
            null
        }
    }

    override suspend fun disconnect(): Boolean {
        return try {
            api.disconnect(appKey, deviceId()).isSuccessful
        } catch (e: Exception) {
            false
        }
    }
}
class RetrofitRemoteReminders(
    private val api: BackendApi,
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
