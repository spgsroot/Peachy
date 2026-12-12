package ru.spgsroot.peachy.playback.player

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import ru.spgsroot.peachy.domain.dsp.AudioAnalyzer
import ru.spgsroot.peachy.domain.dsp.HapticInputRouter
import ru.spgsroot.peachy.domain.dsp.HapticSource
import ru.spgsroot.peachy.domain.model.Video
import javax.inject.Inject
import javax.inject.Singleton

@UnstableApi
@Singleton
class ExoPlayerWrapper @Inject constructor(
    @ApplicationContext private val context: Context,
    private val audioAnalyzer: AudioAnalyzer,
    private val hapticInputRouter: HapticInputRouter
) : Player.Listener {
    private val _state = MutableStateFlow<PlayerState>(PlayerState.Idle)
    val state: StateFlow<PlayerState> = _state

    private var currentVideoId: Long? = null

    private val memory = PlaybackMemory()

    // Media3 calls are confined to the main looper. A service can end while this singleton
    // outlives it: a released player (and its audio processor) must never be reused.
    private var activePlayer: ExoPlayer? = null
    private val player: ExoPlayer
        get() = activePlayer ?: createPlayer().also { activePlayer = it }

    private fun createPlayer(): ExoPlayer {
        val processor = DspAudioProcessor(audioAnalyzer, hapticInputRouter)
        return ExoPlayer.Builder(context)
            .setRenderersFactory(DspRenderersFactory(context, processor))
            .build()
            .apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                        .setUsage(C.USAGE_MEDIA)
                        .build(),
                    true
                )
                addListener(this@ExoPlayerWrapper)
            }
    }

    /**
     * Starts [video], resuming from where it was left. The video that was playing is remembered
     * first. A video left paused comes back paused when [restorePause] is set; otherwise it plays.
     */
    fun play(video: Video, restorePause: Boolean = true) {
        val leaving = currentVideoId
        if (leaving != null && leaving != video.id) {
            if (player.playbackState == Player.STATE_ENDED) memory.forget(leaving)
            else memory.remember(leaving, player.currentPosition, player.duration, player.playWhenReady)
        }
        currentVideoId = video.id
        val snapshot = memory.recall(video.id)
        val playing = snapshot?.playing != false || !restorePause

        player.setMediaItem(MediaItem.fromUri(video.filePath), snapshot?.positionMs ?: 0L)
        player.prepare()
        if (playing) {
            hapticInputRouter.acquire(HapticSource.PLAYER)
            player.play()
            _state.value = PlayerState.Playing(video)
        } else {
            hapticInputRouter.release(HapticSource.PLAYER)
            player.pause()
            _state.value = PlayerState.Paused(video, snapshot?.positionMs ?: 0L)
        }
    }

    fun pause() {
        player.pause()
        hapticInputRouter.release(HapticSource.PLAYER)
        val currentState = _state.value
        if (currentState is PlayerState.Playing) {
            _state.value = PlayerState.Paused(currentState.video, player.currentPosition)
        }
    }

    fun resume() {
        hapticInputRouter.acquire(HapticSource.PLAYER)
        player.play()
        val currentState = _state.value
        if (currentState is PlayerState.Paused) {
            _state.value = PlayerState.Playing(currentState.video)
        }
    }

    fun seekTo(positionMs: Long) {
        player.seekTo(positionMs)
    }

    fun setSpeed(speed: Float) {
        player.setPlaybackSpeed(speed)
    }

    fun release() {
        val releasing = activePlayer ?: return
        currentVideoId?.let { id ->
            if (releasing.playbackState != Player.STATE_ENDED) {
                memory.remember(id, releasing.currentPosition, releasing.duration, releasing.playWhenReady)
            }
        }
        currentVideoId = null
        activePlayer = null
        releasing.removeListener(this)
        releasing.release()
        hapticInputRouter.release(HapticSource.PLAYER)
        _state.value = PlayerState.Idle
    }

    fun getPlayer(): Player = player

    fun play() {
        hapticInputRouter.acquire(HapticSource.PLAYER)
        player.play()
        val currentState = _state.value
        if (currentState is PlayerState.Paused) {
            _state.value = PlayerState.Playing(currentState.video)
        }
    }

    fun getCurrentPosition(): Long = player.currentPosition

    override fun onPlayerError(error: PlaybackException) {
        val errorMessage = when (error.errorCode) {
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> "Network error"
            PlaybackException.ERROR_CODE_DECODING_FAILED -> "Video format not supported"
            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND -> "File not found"
            else -> "Playback error: ${error.message}"
        }
        hapticInputRouter.release(HapticSource.PLAYER)
        _state.value = PlayerState.Error(errorMessage)
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        if (playbackState == Player.STATE_ENDED) {
            hapticInputRouter.release(HapticSource.PLAYER)
            _state.value = PlayerState.Idle
        }
    }
}
