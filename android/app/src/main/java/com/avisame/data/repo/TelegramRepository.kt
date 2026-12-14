package com.avisame.data.repo

import kotlinx.coroutines.delay

sealed interface LinkStart {
    /** [url] opens the bot in Telegram with the one-time code already in it. */
    data class Ready(val url: String) : LinkStart
    data class Error(val message: String) : LinkStart
}

/** [username] is the Telegram @user, when the person has one. */
data class LinkStatus(val linked: Boolean, val username: String? = null)

/**
 * Connecting Telegram through the backend. Telegram bots cannot write to a phone number: the person has to
 * open the bot and press Start, so instead of "number + code" the app opens a link and waits for confirmation.
 */
interface TelegramRepository {
    suspend fun startLink(): LinkStart

    /** null when the backend could not be reached (the caller just tries again). */
    suspend fun linkStatus(): LinkStatus?
    suspend fun disconnect(): Boolean
}

/** Offline fake: the link "confirms" on the second check (same idea as the backend mock). */
class FakeTelegramRepository : TelegramRepository {
    private var checks = 0
    override suspend fun startLink(): LinkStart { delay(300); checks = 0; return LinkStart.Ready("https://t.me/AvisameMockBot?start=fake") }
    override suspend fun linkStatus(): LinkStatus? { delay(100); return if (++checks >= 2) LinkStatus(true, "@mock_user") else LinkStatus(false) }
    override suspend fun disconnect(): Boolean = true
}
