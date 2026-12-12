package com.avisame.ui

import com.avisame.TestClock
import com.avisame.data.repo.DraftHolder
import com.avisame.data.repo.InMemoryReminderRepository
import com.avisame.data.repo.ParseOutcome
import com.avisame.data.repo.ParseResult
import com.avisame.data.repo.ParsedReminder
import com.avisame.domain.InputMode
import com.avisame.domain.Severity
import com.avisame.evaluation.NoOpEventLogger
import com.avisame.testSettings
import com.avisame.ui.confirm.ConfirmViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ConfirmViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val t0 = 1_800_000_000_000L
    private val clock = TestClock(t0)

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private fun vm(dueAt: Long, repo: InMemoryReminderRepository): ConfirmViewModel {
        val drafts = DraftHolder()
        drafts.pending = ParseOutcome(
            text = "Recuérdame sacar la basura en un minuto",
            inputMode = InputMode.TEXTO,
            result = ParseResult.Ok(ParsedReminder("Sacar la basura", dueAt, Severity.MEDIA, "Tarea normal", emptyList())),
            latencyMs = 100,
        )
        return ConfirmViewModel(drafts, testSettings(TestScope(dispatcher)), repo, NoOpEventLogger(), clock::get)
    }

    @Test
    fun `a time that was valid when parsed still saves after it passes while confirming`() = runTest(dispatcher) {
        val repo = InMemoryReminderRepository(clock::get)
        val vm = vm(t0 + 60_000, repo)
        advanceUntilIdle()
        assertFalse(vm.state.value.pastDate)

        clock.now = t0 + 90_000 // the user took 90 s to tap Guardar
        vm.save()
        advanceUntilIdle()

        val saved = repo.observeReminders().first()
        assertEquals(1, saved.size)
        assertTrue("must fire right away, not in the past", saved.single().dueAt > clock.now)
        assertFalse(vm.state.value.pastDate)
    }

    @Test
    fun `a past time chosen by the user is still rejected`() = runTest(dispatcher) {
        val repo = InMemoryReminderRepository(clock::get)
        val vm = vm(t0 + 60_000, repo)
        advanceUntilIdle()

        vm.setDueAt(t0 - 1_000)
        vm.save()
        advanceUntilIdle()

        assertTrue(vm.state.value.pastDate)
        assertEquals(0, repo.observeReminders().first().size)
    }
}
