package com.avisame

import android.app.Application
import android.content.Context
import com.avisame.data.prefs.SettingsRepository
import com.avisame.data.repo.DraftHolder
import com.avisame.data.repo.FakeReminderParser
import com.avisame.data.repo.FakeWhatsappRepository
import com.avisame.data.repo.InMemoryReminderRepository
import com.avisame.data.repo.ParseService
import com.avisame.data.repo.ReminderParser
import com.avisame.data.repo.ReminderRepository
import com.avisame.data.repo.WhatsappRepository
import com.avisame.evaluation.EventLogger
import com.avisame.evaluation.NoOpEventLogger
import com.avisame.ui.profile.ProfileActions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Manual dependency injection. */
class AppContainer(val context: Context) {
    val appScope = CoroutineScope(SupervisorJob())
    val settings = SettingsRepository(context)
    val logger: EventLogger = NoOpEventLogger()
    val reminders: ReminderRepository = InMemoryReminderRepository(
        levels = { s -> settings.settings.map { it.level(s) }.first() },
        seed = true,
    )
    val parser: ReminderParser = FakeReminderParser()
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
