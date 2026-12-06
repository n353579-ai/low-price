package com.nunppong.alert

import com.nunppong.alert.core.DataUpdater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest

class DataVersionTest {
    /** cameras.grid.txt 를 바꾸고 tools/stamp_data.py 를 안 돌리면 여기서 걸린다 (앱이 최신 여부를 이 값으로 판단) */
    @Test
    fun dataVersionMatchesGrid() {
        val grid = File("src/main/assets/cameras.grid.txt")
        val md = MessageDigest.getInstance("SHA-256")
        grid.inputStream().use { s ->
            val buf = ByteArray(1 shl 20)
            while (true) {
                val n = s.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        val sha = md.digest().joinToString("") { "%02x".format(it) }
        val stamped = File("src/main/assets/data_version.txt").readText().trim()
        assertEquals("python tools/stamp_data.py 를 실행하세요", sha, stamped)
    }

    @Test
    fun acceptRules() {
        assertTrue(DataUpdater.acceptable(31000, 30925))
        assertTrue(DataUpdater.acceptable(28000, 30925))   // 90% 이상
        assertFalse(DataUpdater.acceptable(20000, 30925))  // 너무 줄면 거부
        assertFalse(DataUpdater.acceptable(0, 30925))
    }
}
