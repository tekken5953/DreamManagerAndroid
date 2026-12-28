package app.sleepmanager.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

internal const val RECORDING_DATABASE = "recordings.db"

@Database(entities = [RecordingSession::class, RecordingEvent::class, RecordingGap::class, RecordingClip::class],
    version = 4, exportSchema = false)
internal abstract class RecordingDatabase : RoomDatabase() {
    abstract fun recordings(): RecordingDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE sessions ADD COLUMN speechAnalysisEnabled INTEGER")
                db.execSQL("ALTER TABLE sessions ADD COLUMN playbackAtStart TEXT")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE sessions ADD COLUMN clipsEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE sessions ADD COLUMN missedClips INTEGER NOT NULL DEFAULT 0")
                db.execSQL("""
                    CREATE TABLE clips (
                        sessionId TEXT NOT NULL, startMs INTEGER NOT NULL, endMs INTEGER NOT NULL,
                        audioStartMs INTEGER NOT NULL, audioEndMs INTEGER NOT NULL,
                        fileName TEXT NOT NULL, bytes INTEGER NOT NULL, createdAtMs INTEGER NOT NULL,
                        PRIMARY KEY(sessionId, startMs, endMs),
                        FOREIGN KEY(sessionId, startMs, endMs) REFERENCES events(sessionId, startMs, endMs) ON DELETE CASCADE
                    )
                """.trimIndent())
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE clips ADD COLUMN number INTEGER NOT NULL DEFAULT 0")
                db.execSQL(NUMBER_COMPLETED_CLIPS_SQL)
            }
        }

        @Volatile private var instance: RecordingDatabase? = null
        fun get(context: Context): RecordingDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, RecordingDatabase::class.java, RECORDING_DATABASE)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .build().also { instance = it }
        }
    }
}
