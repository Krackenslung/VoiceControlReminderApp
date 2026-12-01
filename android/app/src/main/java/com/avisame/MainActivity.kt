package com.avisame

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.avisame.ui.AvisameNav
import com.avisame.ui.Routes
import com.avisame.ui.onboarding.Permissions
import com.avisame.ui.theme.AvisameTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var start by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val c = container
        lifecycleScope.launch {
            c.settings.ensureDeviceId()
            val s = c.settings.current()
            start = if (!s.onboardingDone || Permissions.missingCritical(this@MainActivity)) Routes.ONBOARDING else Routes.HOME
        }
        val openId = intent?.getStringExtra(EXTRA_REMINDER_ID)
        setContent {
            AvisameTheme {
                start?.let { AvisameNav(it, openId) }
            }
        }
    }

    companion object {
        const val EXTRA_REMINDER_ID = "reminder_id"
    }
}
