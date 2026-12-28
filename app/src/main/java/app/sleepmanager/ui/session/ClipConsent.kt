package app.sleepmanager.ui.session

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal enum class ClipDialog { SETTINGS, FIRST_START, CONTINUE_START }

internal data class ClipChoice(
    val enabled: Boolean? = null,
    val busy: Boolean = false,
    val dialog: ClipDialog? = null,
    val failed: Boolean = false,
)

internal class ClipConsent(private val save: suspend (Boolean) -> Unit) {
    private val mutable = MutableStateFlow(ClipChoice(busy = true))
    val state = mutable.asStateFlow()

    suspend fun load(read: suspend () -> Boolean?) {
        mutable.value = try {
            ClipChoice(enabled = read())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            ClipChoice(failed = true)
        }
    }

    fun allowStart(): Boolean {
        val choice = state.value
        if (choice.busy || choice.dialog != null) return false
        if (choice.enabled != null) return true
        mutable.value = choice.copy(dialog = ClipDialog.FIRST_START)
        return false
    }

    fun settings() {
        val choice = state.value
        if (!choice.busy) mutable.value = choice.copy(dialog = ClipDialog.SETTINGS)
    }

    fun dismiss() {
        mutable.value = state.value.copy(dialog = null)
    }

    suspend fun choose(enabled: Boolean) {
        val choice = state.value
        if (choice.busy || choice.dialog !in listOf(ClipDialog.FIRST_START, ClipDialog.SETTINGS)) return
        mutable.value = choice.copy(busy = true)
        val failed = try {
            save(enabled)
            false
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            true
        }
        val resume = state.value.dialog == ClipDialog.FIRST_START && (!failed || !enabled)
        mutable.value = ClipChoice(
            enabled = if (failed) null else enabled,
            dialog = when {
                resume -> ClipDialog.CONTINUE_START
                failed -> state.value.dialog
                else -> null
            },
            failed = failed,
        )
    }
}
