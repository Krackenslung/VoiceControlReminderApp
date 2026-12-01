package com.avisame.data.db

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.DeleteColumn
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.AutoMigrationSpec

@Database(
    entities = [ReminderEntity::class, AlertEntity::class, EvaluationEventEntity::class, FeedbackEntity::class],
    version = 2,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2, spec = AppDatabase.DropParticipantId::class)],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun reminders(): ReminderDao
    abstract fun alerts(): AlertDao
    abstract fun evaluation(): EvaluationDao

    /** v2: the participant code was removed from the project. */
    @DeleteColumn(tableName = "evaluation_events", columnName = "participantId")
    class DropParticipantId : AutoMigrationSpec

    companion object {
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "avisame.db").build()
    }
}
