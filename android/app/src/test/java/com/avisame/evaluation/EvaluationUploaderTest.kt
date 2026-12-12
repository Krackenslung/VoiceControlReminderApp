package com.avisame.evaluation

import com.avisame.FakeEvaluationDao
import com.avisame.data.db.EvaluationEventEntity
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class EvaluationUploaderTest {
    private class Cursor(var value: Long = 0) : UploadCursor {
        override fun get() = value
        override fun set(value: Long) { this.value = value }
    }

    private class Remote(val respond: (List<EvaluationEventEntity>) -> SendResult) : EvaluationRemote {
        val calls = mutableListOf<List<Long>>()
        override suspend fun send(events: List<EvaluationEventEntity>): SendResult {
            calls += events.map { it.id }
            return respond(events)
        }
    }

    private suspend fun dao(n: Int) = FakeEvaluationDao().also { d ->
        repeat(n) { d.insert(EvaluationEventEntity(reminderId = "r$it", type = "reminder_created", at = 1000L + it, payload = "{}")) }
    }

    @Test
    fun `uploads everything in batches and remembers where it stopped`() = runTest {
        val cursor = Cursor()
        val remote = Remote { SendResult.Ok }
        EvaluationUploader(dao(5), remote, cursor, batchSize = 2).sync()
        assertEquals(listOf(listOf(1L, 2L), listOf(3L, 4L), listOf(5L)), remote.calls)
        assertEquals(5L, cursor.value)
    }

    @Test
    fun `without network keeps the events and retries from the same point`() = runTest {
        val cursor = Cursor()
        val d = dao(3)
        var online = false
        val remote = Remote { if (online) SendResult.Ok else SendResult.Retry }
        val uploader = EvaluationUploader(d, remote, cursor)
        uploader.sync()
        assertEquals(0L, cursor.value)
        online = true
        uploader.sync()
        assertEquals(3L, cursor.value)
    }

    @Test
    fun `one rejected event does not block the others`() = runTest {
        val cursor = Cursor()
        val remote = Remote { batch -> if (batch.any { it.id == 2L }) SendResult.Rejected else SendResult.Ok }
        EvaluationUploader(dao(3), remote, cursor).sync()
        assertEquals(3L, cursor.value)
        assertEquals(listOf(1L, 2L, 3L), remote.calls.drop(1).map { it.single() })
    }

    @Test
    fun `nothing to send makes no request`() = runTest {
        val remote = Remote { SendResult.Ok }
        EvaluationUploader(dao(0), remote, Cursor()).sync()
        assertEquals(emptyList<List<Long>>(), remote.calls)
    }
}
