package com.avisame.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.avisame.container
import com.avisame.ui.components.BottomNav
import com.avisame.ui.components.NavTab
import com.avisame.ui.confirm.ConfirmScreen
import com.avisame.ui.confirm.ConfirmViewModel
import com.avisame.ui.confirm.canSave
import com.avisame.ui.history.DetailScreen
import com.avisame.ui.history.DetailViewModel
import com.avisame.ui.history.HistoryScreen
import com.avisame.ui.history.HistoryViewModel
import com.avisame.ui.home.HomeScreen
import com.avisame.ui.home.HomeViewModel
import com.avisame.ui.levels.LevelEditScreen
import com.avisame.ui.levels.LevelEditViewModel
import com.avisame.ui.listening.ListeningScreen
import com.avisame.ui.listening.ListeningViewModel
import com.avisame.ui.onboarding.AppPermission
import com.avisame.ui.onboarding.OnboardingScreen
import com.avisame.ui.onboarding.Permissions
import com.avisame.ui.profile.ProfileScreen
import com.avisame.ui.profile.ProfileViewModel
import com.avisame.ui.profile.SystemStatus
import com.avisame.ui.theme.AvisameColors
import com.avisame.ui.theme.Dimens
import com.avisame.ui.whatsapp.ConnectWhatsappScreen
import com.avisame.ui.whatsapp.ConnectWhatsappViewModel
import com.avisame.ui.whatsapp.VerifyNumberScreen
import com.avisame.ui.whatsapp.VerifyNumberViewModel
import com.avisame.voice.AndroidSpeechController
import kotlinx.coroutines.launch

object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val LISTENING = "listening"
    const val CONFIRM = "confirm"
    const val HISTORY = "history"
    const val DETAIL = "detail/{id}"
    const val PROFILE = "profile"
    const val LEVEL = "level/{severity}"
    const val WHATSAPP = "whatsapp"
    const val VERIFY = "whatsapp/verify/{phone}"
    fun detail(id: String) = "detail/$id"
    fun level(s: String) = "level/$s"
    fun verify(phone: String) = "whatsapp/verify/${android.net.Uri.encode(phone)}"
}

@Composable
fun AvisameNav(startDestination: String, openReminderId: String? = null, overlay: @Composable () -> Unit = {}) {
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val show: (String) -> Unit = { msg -> scope.launch { snackbar.showSnackbar(msg) } }

    LaunchedEffect(openReminderId) {
        if (openReminderId != null && startDestination == Routes.HOME) nav.navigate(Routes.detail(openReminderId))
    }

    Box(Modifier.fillMaxSize().background(AvisameColors.Background)) {
        NavHost(nav, startDestination) {
            composable(Routes.ONBOARDING) { OnboardingRoute(nav) }
            composable(Routes.HOME) { Tab(nav, NavTab.INICIO) { m -> HomeRoute(nav, m) } }
            composable(Routes.HISTORY) { Tab(nav, NavTab.HISTORIAL) { m -> HistoryRoute(nav, m) } }
            composable(Routes.PROFILE) { Tab(nav, NavTab.PERFIL) { m -> ProfileRoute(nav, m, show) } }
            composable(Routes.LISTENING) { ListeningRoute(nav) }
            composable(Routes.CONFIRM) { ConfirmRoute(nav) }
            composable(Routes.DETAIL) { DetailRoute(nav, show) }
            composable(Routes.LEVEL) { LevelRoute(nav, show) }
            composable(Routes.WHATSAPP) { ConnectRoute(nav) }
            composable(Routes.VERIFY) { VerifyRoute(nav, show) }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = Dimens.BottomNav + 24.dp))
        overlay()
    }

    // Snackbar messages left by other screens on the home entry ("Recordatorio creado").
    LaunchedEffect(nav) {
        nav.currentBackStackEntryFlow.collect { entry ->
            entry.savedStateHandle.remove<String>("message")?.let(show)
        }
    }
}

@Composable
private fun Tab(nav: NavHostController, tab: NavTab, content: @Composable (Modifier) -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Box(Modifier.weight(1f)) { content(Modifier) }
        BottomNav(tab, onSelect = { t ->
            if (t == tab) return@BottomNav
            val route = when (t) { NavTab.INICIO -> Routes.HOME; NavTab.HISTORIAL -> Routes.HISTORY; NavTab.PERFIL -> Routes.PROFILE }
            nav.navigate(route) {
                popUpTo(Routes.HOME) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        })
    }
}

