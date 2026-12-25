package app.yourdreamandroid.domain.calibration

import org.junit.Assert.*
import org.junit.Test

class SplReferenceTest {
    @Test fun estimatesRelativeChangesFromMeasuredReference() {
        val reference = requireNotNull(SplReference.from(-52.6, 35.0))
        assertEquals(35.0, reference.estimate(-52.6)!!, 0.001)
        assertEquals(45.0, reference.estimate(-42.6)!!, 0.001)
        assertEquals(25.0, reference.estimate(-62.6)!!, 0.001)
    }

    @Test fun invalidReferenceAndInputAreUnavailable() {
        assertNull(SplReference.from(-120.0, 35.0))
        assertNull(SplReference.from(0.0, 35.0))
        assertNull(SplReference.from(-50.0, Double.NaN))
        assertNull(SplReference.from(-50.0, 141.0))
        val reference = requireNotNull(SplReference.from(-50.0, 35.0))
        assertNull(reference.estimate(-120.0))
        assertNull(reference.estimate(0.0))
        assertNull(reference.estimate(Double.NaN))
    }

    @Test fun optionalReferencePreservesDetectionThresholds() {
        val plain = requireNotNull(Calibration.from(-58.6, "mic"))
        val reference = requireNotNull(SplReference.from(-60.0, 35.0))
        val calibrated = requireNotNull(Calibration.from(-58.6, "mic", reference))
        assertNull(plain.splReference)
        assertEquals(plain.entryDbfs, calibrated.entryDbfs, 0.001)
        assertEquals(plain.exitDbfs, calibrated.exitDbfs, 0.001)
        assertEquals(35.0, calibrated.splReference?.estimate(-60.0) ?: Double.NaN, 0.001)
    }
}
