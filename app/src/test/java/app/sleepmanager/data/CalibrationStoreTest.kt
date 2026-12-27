package app.sleepmanager.data

import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CalibrationStoreTest {
    private val p90 = doublePreferencesKey("p90_dbfs")
    private val route = stringPreferencesKey("input_route")

    @Test
    fun previouslySavedCalibrationWithLegacyReferenceRemainsUsable() {
        val values = preferencesOf(
            p90 to -58.6,
            route to "mic:1",
            doublePreferencesKey("spl_reference_dbfs") to -60.0,
            doublePreferencesKey("spl_reference_db") to 35.0,
        )
        val calibration = requireNotNull(calibrationFromPreferences(values))
        assertEquals(-58.6, calibration.p90Dbfs, 1e-9)
        assertEquals("mic:1", calibration.inputRoute)
        assertEquals(-52.6, calibration.entryDbfs, 1e-9)
        assertEquals(-55.6, calibration.exitDbfs, 1e-9)
    }

    @Test
    fun readsCalibrationWithoutLegacyReference() {
        val calibration = requireNotNull(calibrationFromPreferences(preferencesOf(p90 to -40.0, route to "mic:2")))
        assertEquals(-34.0, calibration.entryDbfs, 1e-9)
        assertEquals(-37.0, calibration.exitDbfs, 1e-9)
        assertEquals("mic:2", calibration.inputRoute)
    }

    @Test
    fun incompleteOrInvalidSavedCalibrationIsRejected() {
        assertNull(calibrationFromPreferences(preferencesOf(p90 to -40.0)))
        assertNull(calibrationFromPreferences(preferencesOf(route to "mic:1")))
        assertNull(calibrationFromPreferences(preferencesOf(p90 to -6.0, route to "mic:1")))
        assertNull(calibrationFromPreferences(preferencesOf(p90 to -40.0, route to "")))
    }
}
