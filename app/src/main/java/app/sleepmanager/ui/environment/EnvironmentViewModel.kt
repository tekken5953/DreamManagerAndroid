package app.sleepmanager.ui.environment

import android.Manifest
import androidx.annotation.RequiresPermission
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.sleepmanager.domain.audio.PCM_FRAMES_PER_SECOND
import app.sleepmanager.audio.PcmCapture
import app.sleepmanager.domain.calibration.Calibration
import app.sleepmanager.domain.calibration.CalibrationFrame
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

private const val INPUT_CHECK_SECONDS = 3
private const val ENVIRONMENT_MEASURE_SECONDS = 10
private const val MEASUREMENT_TIMEOUT_MARGIN_SECONDS = 5

internal class EnvironmentViewModel(
    private val levels: (() -> Flow<CalibrationFrame>)? = null,
) : ViewModel() {
    private val capture = PcmCapture()
    private val mutableState = MutableStateFlow(EnvironmentUiState())
    val state = mutableState.asStateFlow()
    private var measurement: Job? = null

    fun continueToEnvironment() {
        val current = mutableState.value
        if (!current.inputCheckPending || measurement?.isCompleted == false ||
            current.reading == EnvironmentReading.InputCheckCancelling
        ) return
        mutableState.value = current.copy(reading = EnvironmentReading.Ready, inputCheckPending = false)
    }

    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    fun measure(inputCheck: Boolean = false) {
        val current = mutableState.value
        // 취소된 수집도 마이크 해제가 끝날 때까지 다시 시작하지 않는다.
        val stage = current.stage ?: return
        if (measurement?.isCompleted == false || current.reading == EnvironmentReading.InputCheckCancelling) return
        if (inputCheck != current.inputCheckPending) return

        // 손뼉 반응은 3초 동안 확인하고 환경 측정은 10초 분량을 모은다.
        val seconds = if (inputCheck) INPUT_CHECK_SECONDS else ENVIRONMENT_MEASURE_SECONDS
        val total = seconds * PCM_FRAMES_PER_SECOND
        mutableState.value = current.copy(reading = EnvironmentReading.Measuring(inputCheck, 0, total))
        measurement = viewModelScope.launch {
            val reading = try {
                val samples = withTimeout((seconds + MEASUREMENT_TIMEOUT_MARGIN_SECONDS) * 1_000L) {
                    var frames = 0
                    collectEnvironmentLevels(calibrationFrames(), total) {
                        frames++
                        mutableState.value = current.copy(
                            reading = EnvironmentReading.Measuring(inputCheck, frames, total),
                        )
                    }
                }
                measurementReading(samples, inputCheck, stage, current.accepted.values.firstOrNull()?.inputRoute)
            } catch (_: TimeoutCancellationException) {
                EnvironmentReading.NoInput
            } catch (cancelled: CancellationException) {
                // 화면을 벗어나 취소한 경우를 마이크 오류로 표시하지 않는다.
                throw cancelled
            } catch (_: IllegalStateException) {
                EnvironmentReading.InputError
            } catch (_: SecurityException) {
                EnvironmentReading.InputError
            } catch (_: IllegalArgumentException) {
                EnvironmentReading.InputError
            }
            // 입력 확인 결과를 사용자가 확인한 뒤 환경 측정으로 넘어간다.
            mutableState.value = current.copy(reading = reading)
        }
    }

    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    private fun calibrationFrames(): Flow<CalibrationFrame> = levels?.invoke() ?: capture.frames().map { frame ->
        CalibrationFrame(
            frame.dbfs,
            frame.samples.size,
            frame.samples.count { it == Short.MIN_VALUE || it == Short.MAX_VALUE },
            frame.inputRoute,
        )
    }

    fun advance(skip: Boolean = false) {
        val current = mutableState.value
        val stage = current.stage ?: return
        if (current.inputCheckPending || current.reading is EnvironmentReading.Measuring) return
        if (skip && stage != EnvironmentStage.Equipment) return
        // 다음 단계로 넘어가기 전에 재측정하면 이전 결과는 확정되지 않는다.
        val accepted = if (skip) {
            current.accepted
        } else {
            val measured = current.reading as? EnvironmentReading.Measured ?: return
            current.accepted + (stage to measured.analysis)
        }
        mutableState.value = current.copy(
            stage = EnvironmentStage.entries.getOrNull(stage.ordinal + 1),
            reading = EnvironmentReading.Ready,
            accepted = accepted,
        )
    }

    fun cancelMeasurement() {
        measurement?.cancel()
        val current = mutableState.value
        if (current.reading is EnvironmentReading.Measuring || current.reading == EnvironmentReading.InputCheckReady ||
            current.reading == EnvironmentReading.InputCheckCancelling
        ) {
            mutableState.value = current.copy(
                reading = if (current.inputCheckPending) EnvironmentReading.InputCheckReady else EnvironmentReading.Ready,
            )
        }
    }

    fun cancelInputCheck() {
        val current = mutableState.value
        val reading = current.reading as? EnvironmentReading.Measuring ?: return
        if (!reading.inputCheck) return
        val active = measurement ?: return
        mutableState.value = current.copy(reading = EnvironmentReading.InputCheckCancelling)
        active.cancel()
        viewModelScope.launch {
            // 마이크가 해제된 뒤에 입력 확인 버튼을 다시 활성화한다.
            active.join()
            if (mutableState.value.reading == EnvironmentReading.InputCheckCancelling) {
                mutableState.value = current.copy(reading = EnvironmentReading.InputCheckReady)
            }
        }
    }

    fun saveCalibration(save: suspend (Calibration) -> Unit) {
        val current = mutableState.value
        if (current.stage != null || current.saveStatus == CalibrationSaveStatus.Saving ||
            current.saveStatus == CalibrationSaveStatus.Saved
        ) return
        val calibration = current.proposal ?: return
        mutableState.value = current.copy(saveStatus = CalibrationSaveStatus.Saving)
        viewModelScope.launch {
            val status = try {
                save(calibration)
                CalibrationSaveStatus.Saved
            } catch (_: IOException) {
                CalibrationSaveStatus.Failed
            }
            mutableState.value = current.copy(saveStatus = status)
        }
    }

    fun reset() {
        if (mutableState.value.saveStatus == CalibrationSaveStatus.Saving) return
        cancelMeasurement()
        mutableState.value = EnvironmentUiState()
    }
}
