package app.sleepmanager.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.sleepmanager.domain.calibration.Calibration
import java.io.IOException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.calibrationDataStore by preferencesDataStore("calibration")
private val p90 = doublePreferencesKey("p90_dbfs")
private val route = stringPreferencesKey("input_route")

internal fun calibrationFromPreferences(values: Preferences): Calibration? {
    val p90Dbfs = values[p90] ?: return null
    val inputRoute = values[route] ?: return null
    return Calibration.from(p90Dbfs, inputRoute)
}

internal class CalibrationStore(context: Context) {
    private val store = context.applicationContext.calibrationDataStore

    val saved = store.data.map(::calibrationFromPreferences).catch { failure ->
        if (failure is IOException) emit(null) else throw failure
    }

    suspend fun save(calibration: Calibration?) {
        // 기준과 입력 경로를 한 트랜잭션에서 저장하고 PCM이나 프레임 목록은 보관하지 않는다.
        store.edit {
            if (calibration == null) {
                it.remove(p90)
                it.remove(route)
            } else {
                it[p90] = calibration.p90Dbfs
                it[route] = calibration.inputRoute
            }
        }
    }
}
