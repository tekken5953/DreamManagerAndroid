package app.sleepmanager.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import java.io.File
import kotlinx.coroutines.flow.first

internal class ClipPreferences private constructor(context: Context) {
    private val store = PreferenceDataStoreFactory.create {
        File(context.noBackupFilesDir, "clips.preferences_pb")
    }

    suspend fun read(): Boolean? = store.data.first()[enabled]
    suspend fun save(value: Boolean?) {
        store.edit { if (value == null) it.remove(enabled) else it[enabled] = value }
    }

    companion object {
        private val enabled = booleanPreferencesKey("enabled")
        @Volatile private var instance: ClipPreferences? = null

        fun get(context: Context): ClipPreferences = instance ?: synchronized(this) {
            instance ?: ClipPreferences(context.applicationContext).also { instance = it }
        }
    }
}
