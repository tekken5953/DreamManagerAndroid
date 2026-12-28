package app.sleepmanager.ui.session

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import app.sleepmanager.data.ClipStorage
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal data class ClipPlaybackState(
    val name: String? = null,
    val playing: Boolean = false,
    val position: Int = 0,
    val duration: Int = 0,
    val failed: Boolean = false,
    val deleting: String? = null,
) {
    fun actionFor(fileName: String, allowed: Boolean): ClipAction = when {
        !allowed || deleting != null -> ClipAction.BLOCKED
        name != fileName -> ClipAction.OPEN
        playing -> ClipAction.PAUSE
        else -> ClipAction.RESUME
    }
}

internal enum class ClipAction { BLOCKED, OPEN, PAUSE, RESUME }

internal class ClipPlayback(
    context: Context,
    private val scope: CoroutineScope,
    private val storage: ClipStorage,
    private val allowed: () -> Boolean,
) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        .setAudioAttributes(attributes)
        .setOnAudioFocusChangeListener { if (it < 0) stop() }.build()
    private val mutable = MutableStateFlow(ClipPlaybackState())
    val state = mutable.asStateFlow()
    private var player: MediaPlayer? = null
    private var ticker: Job? = null

    fun toggle(item: ClipItem) {
        val action = state.value.actionFor(item.clip.fileName, allowed())
        if (action == ClipAction.BLOCKED) return
        if (action == ClipAction.PAUSE || action == ClipAction.RESUME) {
            attempt {
                val media = requireNotNull(player)
                if (action == ClipAction.PAUSE) {
                    media.pause()
                    audio.abandonAudioFocusRequest(focus)
                } else {
                    check(audio.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
                    media.start()
                }
                mutable.value = state.value.copy(playing = media.isPlaying)
            }
            return
        }
        stop()
        attempt {
            val file = requireNotNull(storage.playableFile(item.clip))
            val media = MediaPlayer()
            player = media
            media.setAudioAttributes(attributes)
            media.setDataSource(file.path)
            media.setOnCompletionListener { if (player === it) stop() }
            media.setOnErrorListener { source, _, _ ->
                if (player === source) fail()
                true
            }
            media.prepare()
            check(audio.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
            media.start()
            mutable.value = ClipPlaybackState(item.clip.fileName, true, 0, media.duration)
            ticker = scope.launch {
                while (isActive) {
                    delay(200)
                    if (!allowed()) { stop(); break }
                    attempt { mutable.value = state.value.copy(position = media.currentPosition) }
                }
            }
        }
    }

    fun seek(position: Int) {
        if (!allowed()) { stop(); return }
        attempt {
            player?.seekTo(position.coerceIn(0, state.value.duration))
            mutable.value = state.value.copy(position = position.coerceIn(0, state.value.duration))
        }
    }

    fun delete(item: ClipItem) {
        if (!allowed() || state.value.deleting != null) return
        stop()
        mutable.value = state.value.copy(deleting = item.clip.fileName)
        scope.launch {
            try {
                storage.deleteClip(item.clip.sessionId, item.clip.fileName)
                mutable.value = ClipPlaybackState()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                fail()
            }
        }
    }

    fun stop() {
        ticker?.cancel()
        ticker = null
        player?.release()
        player = null
        audio.abandonAudioFocusRequest(focus)
        mutable.value = ClipPlaybackState(deleting = state.value.deleting)
    }

    private fun fail() {
        stop()
        mutable.value = ClipPlaybackState(failed = true)
    }

    private inline fun attempt(action: () -> Unit) {
        try { action() } catch (_: Exception) { fail() }
    }
}