private fun NavHostController.backToHomeWith(message: String?) {
    val home = runCatching { getBackStackEntry(Routes.HOME) }.getOrNull()
    if (home != null) {
        if (message != null) home.savedStateHandle["message"] = message
        popBackStack(Routes.HOME, inclusive = false)
    } else {
        navigate(Routes.HOME) { popUpTo(0) }
    }
}

@Composable
private fun OnboardingRoute(nav: NavHostController) {
    val c = LocalContext.current.container
    val scope = rememberCoroutineScope()
    val s by c.settings.settings.collectAsStateWithLifecycle(null)
    val settings = s ?: return
    OnboardingScreen(settings.userName, settings.participantId) { name, participant ->
        scope.launch {
            c.settings.setUserName(name)
            c.settings.setParticipantId(participant)
            c.settings.setOnboardingDone(true)
            nav.navigate(Routes.HOME) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
        }
    }
}

@Composable
private fun HomeRoute(nav: NavHostController, modifier: Modifier) {
    val vm = appViewModel { c, _ -> HomeViewModel(c.settings, c.parseService, c.drafts) }
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(vm) { vm.goToConfirm.collect { nav.navigate(Routes.CONFIRM) } }
    HomeScreen(state, vm::onTextChange, vm::send, { nav.navigate(Routes.LISTENING) }, modifier)
}

@Composable
private fun ListeningRoute(nav: NavHostController) {
    val context = LocalContext.current
    val vm = appViewModel { c, _ -> ListeningViewModel(AndroidSpeechController(context.applicationContext), c.parseService, c.drafts) }
    val state by vm.state.collectAsStateWithLifecycle()
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (granted) vm.start() }
    LaunchedEffect(vm) {
        if (Permissions.granted(context, AppPermission.MICROPHONE)) vm.start()
        else permission.launch(android.Manifest.permission.RECORD_AUDIO)
    }
    LaunchedEffect(vm) {
        vm.goToConfirm.collect { nav.navigate(Routes.CONFIRM) { popUpTo(Routes.LISTENING) { inclusive = true } } }
    }
    ListeningScreen(
        state,
        onCancel = { vm.cancel(); nav.popBackStack() },
        onDone = vm::done,
        onRetry = vm::start,
        onRequestPermission = { permission.launch(android.Manifest.permission.RECORD_AUDIO) },
    )
}

@Composable
private fun ConfirmRoute(nav: NavHostController) {
    val vm = appViewModel { c, _ -> ConfirmViewModel(c.drafts, c.settings, c.reminders, c.logger) }
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(vm) { vm.saved.collect { nav.backToHomeWith("Recordatorio creado") } }
    ConfirmScreen(
        state = state,
        canSave = state.canSave(),
        onBack = { nav.popBackStack() },
        onPreRate = vm::preRate,
        onOpenSheet = vm::openSheet,
        onCloseSheet = vm::closeSheet,
        onApplySeverity = vm::applySeverity,
        onApplyEdit = vm::applyEdit,
        onTitle = vm::setTitle,
        onDueAt = vm::setDueAt,
        onManualSeverity = vm::setManualSeverity,
        onSave = vm::save,
    )
}

@Composable
private fun HistoryRoute(nav: NavHostController, modifier: Modifier) {
    val vm = appViewModel { c, _ -> HistoryViewModel(c.reminders) }
    val state by vm.state.collectAsStateWithLifecycle()
    HistoryScreen(state, vm::setQuery, vm::setFilter, { nav.navigate(Routes.detail(it)) }, modifier)
}

@Composable
private fun DetailRoute(nav: NavHostController, show: (String) -> Unit) {
    val vm = appViewModel { c, h -> DetailViewModel(h, c.reminders, c.settings, c.logger) }
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(vm) { vm.closed.collect { msg -> nav.popBackStack(); msg?.let(show) } }
    DetailScreen(state, { nav.popBackStack() }, vm::complete, vm::open, vm::close, vm::edit, vm::changeSeverity, vm::delete)
}

