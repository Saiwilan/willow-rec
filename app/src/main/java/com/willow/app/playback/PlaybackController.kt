package com.willow.app.playback

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File

/** App-scoped single ExoPlayer shared by library inline playback and the detail screen. */
class PlaybackController(context: Context) {

    data class PlaybackState(
        val activeId: String? = null,
        val isPlaying: Boolean = false,
        val positionMs: Long = 0,
        val durationMs: Long = 0,
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val player = ExoPlayer.Builder(context.applicationContext).build()

    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state

    private var activeId: String? = null

    init {
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _state.value = _state.value.copy(isPlaying = isPlaying)
                if (isPlaying) scope.launch { trackPosition() }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    _state.value = PlaybackState()
                    activeId = null
                }
            }
        })
    }

    fun play(recordingId: String, filePath: String) {
        if (activeId == recordingId && _state.value.activeId != null) {
            player.play()
            return
        }
        activeId = recordingId
        player.setMediaItem(MediaItem.fromUri(File(filePath).toURI().toString()))
        player.prepare()
        player.play()
        _state.value = PlaybackState(activeId = recordingId, isPlaying = true)
    }

    fun toggle(recordingId: String, filePath: String) {
        if (activeId == recordingId && _state.value.activeId != null) {
            if (player.isPlaying) player.pause() else player.play()
        } else {
            play(recordingId, filePath)
        }
    }

    fun pause() {
        player.pause()
    }

    fun seekTo(positionMs: Long) {
        player.seekTo(positionMs)
        _state.value = _state.value.copy(positionMs = positionMs)
    }

    fun stopAndClear() {
        activeId = null
        player.stop()
        player.clearMediaItems()
        _state.value = PlaybackState()
    }

    private suspend fun trackPosition() {
        while (player.isPlaying) {
            _state.value = _state.value.copy(
                positionMs = player.currentPosition.coerceAtLeast(0),
                durationMs = player.duration.coerceAtLeast(0),
            )
            delay(200)
        }
    }
}
