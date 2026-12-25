package app.yourdreamandroid.data

import android.content.Context
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.yourdreamandroid.domain.calibration.Calibration
import app.yourdreamandroid.domain.calibration.SplReference
import java.io.IOException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.calibrationDataStore by preferencesDataStore("calibration")

internal class CalibrationStore(context: Context) {
    private val store = context.applicationContext.calibrationDataStore
    private val p90 = doublePreferencesKey("p90_dbfs")
    private val route = stringPreferencesKey("input_route")
    private val referenceDbfs = doublePreferencesKey("spl_reference_dbfs")
    private val referenceSplDb = doublePreferencesKey("spl_reference_db")

    val saved = store.data.map { values ->
        val reference = SplReference.from(values[referenceDbfs] ?: Double.NaN, values[referenceSplDb] ?: Double.NaN)
        Calibration.from(values[p90] ?: return@map null, values[route] ?: return@map null, reference)
    }.catch { failure ->
        if (failure is IOException) emit(null) else throw failure
    }

    suspend fun save(calibration: Calibration) {
        // 기준과 입력 경로를 한 트랜잭션에서 저장하고 PCM이나 프레임 목록은 보관하지 않는다.
        store.edit {
            it[p90] = calibration.p90Dbfs
            it[route] = calibration.inputRoute
            val reference = calibration.splReference
            if (reference != null) {
                it[referenceDbfs] = reference.referenceDbfs
                it[referenceSplDb] = reference.referenceSplDb
            } else {
                it.remove(referenceDbfs)
                it.remove(referenceSplDb)
            }
        }
    }
}
