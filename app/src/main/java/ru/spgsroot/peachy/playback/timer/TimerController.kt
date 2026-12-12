package ru.spgsroot.peachy.playback.timer

import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import ru.spgsroot.peachy.playback.player.ExoPlayerWrapper
import ru.spgsroot.peachy.playback.queue.PlaylistManager
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TimerController @OptIn(UnstableApi::class)
@Inject constructor(
    private val playlistManager: PlaylistManager,
    private val exoPlayerWrapper: ExoPlayerWrapper
) {
    private var timerJob: Job? = null
    private var fullVideoListener: Player.Listener? = null

    fun start(scope: CoroutineScope, timerMs: Long) {
        stop()
        if (timerMs >= 300_000L || timerMs <= 0) {
            startFullVideoMode()
        } else {
            startFixedTimerMode(scope, timerMs)
        }
    }

    @OptIn(UnstableApi::class)
    fun stop() {
        timerJob?.cancel()
        timerJob = null

        fullVideoListener?.let {
            exoPlayerWrapper.getPlayer().removeListener(it)
            fullVideoListener = null
        }
    }

    private fun startFixedTimerMode(scope: CoroutineScope, timerMs: Long) {
        timerJob = scope.launch {
            while (isActive) {
                delay(timerMs)
                playNext()
            }
        }
    }

    @OptIn(UnstableApi::class)
    private fun startFullVideoMode() {
        val player = exoPlayerWrapper.getPlayer()

        val listener = object : Player.Listener {
            // The queue is ours, not Media3's: setMediaItem loads only one video, so
            // reaching its end never generates an automatic media-item transition.
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED && player.playWhenReady) {
                    playNext()
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    playNext()
                }
            }
        }

        fullVideoListener = listener
        player.addListener(listener)
    }

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    private fun playNext() {
        val nextVideo = playlistManager.next()
        if (nextVideo != null) {
            exoPlayerWrapper.play(nextVideo, restorePause = false)
        }
    }
}
