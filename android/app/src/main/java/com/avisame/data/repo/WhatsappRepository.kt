package com.avisame.data.repo

import kotlinx.coroutines.delay

sealed interface WaResult {
    data object Ok : WaResult
    data class Error(val message: String) : WaResult
}

/** Number verification through the backend. */
interface WhatsappRepository {
    suspend fun startVerification(phone: String): WaResult
    suspend fun checkCode(phone: String, code: String): WaResult
    suspend fun disconnect(): WaResult
}

/** Offline fake: the code is always 123456 (same as the backend mock). */
class FakeWhatsappRepository : WhatsappRepository {
    override suspend fun startVerification(phone: String): WaResult { delay(400); return WaResult.Ok }
    override suspend fun checkCode(phone: String, code: String): WaResult {
        delay(400)
        return if (code == "123456") WaResult.Ok else WaResult.Error("El código no es correcto")
    }
    override suspend fun disconnect(): WaResult = WaResult.Ok
}

/** "+52 664 123 4567" → "+526641234567" */
fun normalizePhone(countryCode: String, number: String): String =
    "+" + (countryCode + number).filter { it.isDigit() }
