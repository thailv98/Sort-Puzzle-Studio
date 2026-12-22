package com.sortpuzzle.studio.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import android.util.Log
import androidx.annotation.RawRes
import com.sortpuzzle.studio.R
import com.sortpuzzle.studio.data.Settings

enum class Sfx(@param:RawRes val res: Int) {
    TAP(R.raw.sfx_tap), PICK(R.raw.sfx_pick), DROP(R.raw.sfx_drop), ERROR(R.raw.sfx_error),
    COMPLETE(R.raw.sfx_complete), UNLOCK(R.raw.sfx_unlock), COIN(R.raw.sfx_coin), STAR(R.raw.sfx_star),
    SHUFFLE(R.raw.sfx_shuffle), WIN(R.raw.sfx_win),
}

enum class Track(@param:RawRes val res: Int) { MENU(R.raw.music_menu), GAME(R.raw.music_game) }

/** Sound effects and looping music. Main thread only. Audio problems never reach the player. */
class SoundManager(private val context: Context) {
    private var settings = Settings(sound = false, music = false)
    private var foreground = false
    private var track = Track.MENU
    private var player: MediaPlayer? = null
    private var playingTrack: Track? = null
    private var hasFocus = false

    private val audio = context.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    private val loaded = mutableSetOf<Int>()
    private val pool = SoundPool.Builder().setMaxStreams(5).setAudioAttributes(attributes).build().apply {
        setOnLoadCompleteListener { _, id, status -> if (status == 0) loaded += id }
    }
    private val soundIds = Sfx.entries.associateWith { pool.load(context, it.res, 1) }

    private val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attributes)
        .setOnAudioFocusChangeListener { change ->
            hasFocus = change == AudioManager.AUDIOFOCUS_GAIN
            // Asking again right after a loss would fight the app that took over.
            if (hasFocus) updateMusic() else player?.runCatching { pause() }
        }
        .build()

    fun play(sfx: Sfx, rate: Float = 1f) {
        val id = soundIds.getValue(sfx)
        if (settings.sound && id in loaded) pool.play(id, 1f, 1f, 1, 0, rate)
    }

    fun applySettings(settings: Settings) {
        this.settings = settings
        updateMusic()
    }

    fun setTrack(track: Track) {
        this.track = track
        updateMusic()
    }

    fun onForeground() {
        foreground = true
        updateMusic()
    }

    fun onBackground() {
        foreground = false
        updateMusic()
    }

    private fun updateMusic() {
        if (!foreground || !settings.music) {
            release()
            return
        }
        if (!hasFocus) {
            hasFocus = audio.requestAudioFocus(focusRequest) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            if (!hasFocus) return
        }
        if (playingTrack != track) {
            player?.release()
            player = MediaPlayer.create(context, track.res, attributes, audio.generateAudioSessionId())
                ?.apply { isLooping = true; setVolume(MUSIC_VOLUME, MUSIC_VOLUME) }
            playingTrack = track.takeIf { player != null }
        }
        runCatching { player?.start() }.onFailure { Log.w("Sound", "Music did not start", it) }
    }

    private fun release() {
        player?.release()
        player = null
        playingTrack = null
        if (hasFocus) audio.abandonAudioFocusRequest(focusRequest)
        hasFocus = false
    }

    private companion object {
        const val MUSIC_VOLUME = 0.45f
    }
}
