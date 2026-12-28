package app.sleepmanager.ui.environment

import android.annotation.SuppressLint
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.hasSetTextAction
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.sleepmanager.R
import app.sleepmanager.data.CalibrationStore
import app.sleepmanager.domain.calibration.Calibration
import app.sleepmanager.domain.calibration.CalibrationFrame
import app.sleepmanager.ui.theme.SleepManagerTheme
import java.io.IOException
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
                repeat(31) { index ->
                    framesRead++
                    emit(CalibrationFrame(if (index == 15) -25.0 else -55.0, 1_600, 0, "test:1"))
                }
            }
        }
        compose.setContent {
            val state by model.state.collectAsStateWithLifecycle()
            SleepManagerTheme {
                EnvironmentScreen(
                    state, model::measure, model::continueToEnvironment, model::advance,
                    model::cancelMeasurement, model::cancelInputCheck, {},
                )
            }
        }

        compose.onNodeWithText(string(R.string.environment_input_check_instructions)).assertExists()
        compose.onNodeWithText(string(R.string.environment_input_check_note)).assertExists()
        compose.onNodeWithText(string(R.string.environment_flow_input)).assertExists()
        compose.onNodeWithText(string(R.string.environment_flow_measurement)).assertExists()
        compose.onNodeWithText(string(R.string.environment_flow_complete)).assertExists()
        compose.onNodeWithText(string(R.string.environment_record_start)).assertExists()
        compose.onNodeWithText(string(R.string.environment_measure)).assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(EnvironmentReading.InputCheckReady, model.state.value.reading)
            assertEquals(0, captureCount)
        }
        click(R.string.environment_skip_input_check)
        compose.runOnIdle {
            assertEquals(EnvironmentReading.Ready, model.state.value.reading)
            assertEquals(0, captureCount)
        }
        compose.onNodeWithText(string(R.string.environment_measure)).assertExists()
        compose.onNodeWithText(string(R.string.environment_record_start)).assertDoesNotExist()
        compose.runOnIdle { model.reset() }
        click(R.string.environment_record_start)
        compose.runOnIdle {
            assertTrue(model.state.value.reading is EnvironmentReading.InputChecked)
            assertTrue(model.state.value.inputCheckPending)
            assertEquals(1, captureCount)
            assertEquals(30, framesRead)
            assertTrue(model.state.value.accepted.isEmpty())
        }
        compose.onNodeWithText(string(R.string.environment_input_check_success)).assertExists()
        compose.onNodeWithText(string(R.string.environment_measure)).assertDoesNotExist()
        click(R.string.environment_retry_input_check)
        compose.runOnIdle {
            assertEquals(EnvironmentReading.InputChecked(-25.0), model.state.value.reading)
            assertEquals(2, captureCount)
            assertEquals(60, framesRead)
            assertTrue(model.state.value.accepted.isEmpty())
        }
        click(R.string.environment_continue_to_measurement)
        compose.onNodeWithText(string(R.string.environment_measure)).assertExists()
        compose.onNodeWithText(string(R.string.environment_record_start)).assertDoesNotExist()
    }

    @SuppressLint("MissingPermission")
    @Test
    fun cancelInputCheckWithoutResultLetsMicrophoneRestart() {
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
                inputResponseFrames(-35.0)
            }
        }
        compose.setContent {
            val state by model.state.collectAsStateWithLifecycle()
            SleepManagerTheme {
                EnvironmentScreen(
                    state, model::measure, model::continueToEnvironment, model::advance,
                    model::cancelMeasurement, model::cancelInputCheck, {},
                )
            }
        }

        click(R.string.environment_record_start)
        compose.onNodeWithText(string(R.string.environment_record_cancel)).assertExists()
        compose.onNodeWithText("3초 남음").assertExists()
        compose.onNodeWithText(string(R.string.environment_record_start)).assertDoesNotExist()
        compose.onNodeWithText(string(R.string.environment_measure)).assertDoesNotExist()
        click(R.string.environment_record_cancel)
        compose.waitUntil(5_000) { model.state.value.reading == EnvironmentReading.InputCheckReady }
        compose.runOnIdle {
            assertTrue(released)
            assertEquals(1, captureCount)
            assertTrue(model.state.value.accepted.isEmpty())
        }
        click(R.string.environment_record_start)
        compose.runOnIdle {
            assertEquals(EnvironmentReading.InputChecked(-35.0), model.state.value.reading)
            assertEquals(2, captureCount)
        }
    }

    @Test
    fun measurementShowsRemainingSecondsAndReturnsToReadyAfterCancel() {
        var state by mutableStateOf(EnvironmentUiState(inputCheckPending = false,
            reading = EnvironmentReading.Ready))
        compose.setContent {
            SleepManagerTheme {
                EnvironmentScreen(
                    state,
                    onMeasure = { state = state.copy(reading = EnvironmentReading.Measuring(false, 1, 100)) },
                    onContinueToEnvironment = {},
                    onAdvance = {},
                    onCancelMeasurement = { state = state.copy(reading = EnvironmentReading.Ready) },
                    onCancelInputCheck = {},
                    onClose = {},
                )
            }
        }
        click(R.string.environment_measure)
        compose.onNodeWithText("10초 남음").assertExists()
        compose.onNodeWithText(string(R.string.environment_measuring)).assertExists()
        compose.onNodeWithText(string(R.string.environment_measure)).assertDoesNotExist()
        compose.runOnIdle { state = state.copy(reading = EnvironmentReading.Measuring(false, 91, 100)) }
        compose.onNodeWithText("1초 남음").assertExists()
        click(R.string.environment_cancel)
        compose.onNodeWithText(string(R.string.environment_measure)).assertExists()
        compose.onNodeWithText("1초 남음").assertDoesNotExist()
    }

    @SuppressLint("MissingPermission")
    @Test
    fun recoversFromInputErrorsAndCompletesWithOptionalStageSkipped() {
        val store = CalibrationStore(InstrumentationRegistry.getInstrumentation().targetContext)
        runBlocking { store.save(requireNotNull(Calibration.from(-55.0, "test:1"))) }
        var saveAttempts = 0
        var closeCount = 0
        // 입력 확인 실패와 재시도, 환경 측정 실패와 재측정에 사용할 입력을 공급한다.
        var captureCount = 0
        val model = EnvironmentViewModel {
            when (++captureCount) {
                1 -> frames(-120.0, 30)
                2 -> flow { error("입력 확인 오류") }
                3 -> frames(-45.0, 30)
                4 -> inputResponseFrames(-25.0)
                5 -> frames(-120.0)
                6 -> flow { error("측정 입력 오류") }
                7 -> frames(-60.0)
                8 -> frames(-45.0)
                9 -> frames(-5.0)
                else -> frames(-40.0)
            }
        }
        compose.setContent {
            val state by model.state.collectAsStateWithLifecycle()
            SleepManagerTheme {
                EnvironmentScreen(
                    state, model::measure, model::continueToEnvironment, model::advance,
                    model::cancelMeasurement, model::cancelInputCheck, { closeCount++ },
                    onSave = {
                        model.saveCalibration({ calibration ->
                            if (++saveAttempts == 1) throw IOException("저장 오류")
                            store.save(calibration)
                        })
                    },
                )
            }
        }

        click(R.string.environment_record_start)
        compose.onNodeWithText(string(R.string.environment_input_check_failed)).assertExists()
        compose.onNodeWithText(string(R.string.environment_no_input)).assertExists()
        compose.onNodeWithText(string(R.string.environment_measure)).assertDoesNotExist()
        click(R.string.environment_retry_input_check)
        compose.onNodeWithText(string(R.string.environment_input_error)).assertExists()
        click(R.string.environment_retry_input_check)
        compose.onNodeWithText(string(R.string.environment_input_response_too_small)).assertExists()
        compose.onNodeWithText(string(R.string.environment_input_check_success)).assertDoesNotExist()
        click(R.string.environment_retry_input_check)
        compose.runOnIdle {
            assertTrue(model.state.value.reading is EnvironmentReading.InputChecked)
            assertEquals(4, captureCount)
            assertTrue(model.state.value.accepted.isEmpty())
        }
        compose.onNodeWithText(string(R.string.environment_input_check_success)).assertExists()
        click(R.string.environment_continue_to_measurement)
        click(R.string.environment_measure)
        compose.onNodeWithText(string(R.string.environment_no_input)).assertExists()
        click(R.string.environment_retry)
        compose.onNodeWithText(string(R.string.environment_input_error)).assertExists()
        click(R.string.environment_retry)
        compose.onNodeWithText(string(R.string.environment_stage_done)).assertExists()
        click(R.string.environment_retry)
        click(R.string.environment_next)
        compose.onNodeWithText(string(R.string.environment_equipment), substring = true).assertExists()
        compose.onNodeWithText(string(R.string.environment_equipment_instructions)).assertExists()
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
        compose.onNode(hasSetTextAction()).assertDoesNotExist()
        compose.onNodeWithText(string(R.string.environment_result_skipped)).assertExists()
        compose.onNodeWithText(string(R.string.dbfs_explanation)).assertDoesNotExist()
        click(R.string.environment_details_show)
        compose.onNodeWithText(string(R.string.dbfs_explanation)).assertExists()
        click(R.string.environment_details_hide)
        compose.onNodeWithText(string(R.string.dbfs_explanation)).assertDoesNotExist()
        compose.onNodeWithText(string(R.string.environment_save)).performScrollTo().performClick()
        compose.waitUntil(5_000) { model.state.value.saveStatus == CalibrationSaveStatus.Failed }
        compose.onNodeWithText(string(R.string.environment_save_error)).assertExists()
        compose.onNodeWithContentDescription(string(R.string.history_back)).assertExists()
        compose.onNodeWithText(string(R.string.environment_saved_go_home)).assertDoesNotExist()
        assertEquals(-55.0, runBlocking { store.saved.first() }?.p90Dbfs)
        click(R.string.environment_save)
        compose.waitUntil(5_000) { model.state.value.saveStatus == CalibrationSaveStatus.Saved }
        compose.onNodeWithText(string(R.string.environment_setup_saved)).assertExists()
        compose.onNodeWithContentDescription(string(R.string.history_back)).assertExists()
        compose.onNodeWithText(string(R.string.environment_save)).assertDoesNotExist()
        assertEquals(-34.0, runBlocking { store.saved.first() }?.entryDbfs)
        assertEquals(-37.0, runBlocking { store.saved.first() }?.exitDbfs)
        assertEquals(-40.0, runBlocking { store.saved.first() }?.p90Dbfs)
        assertEquals("test:1", runBlocking { store.saved.first() }?.inputRoute)
        click(R.string.environment_saved_go_home)
        compose.runOnIdle { assertEquals(1, closeCount) }
        compose.onNodeWithContentDescription(string(R.string.history_back)).performScrollTo().performClick()
        compose.runOnIdle { assertEquals(2, closeCount) }
    }

    private fun frames(level: Double, count: Int = 100) =
        List(count) { CalibrationFrame(level, 1_600, 0, "test:1") }.asFlow()

    private fun inputResponseFrames(peak: Double) =
        List(30) { index -> CalibrationFrame(if (index == 15) peak else peak - 20.0, 1_600, 0, "test:1") }.asFlow()

    private fun click(id: Int) = compose.onNodeWithText(string(id)).performScrollTo().performClick()

    private fun string(id: Int) = InstrumentationRegistry.getInstrumentation().targetContext.getString(id)
}
