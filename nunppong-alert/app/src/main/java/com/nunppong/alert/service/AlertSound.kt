package com.nunppong.alert.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper
import com.nunppong.alert.core.Stage

/**
 * 선택 기능: 단계가 올라갈 때와 과속이 시작될 때만 짧게 말하거나 '삐' 소리를 낸다 (기본 꺼짐).
 * 말은 미리 녹음해 앱에 넣은 파일(res/raw/voice_*.mp3)이라 폰 설정과 상관없이 똑같이 들린다.
 * 같은 단계에서는 반복하지 않는다. 음악은 잠깐 작아졌다가 돌아온다.
 */
class AlertSound(private val ctx: Context) {
    companion object {
        /** 1=2단계, 2=3단계, 3=과속 시작 → res/raw 파일 이름 */
        val CLIPS = listOf(
            listOf("voice_s2_a", "voice_s2_b", "voice_s2_c"),
            listOf("voice_s3_a", "voice_s3_b", "voice_s3_c"),
            listOf("voice_ov_a", "voice_ov_b", "voice_ov_c"),
        )
    }

    private var lastStage = Stage.HIDDEN
    private var lastOver = false
    private val handler = Handler(Looper.getMainLooper())
    private var lastClip = HashMap<Int, String>()

    /** 매 위치 갱신마다 부른다. enabled 가 꺼져 있어도 상태는 따라가야 켜는 순간 갑자기 울리지 않는다. */
    fun update(stage: Stage, overspeed: Boolean, enabled: Boolean, voice: Boolean = true) {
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
        if (voice && playClip(level)) return
        beep(level)
    }

    private fun attrs(contentType: Int) = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
        .setContentType(contentType)
        .build()

    private fun requestFocus(am: AudioManager): AudioFocusRequest {
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(attrs(AudioAttributes.CONTENT_TYPE_SPEECH)).build()
        am.requestAudioFocus(req)
        return req
    }

    /** 같은 단계에서 방금 한 말은 피해서 번갈아 말한다. 파일이 없거나 재생이 안 되면 false → '삐'로 대신 */
    private fun playClip(level: Int): Boolean {
        return try {
            val names = CLIPS[level - 1]
            val pick = (names - (lastClip[level] ?: "")).random()
            lastClip[level] = pick
            val id = ctx.resources.getIdentifier(pick, "raw", ctx.packageName)
            if (id == 0) return false
            val am = ctx.getSystemService(AudioManager::class.java)
            val req = requestFocus(am)
            val afd = ctx.resources.openRawResourceFd(id)
            val mp = MediaPlayer()
            mp.setAudioAttributes(attrs(AudioAttributes.CONTENT_TYPE_SPEECH))
            mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            afd.close()
            mp.setVolume(1f, 1f)
            mp.setOnCompletionListener {
                it.release()
                try { am.abandonAudioFocusRequest(req) } catch (_: Exception) {}
            }
            mp.setOnErrorListener { p, _, _ ->
                p.release()
                try { am.abandonAudioFocusRequest(req) } catch (_: Exception) {}
                true
            }
            mp.prepare()
            mp.start()
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun beep(beeps: Int) {
        try {
            val am = ctx.getSystemService(AudioManager::class.java)
            val req = requestFocus(am)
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

    fun shutdown() {
        handler.removeCallbacksAndMessages(null)
    }
}
