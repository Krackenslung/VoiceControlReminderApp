package com.avisame.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.avisame.domain.LevelConfig
import com.avisame.domain.QuietHours
import com.avisame.domain.Severity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import java.util.UUID

data class Settings(
    val deviceId: String = "",
    val userName: String = "",
    val participantId: String = "",
    val onboardingDone: Boolean = false,
    val levels: Map<Severity, LevelConfig> = LevelConfig.defaults(),
    val whatsappPhone: String? = null,
    val whatsappConnected: Boolean = false,
    val quietHours: QuietHours = QuietHours(enabled = false),
    val askInsistence: Boolean = true,
    val blindRating: Boolean = false,
    val calendarId: Long? = null,
    val calendarName: String? = null,
    val feedbackPrompted: Set<String> = emptySet(),
) {
    fun level(s: Severity): LevelConfig = levels[s] ?: LevelConfig.default(s)
}

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** Settings in DataStore. Level configs are stored as JSON, one key per level. */
class SettingsRepository(private val store: DataStore<Preferences>) {

    constructor(context: Context) : this(context.dataStore)

    private object K {
        val deviceId = stringPreferencesKey("device_id")
        val userName = stringPreferencesKey("user_name")
        val participantId = stringPreferencesKey("participant_id")
        val onboardingDone = booleanPreferencesKey("onboarding_done")
        fun level(s: Severity) = stringPreferencesKey("level_${s.name}")
        val waPhone = stringPreferencesKey("whatsapp_phone")
        val waConnected = booleanPreferencesKey("whatsapp_connected")
        val quietEnabled = booleanPreferencesKey("quiet_enabled")
        val quietStart = intPreferencesKey("quiet_start")
        val quietEnd = intPreferencesKey("quiet_end")
        val askInsistence = booleanPreferencesKey("ask_insistence")
        val blindRating = booleanPreferencesKey("blind_rating")
        val calendarId = longPreferencesKey("calendar_id")
        val calendarName = stringPreferencesKey("calendar_name")
        val feedbackPrompted = stringSetPreferencesKey("feedback_prompted")
    }

    private val json = Json { ignoreUnknownKeys = true }

    val settings: Flow<Settings> = store.data.map { p ->
        Settings(
            deviceId = p[K.deviceId] ?: "",
            userName = p[K.userName] ?: "",
            participantId = p[K.participantId] ?: "",
            onboardingDone = p[K.onboardingDone] ?: false,
            levels = Severity.entries.associateWith { s ->
                p[K.level(s)]?.let { runCatching { json.decodeFromString<LevelConfig>(it) }.getOrNull() } ?: LevelConfig.default(s)
            },
            whatsappPhone = p[K.waPhone],
            whatsappConnected = p[K.waConnected] ?: false,
            quietHours = QuietHours(
                enabled = p[K.quietEnabled] ?: false,
                startMinutes = p[K.quietStart] ?: (22 * 60),
                endMinutes = p[K.quietEnd] ?: (7 * 60),
            ),
            askInsistence = p[K.askInsistence] ?: true,
            blindRating = p[K.blindRating] ?: false,
            calendarId = p[K.calendarId],
            calendarName = p[K.calendarName],
            feedbackPrompted = p[K.feedbackPrompted] ?: emptySet(),
        )
    }

    suspend fun current(): Settings = settings.first()

    /** Generates the device UUID on first launch. */
    suspend fun ensureDeviceId(): String {
        current().deviceId.takeIf { it.isNotEmpty() }?.let { return it }
        val id = UUID.randomUUID().toString()
        store.edit { if (it[K.deviceId].isNullOrEmpty()) it[K.deviceId] = id }
        return current().deviceId
    }

    suspend fun setUserName(v: String) = store.edit { it[K.userName] = v.trim() }
    suspend fun setParticipantId(v: String) = store.edit { it[K.participantId] = v.trim() }
    suspend fun setOnboardingDone(v: Boolean) = store.edit { it[K.onboardingDone] = v }
    suspend fun setLevel(s: Severity, c: LevelConfig) = store.edit { it[K.level(s)] = json.encodeToString(LevelConfig.serializer(), c) }
    suspend fun resetLevel(s: Severity) = store.edit { it.remove(K.level(s)) }
    suspend fun setWhatsapp(phone: String?, connected: Boolean) = store.edit {
        if (phone == null) it.remove(K.waPhone) else it[K.waPhone] = phone
        it[K.waConnected] = connected
    }
    suspend fun setQuietHours(q: QuietHours) = store.edit {
        it[K.quietEnabled] = q.enabled; it[K.quietStart] = q.startMinutes; it[K.quietEnd] = q.endMinutes
    }
    suspend fun setAskInsistence(v: Boolean) = store.edit { it[K.askInsistence] = v }
    suspend fun setBlindRating(v: Boolean) = store.edit { it[K.blindRating] = v }
    suspend fun setCalendar(id: Long?, name: String?) = store.edit {
        if (id == null) it.remove(K.calendarId) else it[K.calendarId] = id
        if (name == null) it.remove(K.calendarName) else it[K.calendarName] = name
    }
    suspend fun markFeedbackPrompted(reminderId: String) = store.edit {
        it[K.feedbackPrompted] = (it[K.feedbackPrompted] ?: emptySet()) + reminderId
    }
    suspend fun clearFeedbackPrompted() = store.edit { it.remove(K.feedbackPrompted) }
}
