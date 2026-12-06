package com.nunppong.alert.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper
import com.nunppong.alert.core.Stage

/**
 * 선택 기능: 단계가 올라갈 때와 과속이 시작될 때만 짧게 '삐' 소리를 낸다 (기본 꺼짐).
 * 같은 단계에서는 반복하지 않는다. 음악은 잠깐 작아졌다가 돌아온다.
 */
class AlertSound(private val ctx: Context) {
    private var lastStage = Stage.HIDDEN
    private var lastOver = false
    private val handler = Handler(Looper.getMainLooper())
    private var focus: AudioFocusRequest? = null

    /** 매 위치 갱신마다 부른다. enabled 가 꺼져 있어도 상태는 따라가야 켜는 순간 갑자기 울리지 않는다. */
    fun update(stage: Stage, overspeed: Boolean, enabled: Boolean) {
        val rose = stage.ordinal > lastStage.ordinal
        val overStart = overspeed && !lastOver
        lastStage = stage
        lastOver = overspeed
        if (!enabled) return
        when {
            overStart && stage != Stage.HIDDEN -> play(3)
            rose && stage == Stage.S3 -> play(2)
            rose && stage == Stage.S2 -> play(1)
        }
    }

    private fun play(beeps: Int) {
        try {
            val am = ctx.getSystemService(AudioManager::class.java)
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(attrs).build()
            am.requestAudioFocus(req)
            focus = req
            val tg = ToneGenerator(AudioManager.STREAM_MUSIC, 85)
            for (i in 0 until beeps) {
                handler.postDelayed({ tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 150) }, i * 260L)
            }
            handler.postDelayed({
                tg.release()
                try { am.abandonAudioFocusRequest(req) } catch (_: Exception) {}
            }, beeps * 260L + 600L)
        } catch (_: Exception) {
            // 소리는 부가 기능: 실패해도 화면 알림에는 영향 없음
        }
    }
}
