package com.avisame.voice

import kotlinx.coroutines.flow.StateFlow

data class SpeechState(
    val listening: Boolean = false,
    val partial: String = "",
    /** Final transcription, set once when the recognizer finishes. */
    val final: String? = null,
    /** Normalized 0..1 loudness for the wave bars. */
    val level: Float = 0f,
    val error: SpeechError? = null,
)

enum class SpeechError(val message: String) {
    NO_MATCH("No te escuché bien. Intenta de nuevo o escríbelo."),
    NO_PERMISSION("Necesito permiso del micrófono para escucharte."),
    UNAVAILABLE("El reconocimiento de voz no está disponible en este teléfono."),
    NETWORK("Sin conexión para reconocer la voz. Intenta de nuevo o escríbelo."),
    OTHER("Algo falló al escuchar. Intenta de nuevo."),
}

/** Wraps Android's SpeechRecognizer (es-MX). One instance per listening session. */
interface SpeechController {
    val state: StateFlow<SpeechState>
    fun start()
    /** Stop listening and deliver the final result. */
    fun stop()
    fun cancel()
    fun release()
}
