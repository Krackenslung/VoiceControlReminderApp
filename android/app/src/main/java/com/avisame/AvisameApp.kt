package com.avisame

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import com.avisame.BuildConfig
import com.avisame.calendar.CalendarWriterImpl
import com.avisame.data.db.AppDatabase
import com.avisame.data.prefs.SettingsRepository
import com.avisame.data.remote.AvisameApi
import com.avisame.data.remote.EvaluationApi
import com.avisame.evaluation.EvaluationUploader
import com.avisame.evaluation.PrefsUploadCursor
import com.avisame.evaluation.RetrofitEvaluationRemote
import com.avisame.evaluation.UploadingEventLogger
import kotlinx.coroutines.launch
import com.avisame.data.repo.AlertScheduler
import com.avisame.data.repo.CalendarWriter
import com.avisame.data.repo.DraftHolder
import com.avisame.data.repo.EvaluationRepository
import com.avisame.data.repo.FakeWhatsappRepository
import com.avisame.data.repo.NoOpAlertScheduler
import com.avisame.data.repo.NoOpCalendarWriter
import com.avisame.data.repo.NoOpRemoteReminders
import com.avisame.data.repo.ParseService
import com.avisame.data.repo.ReminderParser
import com.avisame.data.repo.RemoteReminders
import com.avisame.data.repo.RetrofitRemoteReminders
import com.avisame.data.repo.RetrofitReminderParser
import com.avisame.data.repo.RetrofitWhatsappRepository
import com.avisame.data.repo.RoomReminderRepository
import com.avisame.data.repo.WhatsappRepository
import com.avisame.scheduling.AlertSchedulerImpl
import com.avisame.ui.profile.ProfileActions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.UUID
import java.util.concurrent.TimeUnit

/** Manual dependency injection. */
class AppContainer(val context: Context) {
    val appScope = CoroutineScope(SupervisorJob())
    val db = AppDatabase.build(context)
    val settings = SettingsRepository(context)
    val evaluation = EvaluationRepository(db.evaluation(), settings)
    private val json = Json { ignoreUnknownKeys = true }
    private val okHttpClient = OkHttpClient.Builder()
        .addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BODY })
        // Longer than the backend's wait for Gemini (45 s), so the app sees the backend's answer
        // (e.g. 504) instead of giving up first and logging a false NETWORK error.
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val retrofit = Retrofit.Builder()
        .baseUrl(BuildConfig.API_BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    private val api = retrofit.create(AvisameApi::class.java)
    private val waApi = retrofit.create(com.avisame.data.remote.WhatsappApi::class.java)

    private fun getDeviceId(): String {
        val prefs = context.getSharedPreferences("device_id_prefs", Context.MODE_PRIVATE)
        return prefs.getString("device_id", null) ?: UUID.randomUUID().toString().also {
            prefs.edit().putString("device_id", it).apply()
        }
    }

    val evaluationUploader = EvaluationUploader(
        db.evaluation(),
        RetrofitEvaluationRemote(retrofit.create(EvaluationApi::class.java), BuildConfig.APP_API_KEY, ::getDeviceId),
        PrefsUploadCursor(context),
    )
    /** Every event is saved in Room and then sent to the web app (PostgreSQL). */
    val logger = UploadingEventLogger(evaluation, evaluationUploader, appScope)

    init {
        appScope.launch { evaluationUploader.sync() } // sends what was left pending (no network before)
    }

    val scheduler: AlertScheduler = AlertSchedulerImpl(context)
    val calendar: CalendarWriter = CalendarWriterImpl(context) { settings.current().calendarId }
    val remote: RemoteReminders = RetrofitRemoteReminders(waApi, BuildConfig.APP_API_KEY, ::getDeviceId)

    val reminders = RoomReminderRepository(db.reminders(), db.alerts(), settings, scheduler, calendar, remote, logger)

    val parser: ReminderParser = RetrofitReminderParser(api, BuildConfig.APP_API_KEY, ::getDeviceId)
    val parseService = ParseService(parser)
    val drafts = DraftHolder()
    val whatsapp: WhatsappRepository = RetrofitWhatsappRepository(waApi, BuildConfig.APP_API_KEY, ::getDeviceId)
    val profileActions = object : ProfileActions {
        override suspend fun calendars(): List<Pair<Long, String>> =
            withContext(Dispatchers.IO) { calendar.writableCalendars().map { it.id to it.label } }

        // Tell the backend too: otherwise it keeps sending WhatsApp messages to a number the user disconnected.
        override suspend fun disconnectWhatsapp() {
            whatsapp.disconnect()
        }
    }
}

class AvisameApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
        container = AppContainer(this)
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)

            val baja = NotificationChannel("baja", "Importancia Baja", NotificationManager.IMPORTANCE_DEFAULT)
            baja.description = "Recordatorios de importancia baja"
            
            val media = NotificationChannel("media", "Importancia Media", NotificationManager.IMPORTANCE_DEFAULT)
            media.description = "Recordatorios de importancia media"

            val alta = NotificationChannel("alta", "Importancia Alta", NotificationManager.IMPORTANCE_HIGH)
            alta.description = "Recordatorios de importancia alta"

            val critica = NotificationChannel("critica_alarma", "Importancia Crítica (Alarma)", NotificationManager.IMPORTANCE_HIGH)
            critica.description = "Recordatorios críticos con sonido de alarma"
            val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            val audioAttr = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            critica.setSound(alarmSound, audioAttr)

            nm.createNotificationChannels(listOf(baja, media, alta, critica))
        }
    }
}

val Context.container: AppContainer get() = (applicationContext as AvisameApp).container
