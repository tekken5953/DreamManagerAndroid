package app.yourdreamandroid.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

internal const val RECORDING_DATABASE = "recordings.db"

@Database(entities = [RecordingSession::class, RecordingEvent::class, RecordingGap::class], version = 1, exportSchema = false)
internal abstract class RecordingDatabase : RoomDatabase() {
    abstract fun recordings(): RecordingDao

    companion object {
        @Volatile private var instance: RecordingDatabase? = null
        fun get(context: Context): RecordingDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, RecordingDatabase::class.java, RECORDING_DATABASE)
                .build().also { instance = it }
        }
    }
}
