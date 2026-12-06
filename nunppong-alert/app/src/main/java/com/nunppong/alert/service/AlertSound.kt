package com.nunppong.alert.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import java.util.Locale
import com.nunppong.alert.core.Stage

/**
 * 선택 기능: 단계가 올라갈 때와 과속이 시작될 때만 짧게 '삐' 소리를 낸다 (기본 꺼짐).
 * 같은 단계에서는 반복하지 않는다. 음악은 잠깐 작아졌다가 돌아온다.
 */
class AlertSound(private val ctx: Context) {
    companion object {
        /** 1=2단계, 2=3단계, 3=과속 시작 */
        val PHRASES = listOf(
            listOf("앞에 단속 카메라 있어요", "슬슬 속도 줄여볼까요", "단속 구간이에요, 조심해요"),
            listOf("딱지 뗄래?", "카메라 코앞이에요, 천천히", "지갑 지키자, 브레이크"),
            listOf("돈 내고 싶구나?", "속도 줄여요, 딱지 날아와요", "과속이에요! 브레이크!"),
        )
    }

    private var lastStage = Stage.HIDDEN
    private var lastOver = false
    private val handler = Handler(Looper.getMainLooper())
    private var focus: AudioFocusRequest? = null

    /** 매 위치 갱신마다 부른다. enabled 가 꺼져 있어도 상태는 따라가야 켜는 순간 갑자기 울리지 않는다. */
    fun update(stage: Stage, overspeed: Boolean, enabled: Boolean, voice: Boolean = false) {
        val rose = stage.ordinal > lastStage.ordinal
        val overStart = overspeed && !lastOver
        lastStage = stage
        lastOver = overspeed
        if (!enabled) return
        val level = when {
            overStart && stage != Stage.HIDDEN -> 3
            rose && stage == Stage.S3 -> 2
            rose && stage == Stage.S2 -> 1
            else -> 0
        }
        if (level == 0) return
        if (voice && speak(PHRASES[level - 1].random())) return
        play(level)
    }

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var ttsFailed = false

    /** 말하기. 준비 안 됐거나 한국어가 없으면 false 를 돌려줘서 '삐'로 대신한다. */
    private fun speak(text: String): Boolean {
        if (ttsFailed) return false
        if (tts == null) {
            tts = TextToSpeech(ctx.applicationContext) { status ->
                val t = tts
                if (status == TextToSpeech.SUCCESS && t != null) {
                    val r = t.setLanguage(Locale.KOREAN)
                    if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) ttsFailed = true
                    else {
                        t.setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
                        )
                        t.setSpeechRate(1.1f)
                        ttsReady = true
                    }
                } else ttsFailed = true
            }
            return false // 처음 한 번은 준비 중이라 '삐'
        }
        if (!ttsReady) return false
        return try {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "alert") == TextToSpeech.SUCCESS
        } catch (_: Exception) { false }
    }

    /** 앱이 켜지고 서비스가 시작될 때 미리 준비해 두면 첫 알림부터 말한다 */
    fun warmUp() { if (tts == null && !ttsFailed) speak("") }

    fun shutdown() {
        try { tts?.shutdown() } catch (_: Exception) {}
        tts = null; ttsReady = false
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