@Composable
private fun ProfileRoute(nav: NavHostController, modifier: Modifier, show: (String) -> Unit) {
    val context = LocalContext.current
    val vm = appViewModel { c, _ -> ProfileViewModel(c.settings, c.profileActions) }
    val s by vm.state.collectAsStateWithLifecycle()
    var tick by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) { tick++; onPauseOrDispose { } }
    val system = remember(tick) {
        SystemStatus(Permissions.granted(context, AppPermission.EXACT_ALARMS), Permissions.granted(context, AppPermission.CALENDAR))
    }
    var calendars by remember { mutableStateOf<List<Pair<Long, String>>?>(null) }
    val scope = rememberCoroutineScope()
    val calendarPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        tick++
        if (r.values.all { it }) scope.launch { calendars = vm.calendars() }
    }
    LaunchedEffect(vm) { vm.messages.collect(show) }
    LaunchedEffect(vm) { vm.share.collect { context.startActivity(Intent.createChooser(it, "Exportar datos").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }

    ProfileScreen(
        s = s, system = system,
        onName = vm::setName, onParticipant = vm::setParticipant,
        onWhatsapp = { nav.navigate(Routes.WHATSAPP) },
        onWhatsappDisconnect = vm::disconnectWhatsapp,
        onCalendar = {
            if (system.calendarPermission) scope.launch { calendars = vm.calendars() }
            else calendarPermission.launch(Permissions.runtimePermissions(AppPermission.CALENDAR)!!)
        },
        onExactAlarms = { runCatching { context.startActivity(Permissions.settingsIntent(context, AppPermission.EXACT_ALARMS)) } },
        onLevel = { nav.navigate(Routes.level(it.name)) },
        onQuietEnabled = vm::setQuietEnabled, onQuietStart = vm::setQuietStart, onQuietEnd = vm::setQuietEnd,
        onAskInsistence = vm::setAskInsistence, onBlind = vm::setBlindRating,
        onExport = vm::export, onClear = vm::clearEvaluation,
        modifier = modifier,
    )

    calendars?.let { list ->
        AlertDialog(
            onDismissRequest = { calendars = null },
            title = { Text("Elige el calendario") },
            text = {
                Column {
                    if (list.isEmpty()) Text("No encontré calendarios con permiso de escritura. Revisa que tu cuenta de Google esté en el teléfono.")
                    list.forEach { (id, name) ->
                        TextButton({ vm.setCalendar(id, name); calendars = null }) { Text(name) }
                    }
                }
            },
            confirmButton = { TextButton({ calendars = null }) { Text("Cerrar") } },
            containerColor = AvisameColors.Card,
        )
    }
}

@Composable
private fun LevelRoute(nav: NavHostController, show: (String) -> Unit) {
    val vm = appViewModel { c, h -> LevelEditViewModel(h, c.settings, c.logger) }
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(vm) { vm.done.collect { nav.popBackStack(); show("Nivel guardado") } }
    LevelEditScreen(
        state, { nav.popBackStack() }, vm::setNotifications, vm::addMinutes, vm::removeMinutes, vm::setAlarm, vm::setWhatsapp,
        vm::setWhatsappMessages, vm::setWhatsappInterval, vm::setCalendar, { nav.navigate(Routes.WHATSAPP) }, vm::reset, vm::save,
    )
}

@Composable
private fun ConnectRoute(nav: NavHostController) {
    val vm = appViewModel { c, _ -> ConnectWhatsappViewModel(c.whatsapp) }
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(vm) { vm.sent.collect { nav.navigate(Routes.verify(it)) } }
    ConnectWhatsappScreen(state, { nav.popBackStack() }, vm::setCountry, vm::setNumber, vm::setConsent, vm::send)
}

@Composable
private fun VerifyRoute(nav: NavHostController, show: (String) -> Unit) {
    val vm = appViewModel { c, h -> VerifyNumberViewModel(h, c.whatsapp, c.settings) }
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(vm) {
        vm.verified.collect {
            if (!nav.popBackStack(Routes.WHATSAPP, inclusive = true)) nav.popBackStack()
            show("WhatsApp conectado")
        }
    }
    VerifyNumberScreen(state, { nav.popBackStack() }, vm::setCode, vm::resend, vm::verify)
}
