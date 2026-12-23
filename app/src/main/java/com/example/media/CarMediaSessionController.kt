package com.example.media

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.SystemClock
import android.view.KeyEvent
import com.example.model.MediaCommand

/**
 * Manages an Android MediaSession so steering-wheel Next / Previous / Play-Pause buttons
 * on Toyota Yaris Cross route directly to the built-in YouTube/TV player when active,
 * and yields cleanly to external apps (Spotify, YouTube app) when mirroring other apps.
 */
class CarMediaSessionController(
    context: Context,
    private val onCommand: (MediaCommand) -> Unit
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var mediaSession: MediaSession? = null
    private var isActiveSession = false

    fun setBuiltInPlayerActive(active: Boolean, title: String = "CarCast TV & YouTube") {
        if (active) {
            ensureSession()
            updateMetadata(title)
            updatePlaybackState(PlaybackState.STATE_PLAYING)
            mediaSession?.isActive = true
            isActiveSession = true
        } else if (isActiveSession) {
            updatePlaybackState(PlaybackState.STATE_PAUSED)
            mediaSession?.isActive = false
            isActiveSession = false
        }
    }

    fun updateMetadata(title: String) {
        val metadata = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, "CarCast HUD · Yaris Cross")
            .build()
        mediaSession?.setMetadata(metadata)
    }

    /**
     * Dispatches standard media key events to whichever external media app (Spotify, YouTube app,
     * Zing MP3, etc.) currently owns playback on Samsung S24 Ultra.
     */
    fun dispatchExternalMediaKey(command: MediaCommand) {
        val keyCode = when (command) {
            MediaCommand.NEXT -> KeyEvent.KEYCODE_MEDIA_NEXT
            MediaCommand.PREVIOUS -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            MediaCommand.PLAY_PAUSE -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
            MediaCommand.WEB_BACK -> return
        }
        val eventTime = SystemClock.uptimeMillis()
        val downEvent = KeyEvent(eventTime, eventTime, KeyEvent.ACTION_DOWN, keyCode, 0)
        val upEvent = KeyEvent(eventTime, eventTime + 20L, KeyEvent.ACTION_UP, keyCode, 0)
        audioManager.dispatchMediaKeyEvent(downEvent)
        audioManager.dispatchMediaKeyEvent(upEvent)
    }

    private fun ensureSession() {
        if (mediaSession != null) return
        val session = MediaSession(appContext, "CarCastHudMediaSession").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    updatePlaybackState(PlaybackState.STATE_PLAYING)
                    onCommand(MediaCommand.PLAY_PAUSE)
                }

                override fun onPause() {
                    updatePlaybackState(PlaybackState.STATE_PAUSED)
                    onCommand(MediaCommand.PLAY_PAUSE)
                }

                override fun onSkipToNext() {
                    updatePlaybackState(PlaybackState.STATE_PLAYING)
                    onCommand(MediaCommand.NEXT)
                }

                override fun onSkipToPrevious() {
                    updatePlaybackState(PlaybackState.STATE_PLAYING)
                    onCommand(MediaCommand.PREVIOUS)
                }

                override fun onMediaButtonEvent(mediaButtonIntent: Intent): Boolean {
                    val keyEvent: KeyEvent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        mediaButtonIntent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        mediaButtonIntent.getParcelableExtra(Intent.EXTRA_KEY_EVENT)
                    }
                    if (keyEvent?.action == KeyEvent.ACTION_DOWN) {
                        when (keyEvent.keyCode) {
                            KeyEvent.KEYCODE_MEDIA_NEXT -> {
                                onCommand(MediaCommand.NEXT)
                                return true
                            }
                            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                                onCommand(MediaCommand.PREVIOUS)
                                return true
                            }
                            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                            KeyEvent.KEYCODE_MEDIA_PLAY,
                            KeyEvent.KEYCODE_MEDIA_PAUSE,
                            KeyEvent.KEYCODE_HEADSETHOOK -> {
                                onCommand(MediaCommand.PLAY_PAUSE)
                                return true
                            }
                        }
                    }
                    return super.onMediaButtonEvent(mediaButtonIntent)
                }
            })
        }
        mediaSession = session
    }

    private fun updatePlaybackState(state: Int) {
        val actions = PlaybackState.ACTION_PLAY or
            PlaybackState.ACTION_PAUSE or
            PlaybackState.ACTION_PLAY_PAUSE or
            PlaybackState.ACTION_SKIP_TO_NEXT or
            PlaybackState.ACTION_SKIP_TO_PREVIOUS or
            PlaybackState.ACTION_STOP

        val playbackState = PlaybackState.Builder()
            .setActions(actions)
            .setState(state, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1.0f)
            .build()
        mediaSession?.setPlaybackState(playbackState)
    }

    fun release() {
        try {
            mediaSession?.isActive = false
            mediaSession?.release()
        } catch (_: Throwable) {
        }
        mediaSession = null
        isActiveSession = false
    }
}
