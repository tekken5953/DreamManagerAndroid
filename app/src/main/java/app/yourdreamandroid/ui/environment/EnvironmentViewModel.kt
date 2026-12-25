package app.yourdreamandroid.ui.environment

import android.Manifest
import androidx.annotation.RequiresPermission
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.yourdreamandroid.audio.PCM_FRAMES_PER_SECOND
import app.yourdreamandroid.audio.PcmCapture
import app.yourdreamandroid.domain.calibration.Calibration
import app.yourdreamandroid.domain.calibration.CalibrationFrame
import app.yourdreamandroid.domain.calibration.CalibrationProblem
import app.yourdreamandroid.domain.calibration.StageAnalysis
import app.yourdreamandroid.domain.calibration.SplReference
import app.yourdreamandroid.domain.calibration.analyzeStage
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

internal class EnvironmentViewModel(
    private val levels: (() -> Flow<CalibrationFrame>)? = null,
) : ViewModel() {
    private val capture = PcmCapture()
    private val mutableState = MutableStateFlow(EnvironmentUiState())
    val state = mutableState.asStateFlow()
    private var measurement: Job? = null

    fun prepareInputCheck() {
        val current = mutableState.value
        if (current.stage != EnvironmentStage.Quiet || measurement?.isCompleted == false ||
            current.reading is EnvironmentReading.Measured || current.reading is EnvironmentReading.Measuring
        ) return
        mutableState.value = current.copy(reading = EnvironmentReading.InputCheckReady)
    }

    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    fun measure(inputCheck: Boolean = false) {
        val current = mutableState.value
        // 취소된 수집도 마이크 해제가 끝날 때까지 다시 시작하지 않는다.
        val stage = current.stage ?: return
        if (measurement?.isCompleted == false) return
        if (inputCheck && (stage != EnvironmentStage.Quiet || current.reading != EnvironmentReading.InputCheckReady)) return
        if (!inputCheck && current.reading == EnvironmentReading.InputCheckReady) return

        // 손뼉 반응은 3초 동안 확인하고 환경 측정은 10초 분량을 모은다.
        val seconds = if (inputCheck) 3 else 10
        val total = seconds * PCM_FRAMES_PER_SECOND
        mutableState.value = current.copy(reading = EnvironmentReading.Measuring(inputCheck, 0, total))
        measurement = viewModelScope.launch {
            val reading = try {
                val samples = withTimeout((seconds + 5) * 1_000L) {
                    var frames = 0
                    val source = levels?.invoke() ?: capture.frames().map { frame ->
                        CalibrationFrame(
                            frame.dbfs,
                            frame.samples.size,
                            frame.samples.count { it == Short.MIN_VALUE || it == Short.MAX_VALUE },
                            frame.inputRoute,
                        )
                    }
                    collectEnvironmentLevels(source, total) {
                        frames++
                        mutableState.value = current.copy(
                            reading = EnvironmentReading.Measuring(inputCheck, frames, total),
                        )
                    }
                }
                when {
                    samples.all { it.dbfs <= -120.0 } -> EnvironmentReading.NoInput
                    // 반응 확인에서 읽은 음량은 환경 측정 결과에 넣지 않는다.
                    inputCheck -> EnvironmentReading.InputChecked(samples.maxOf { it.dbfs })
                    else -> when (val analysis = analyzeStage(samples, stage == EnvironmentStage.Bedtime)) {
                        is StageAnalysis.Invalid -> EnvironmentReading.Invalid(analysis)
                        is StageAnalysis.Valid -> {
                            val priorRoute = current.accepted.values.firstOrNull()?.inputRoute
                            if (priorRoute != null && priorRoute != analysis.inputRoute) {
                                EnvironmentReading.Invalid(
                                    StageAnalysis.Invalid(CalibrationProblem.InputChanged, analysis.summary),
                                )
                            } else {
                                EnvironmentReading.Measured(analysis)
                            }
                        }
                    }
                }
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
            mutableState.value = current.copy(reading = reading)
        }
    }

    fun advance(skip: Boolean = false) {
        val current = mutableState.value
        val stage = current.stage ?: return
        if (current.reading is EnvironmentReading.Measuring) return
        if (skip && stage != EnvironmentStage.Equipment) return
        // 다음 단계로 넘어가기 전에 재측정하면 이전 결과는 확정되지 않는다.
        val accepted = if (skip) {
            current.accepted
        } else {
            val measured = current.reading as? EnvironmentReading.Measured ?: return
            current.accepted + (stage to measured.analysis)
        }
        mutableState.value = EnvironmentUiState(
            stage = EnvironmentStage.entries.getOrNull(stage.ordinal + 1),
            accepted = accepted,
        )
    }

    fun cancelMeasurement() {
        measurement?.cancel()
        val current = mutableState.value
        if (current.reading is EnvironmentReading.Measuring || current.reading == EnvironmentReading.InputCheckReady ||
            current.reading == EnvironmentReading.InputCheckCancelling
        ) {
            mutableState.value = current.copy(reading = EnvironmentReading.Ready)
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
            // 마이크가 해제된 뒤에 원형 버튼을 다시 활성화한다.
            active.join()
            if (mutableState.value.reading == EnvironmentReading.InputCheckCancelling) {
                mutableState.value = current.copy(reading = EnvironmentReading.InputCheckReady)
            }
        }
    }

    fun saveCalibration(save: suspend (Calibration) -> Unit, referenceSplDb: Double? = null) {
        val current = mutableState.value
        if (current.stage != null || current.saveStatus == CalibrationSaveStatus.Saving ||
            current.saveStatus == CalibrationSaveStatus.Saved
        ) return
        val proposal = current.proposal ?: return
        val reference = referenceSplDb?.let {
            val median = current.accepted[EnvironmentStage.Bedtime]?.summary?.medianDbfs ?: return
            SplReference.from(median, it) ?: return
        }
        val calibration = Calibration.from(proposal.p90Dbfs, proposal.inputRoute, reference) ?: return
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
