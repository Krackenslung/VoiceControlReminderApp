package com.avisame

import android.app.Application
import android.content.Context
import com.avisame.BuildConfig
import com.avisame.data.db.AppDatabase
import com.avisame.data.prefs.SettingsRepository
import com.avisame.data.remote.AvisameApi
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
import com.avisame.data.repo.RetrofitReminderParser
import com.avisame.data.repo.RoomReminderRepository
import com.avisame.data.repo.WhatsappRepository
import com.avisame.ui.profile.ProfileActions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.UUID

/** Manual dependency injection. */
class AppContainer(val context: Context) {
    val appScope = CoroutineScope(SupervisorJob())
    val db = AppDatabase.build(context)
    val settings = SettingsRepository(context)
    val evaluation = EvaluationRepository(db.evaluation(), settings)
    val logger = evaluation

    val scheduler: AlertScheduler = NoOpAlertScheduler()
    val calendar: CalendarWriter = NoOpCalendarWriter()
    val remote: RemoteReminders = NoOpRemoteReminders()

    val reminders = RoomReminderRepository(db.reminders(), db.alerts(), settings, scheduler, calendar, remote, logger)

    private val json = Json { ignoreUnknownKeys = true }
    private val okHttpClient = OkHttpClient.Builder()
        .addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BODY })
        .build()

    private val retrofit = Retrofit.Builder()
        .baseUrl(BuildConfig.API_BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    private val api = retrofit.create(AvisameApi::class.java)

    private fun getDeviceId(): String {
        val prefs = context.getSharedPreferences("device_id_prefs", Context.MODE_PRIVATE)
        return prefs.getString("device_id", null) ?: UUID.randomUUID().toString().also {
            prefs.edit().putString("device_id", it).apply()
        }
    }

    val parser: ReminderParser = RetrofitReminderParser(api, BuildConfig.APP_API_KEY, ::getDeviceId)
    val parseService = ParseService(parser)
    val drafts = DraftHolder()
    val whatsapp: WhatsappRepository = FakeWhatsappRepository()
    val profileActions = object : ProfileActions {}
}

class AvisameApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

val Context.container: AppContainer get() = (applicationContext as AvisameApp).container
