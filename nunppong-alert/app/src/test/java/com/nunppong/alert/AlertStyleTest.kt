package com.nunppong.alert

import com.nunppong.alert.core.AlertStyle
import com.nunppong.alert.core.AlertStyle.Phase
import com.nunppong.alert.core.Stage
import com.nunppong.alert.core.SunCalc
import org.junit.Assert.*
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class AlertStyleTest {
    @Test fun neverBlinksFasterThanTwoHz() {
        Stage.values().forEach { assertTrue(AlertStyle.hz(it) <= 2.0) }
    }

    @Test fun stageThresholds() {
        // 범위 1km 기준: 850m 안 2단계, 500m 안 3단계 (3단계는 범위의 60%, 최대 500m)
        assertEquals(Stage.HIDDEN, AlertStyle.stageForDistance(1001.0))
        assertEquals(Stage.S1, AlertStyle.stageForDistance(1000.0))
        assertEquals(Stage.S1, AlertStyle.stageForDistance(851.0))
        assertEquals(Stage.S2, AlertStyle.stageForDistance(850.0))
        assertEquals(Stage.S2, AlertStyle.stageForDistance(501.0))
        assertEquals(Stage.S3, AlertStyle.stageForDistance(500.0))
        // 범위 500m(60km/h): 3단계는 300m(약 18초 전)부터
        assertEquals(Stage.S2, AlertStyle.stageForDistance(301.0, 500.0))
        assertEquals(Stage.S3, AlertStyle.stageForDistance(300.0, 500.0))
        assertEquals(Stage.S3, AlertStyle.stageForDistance(0.0))
        assertEquals(Stage.HIDDEN, AlertStyle.stageForDistance(-1.0))
    }

    @Test fun phases() {
        assertEquals(Phase.YELLOW, AlertStyle.phase(Stage.S1, 0))
        assertEquals(Phase.OFF, AlertStyle.phase(Stage.S1, 600))
        assertEquals(Phase.YELLOW, AlertStyle.phase(Stage.S2, 0))
        assertEquals(Phase.RED, AlertStyle.phase(Stage.S2, 400))
        assertEquals(Phase.RED, AlertStyle.phase(Stage.S3, 0))
        assertEquals(Phase.OFF, AlertStyle.phase(Stage.S3, 300))
        assertEquals(Phase.OFF, AlertStyle.phase(Stage.HIDDEN, 0))
    }

    @Test fun widths() {
        assertEquals(10f, AlertStyle.widthDp(Stage.S3, false), 0f)
        assertEquals(30f, AlertStyle.widthDp(Stage.S3, true), 0f)
        assertEquals(10f, AlertStyle.widthDp(Stage.S2, true), 0f)
    }

    @Test fun sunSeoul() {
        val z = ZoneId.of("Asia/Seoul")
        val noon = ZonedDateTime.of(2026, 6, 21, 12, 0, 0, 0, z).toInstant().toEpochMilli()
        val midnight = ZonedDateTime.of(2026, 6, 21, 0, 0, 0, 0, z).toInstant().toEpochMilli()
        assertFalse(SunCalc.isNight(37.5665, 126.978, noon))
        assertTrue(SunCalc.isNight(37.5665, 126.978, midnight))
        assertTrue(SunCalc.solarElevationDeg(37.5665, 126.978, noon) > 60)
    }
}
