package app.yourdreamandroid.ui.environment

import android.annotation.SuppressLint
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.hasSetTextAction
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yourdreamandroid.R
import app.yourdreamandroid.data.CalibrationStore
import app.yourdreamandroid.domain.calibration.Calibration
import app.yourdreamandroid.domain.calibration.CalibrationFrame
import app.yourdreamandroid.ui.theme.YourDreamAndroidTheme
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import androidx.test.platform.app.InstrumentationRegistry

class EnvironmentScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @SuppressLint("MissingPermission")
    @Test
    fun waitsForRecordButtonBeforeCollectingThreeSeconds() {
        var captureCount = 0
        var framesRead = 0
        val model = EnvironmentViewModel {
            captureCount++
            flow {
                repeat(31) {
                    framesRead++
                    emit(CalibrationFrame(-25.0, 1_600, 0, "test:1"))
                }
            }
        }
        compose.setContent {
            val state by model.state.collectAsStateWithLifecycle()
            YourDreamAndroidTheme {
                EnvironmentScreen(
                    state, model::measure, model::prepareInputCheck, model::advance,
                    model::cancelMeasurement, model::cancelInputCheck, {},
                )
            }
        }

        click(R.string.environment_check_input)
        compose.onNodeWithText(string(R.string.environment_input_check_instructions)).assertExists()
        compose.onNodeWithContentDescription(string(R.string.environment_record_start)).assertExists()
        compose.runOnIdle {
            assertEquals(EnvironmentReading.InputCheckReady, model.state.value.reading)
            assertEquals(0, captureCount)
        }
        click(R.string.environment_cancel)
        compose.runOnIdle {
            assertEquals(EnvironmentReading.Ready, model.state.value.reading)
            assertEquals(0, captureCount)
        }
        click(R.string.environment_check_input)
        clickIcon(R.string.environment_record_start)
        compose.runOnIdle {
            assertTrue(model.state.value.reading is EnvironmentReading.InputChecked)
            assertEquals(1, captureCount)
            assertEquals(30, framesRead)
            assertTrue(model.state.value.accepted.isEmpty())
        }
    }

    @SuppressLint("MissingPermission")
    @Test
    fun pauseIconCancelsWithoutResultAndLetsMicrophoneRestart() {
        var captureCount = 0
        var released = false
        val model = EnvironmentViewModel {
            if (++captureCount == 1) {
                flow {
                    try {
                        emit(CalibrationFrame(-25.0, 1_600, 0, "test:1"))
                        awaitCancellation()
                    } finally {
                        released = true
                    }
                }
            } else {
                frames(-35.0, 30)
            }
        }
        compose.setContent {
            val state by model.state.collectAsStateWithLifecycle()
            YourDreamAndroidTheme {
                EnvironmentScreen(
                    state, model::measure, model::prepareInputCheck, model::advance,
                    model::cancelMeasurement, model::cancelInputCheck, {},
                )
            }
        }

        click(R.string.environment_check_input)
        clickIcon(R.string.environment_record_start)
        compose.onNodeWithContentDescription(string(R.string.environment_record_cancel)).assertExists()
        compose.onNodeWithContentDescription(string(R.string.environment_record_start)).assertDoesNotExist()
        clickIcon(R.string.environment_record_cancel)
        compose.waitUntil(5_000) { model.state.value.reading == EnvironmentReading.InputCheckReady }
        compose.runOnIdle {
            assertTrue(released)
            assertEquals(1, captureCount)
            assertTrue(model.state.value.accepted.isEmpty())
        }
        clickIcon(R.string.environment_record_start)
        compose.runOnIdle {
            assertEquals(EnvironmentReading.InputChecked(-35.0), model.state.value.reading)
            assertEquals(2, captureCount)
        }
    }

    @SuppressLint("MissingPermission")
    @Test
    fun recoversFromInputErrorsAndCompletesWithOptionalStageSkipped() {
        val store = CalibrationStore(InstrumentationRegistry.getInstrumentation().targetContext)
        runBlocking { store.save(requireNotNull(Calibration.from(-55.0, "test:1"))) }
        // 입력 확인, 무음, 오류, 재측정 순서로 재현 가능한 입력을 공급한다.
        var captureCount = 0
        val model = EnvironmentViewModel {
            when (++captureCount) {
                1 -> frames(-25.0, 30)
                2 -> frames(-120.0)
                3 -> flow { error("측정 입력 오류") }
                4 -> frames(-60.0)
                5 -> frames(-45.0)
                6 -> frames(-5.0)
                else -> frames(-40.0)
            }
        }
        compose.setContent {
            val state by model.state.collectAsStateWithLifecycle()
            YourDreamAndroidTheme {
                EnvironmentScreen(
                    state, model::measure, model::prepareInputCheck, model::advance,
                    model::cancelMeasurement, model::cancelInputCheck, {},
                    onSave = { model.saveCalibration(store::save, it) },
                )
            }
        }

        click(R.string.environment_check_input)
        clickIcon(R.string.environment_record_start)
        compose.runOnIdle {
            assertTrue(model.state.value.reading is EnvironmentReading.InputChecked)
            assertEquals(1, captureCount)
            assertTrue(model.state.value.accepted.isEmpty())
        }
        click(R.string.environment_measure)
        compose.onNodeWithText(string(R.string.environment_no_input)).assertExists()
        click(R.string.environment_retry)
        compose.onNodeWithText(string(R.string.environment_input_error)).assertExists()
        click(R.string.environment_retry)
        compose.onNodeWithText(string(R.string.environment_stage_done)).assertExists()
        click(R.string.environment_retry)
        click(R.string.environment_next)
        click(R.string.environment_skip)
        click(R.string.environment_measure)
        compose.onNodeWithText(string(R.string.environment_threshold_too_high)).assertExists()
        compose.onNodeWithText(string(R.string.environment_save)).assertDoesNotExist()
        assertEquals(-55.0, runBlocking { store.saved.first() }?.p90Dbfs)
        click(R.string.environment_retry)
        click(R.string.environment_finish)
        compose.onNodeWithText(string(R.string.environment_finished)).assertExists()

        compose.runOnIdle {
            assertEquals(setOf(EnvironmentStage.Quiet, EnvironmentStage.Bedtime), model.state.value.accepted.keys)
            assertEquals(-45.0, model.state.value.accepted[EnvironmentStage.Quiet]?.summary?.medianDbfs)
            assertEquals(-40.0, model.state.value.proposal?.p90Dbfs)
        }
        compose.onNode(hasSetTextAction()).performScrollTo().performTextInput("35.0")
        compose.onNodeWithText(string(R.string.environment_save)).performScrollTo().performClick()
        compose.waitUntil(5_000) { model.state.value.saveStatus == CalibrationSaveStatus.Saved }
        assertEquals(-34.0, runBlocking { store.saved.first() }?.entryDbfs)
        assertEquals(-37.0, runBlocking { store.saved.first() }?.exitDbfs)
        val reference = runBlocking { store.saved.first() }?.splReference
        assertEquals(35.0, reference?.referenceSplDb)
        assertEquals(-40.0, reference?.referenceDbfs)
        assertEquals(45.0, reference?.estimate(-30.0))
        runBlocking { store.save(requireNotNull(Calibration.from(-40.0, "test:1"))) }
        assertEquals(null, runBlocking { store.saved.first() }?.splReference)
    }

    private fun frames(level: Double, count: Int = 100) =
        List(count) { CalibrationFrame(level, 1_600, 0, "test:1") }.asFlow()

    private fun click(id: Int) = compose.onNodeWithText(string(id)).performClick()

    private fun clickIcon(id: Int) = compose.onNodeWithContentDescription(string(id)).performClick()

    private fun string(id: Int) = InstrumentationRegistry.getInstrumentation().targetContext.getString(id)
}
