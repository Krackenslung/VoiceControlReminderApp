package com.avisame

import android.app.Application
import android.content.Context
import com.avisame.data.db.AppDatabase
import com.avisame.data.prefs.SettingsRepository
import com.avisame.data.repo.AlertScheduler
import com.avisame.data.repo.CalendarWriter
import com.avisame.data.repo.DraftHolder
import com.avisame.data.repo.EvaluationRepository
import com.avisame.data.repo.FakeReminderParser
import com.avisame.data.repo.FakeWhatsappRepository
import com.avisame.data.repo.NoOpAlertScheduler
import com.avisame.data.repo.NoOpCalendarWriter
import com.avisame.data.repo.NoOpRemoteReminders
import com.avisame.data.repo.ParseService
import com.avisame.data.repo.ReminderParser
import com.avisame.data.repo.RemoteReminders
import com.avisame.data.repo.RoomReminderRepository
import com.avisame.data.repo.WhatsappRepository
import com.avisame.ui.profile.ProfileActions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob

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

    val parser: ReminderParser = FakeReminderParser()
    val parseService = ParseService(parser)
    val drafts = DraftHolder()
    val whatsapp: WhatsappRepository = FakeWhatsappRepository()
    val profileActions = object : ProfileActions {
        override suspend fun clearEvaluation() = evaluation.clear()
    }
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
