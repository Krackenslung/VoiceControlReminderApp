package com.avisame.evaluation

import android.content.Context
import android.os.Environment
import com.avisame.data.db.AppDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileWriter

/**
 * Interface-less exporter.
 * Saves the evaluation data to the Documents folder for manual extraction.
 */
class CsvExporter(private val context: Context, private val db: AppDatabase) {

    suspend fun export(): Boolean = withContext(Dispatchers.IO) {
        try {
            val docsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
            docsDir.mkdirs()

            val remindersFile = File(docsDir, "avisame_recordatorios.csv")
            FileWriter(remindersFile).use { writer ->
                writer.append("reminder_id,created_at,input_mode,original_text,ai_severity,final_severity,changed_level,missing_fields,parse_latency_ms,due_at,status,completed_via,alerts_fired,alerts_before_completion,minutes_from_due\n")
                // Here we would join with evaluation events if necessary, but we can dump reminder rows
                val reminders = db.reminders().all()
                reminders.forEach { r ->
                    writer.append("${r.id},${r.createdAt},${r.inputMode},\"${r.originalText.replace("\"", "\"\"")}\",${r.aiSeverity},${r.severity},${r.aiSeverity != r.severity},,${r.dueAt},${r.status},,,,\n")
                }
            }

            val eventsFile = File(docsDir, "avisame_eventos.csv")
            FileWriter(eventsFile).use { writer ->
                writer.append("id,reminder_id,type,at,payload\n")
                val events = db.evaluation().all()
                events.forEach { e ->
                    writer.append("${e.id},${e.reminderId},${e.type},${e.at},\"${e.payload.replace("\"", "\"\"")}\"\n")
                }
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
}
