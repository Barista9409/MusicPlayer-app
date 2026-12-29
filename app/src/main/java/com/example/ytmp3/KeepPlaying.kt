package com.example.ytmp3

import android.content.Context
import android.content.SharedPreferences
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.RequiresApi
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer

/**
 * 設定「ほかのアプリが音を使っても止めない」(最初はオフ)。
 * ゲームは BGM がオフでも「音を使う」と宣言することが多く、ふつうはそこで再生が止まる。
 * オンの時は、この宣言(音声フォーカス)のやり取りに加わらないので止まらない。
 * その代わり電話でも止まらなくなるため、通話中かどうかを自分で見て止める([CallWatch])。
 * 通話の始まりを知る仕組みが Android 12 からなので、それより古い端末では使えない
 */
object KeepPlaying {
    const val KEY = "keep_playing_over_apps"
    val supported get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    private fun p(c: Context) = c.getSharedPreferences("settings", Context.MODE_PRIVATE)
    fun isOn(c: Context) = supported && p(c).getBoolean(KEY, false)
    fun setOn(c: Context, on: Boolean) = p(c).edit().putBoolean(KEY, on).apply()

    /** 再生側につなぐ。設定を変えたらすぐ反映する。外す時は [Link.release] */
    fun attach(c: Context, player: ExoPlayer, onWaitEnd: () -> Unit): Link = Link(c, player, onWaitEnd)

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    class Link internal constructor(private val c: Context, private val player: ExoPlayer, private val onWaitEnd: () -> Unit) {
        private var watch: CallWatch? = null
        /** 通話が終わるのを待っている(終わったら再開する)。この間はサービスを止めさせない */
        val waitingCall get() = watch?.paused == true
        // SharedPreferences は聞き手を弱くしか持たないので、ここで持っておく
        private val onPref = SharedPreferences.OnSharedPreferenceChangeListener { _, key -> if (key == KEY) apply() }

        init {
            p(c).registerOnSharedPreferenceChangeListener(onPref)
            if (isOn(c)) apply()
        }

        private fun apply() {
            val on = isOn(c)
            player.setAudioAttributes(player.audioAttributes, /* handleAudioFocus = */ !on)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                watch?.let { it.forget(); it.release() }
                watch = if (on) CallWatch(c, player, onWaitEnd) else null
            }
        }

        /** 通話が終わっても再開しない(アラームを止めた時など) */
        fun forgetCall() { watch?.forget() }

        fun release() {
            p(c).unregisterOnSharedPreferenceChangeListener(onPref)
            watch?.release()
            watch = null
        }
    }

    /** 着信・通話(LINE などの通話も)の間は止めて、終わったら続きから */
    @RequiresApi(Build.VERSION_CODES.S)
    private class CallWatch(c: Context, private val player: ExoPlayer, private val onWaitEnd: () -> Unit) {
        private val am = c.getSystemService(AudioManager::class.java)
        private val handler = Handler(Looper.getMainLooper())
        /** 通話のために止めた(終わったら再開する) */
        var paused = false
            private set
        /** 止めた時におやすみタイマーが動いていた(通話中に時間が来たら再開しない) */
        private var timerWasOn = false
        private val resume = Runnable {
            if (!paused || inCall(am.mode)) return@Runnable
            if (timerWasOn && SleepTimer.state.value == SleepTimer.State.Off) { forget(); return@Runnable }
            paused = false
            ErrorLog.add("再開", "通話が終わったので再開")
            player.play()
        }
        // 通話中に自分で再生を押した時は、それに任せる
        private val onPlay = object : Player.Listener {
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) { if (playWhenReady) paused = false }
        }
        private val onMode = AudioManager.OnModeChangedListener { mode -> changed(mode) }

        init {
            player.addListener(onPlay)
            am.addOnModeChangedListener(c.mainExecutor, onMode)
            changed(am.mode)
        }

        private fun changed(mode: Int) {
            handler.removeCallbacks(resume)
            if (!inCall(mode)) {
                // 着信 → 通話の切り替わりで一瞬だけふつうに戻ることがあるので、少し待ってから
                if (paused) handler.postDelayed(resume, 1_500)
            } else if (player.playWhenReady) {
                // 止める前に立てる(止めたことが伝わった時に、サービスを「再生中」の扱いのままにするため)
                paused = true
                player.pause()
                timerWasOn = SleepTimer.state.value != SleepTimer.State.Off
                ErrorLog.add("一時停止", "${modeName(mode)}のため一時停止")
            }
        }

        fun forget() {
            if (!paused) return
            paused = false
            onWaitEnd()
        }

        fun release() {
            handler.removeCallbacks(resume)
            am.removeOnModeChangedListener(onMode)
            player.removeListener(onPlay)
        }
    }

    /** 何のために止めたか(記録用。電話かアプリの通話かを見分ける) */
    fun modeName(mode: Int) = when (mode) {
        AudioManager.MODE_RINGTONE -> "着信"
        AudioManager.MODE_IN_CALL -> "電話の通話"
        AudioManager.MODE_IN_COMMUNICATION -> "アプリの通話(LINE・ゲームのボイスチャットなど)"
        else -> "着信の確認"
    }

    /** 着信中・通話中か */
    fun inCall(mode: Int) = mode == AudioManager.MODE_RINGTONE || mode == AudioManager.MODE_IN_CALL ||
        mode == AudioManager.MODE_IN_COMMUNICATION || mode == AudioManager.MODE_CALL_SCREENING
}
