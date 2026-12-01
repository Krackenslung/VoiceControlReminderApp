package com.avisame.ui

import app.cash.turbine.test
import com.avisame.data.repo.DraftHolder
import com.avisame.data.repo.ParseResult
import com.avisame.data.repo.ParseService
import com.avisame.data.repo.ParsedReminder
import com.avisame.data.repo.ReminderParser
import com.avisame.domain.InputMode
import com.avisame.domain.Severity
import com.avisame.ui.listening.ListeningViewModel
import com.avisame.voice.SpeechController
import com.avisame.voice.SpeechError
import com.avisame.voice.SpeechState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class FakeSpeech : SpeechController {
    override val state = MutableStateFlow(SpeechState())
    var started = 0
    override fun start() { started++; state.value = SpeechState(listening = true) }
    override fun stop() = Unit
    override fun cancel() { state.value = state.value.copy(listening = false) }
    override fun release() = Unit
}

class EchoParser : ReminderParser {
    val texts = mutableListOf<String>()
    override suspend fun parse(text: String): ParseResult {
        texts += text
        return ParseResult.Ok(ParsedReminder(text, 1L, Severity.MEDIA, "", emptyList()))
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class ListeningViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val speech = FakeSpeech()
    private val parser = EchoParser()
    private val drafts = DraftHolder()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun partialResultsShowAndFinalResultIsParsedAsVoice() = runTest(dispatcher) {
        val vm = ListeningViewModel(speech, ParseService(parser), drafts)
        vm.start()
        speech.state.value = SpeechState(listening = true, partial = "Recuérdame pagar", level = 0.5f)
        advanceUntilIdle()
        assertEquals("Recuérdame pagar", vm.state.value.transcript)
        vm.goToConfirm.test {
            speech.state.value = SpeechState(listening = false, partial = "Recuérdame pagar", final = "Recuérdame pagar la renta")
            awaitItem()
        }
        assertEquals(listOf("Recuérdame pagar la renta"), parser.texts)
        assertEquals(InputMode.VOZ, drafts.pending!!.inputMode)
    }

    @Test
    fun doneFallsBackToPartialWhenNoFinalArrives() = runTest(dispatcher) {
        val vm = ListeningViewModel(speech, ParseService(parser), drafts)
        vm.start()
        speech.state.value = SpeechState(listening = true, partial = "Llamar al dentista")
        advanceUntilIdle()
        vm.done()
        advanceUntilIdle()
        assertEquals(listOf("Llamar al dentista"), parser.texts)
    }

    @Test
    fun noSpeechShowsErrorAndDoesNotParse() = runTest(dispatcher) {
        val vm = ListeningViewModel(speech, ParseService(parser), drafts)
        vm.start()
        speech.state.value = SpeechState(listening = false, error = SpeechError.NO_MATCH)
        advanceUntilIdle()
        assertEquals(SpeechError.NO_MATCH.message, vm.state.value.error)
        assertTrue(parser.texts.isEmpty())
        assertNull(drafts.pending)
    }
}
