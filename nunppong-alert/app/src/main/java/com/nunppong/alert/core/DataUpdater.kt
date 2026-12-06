package com.nunppong.alert.core

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.GZIPInputStream

/**
 * 카메라 데이터 자동 갱신.
 * 저장소의 자동 작업이 만든 최신 데이터를 GitHub 릴리스(data-latest)에서 받아 와
 * 앱 안에 따로 보관한다. 새 APK 를 설치하지 않아도 최신 카메라 위치가 반영된다.
 *
 * 안전장치:
 *  - 받은 파일의 sha256 이 version.json 과 같아야 하고, 읽어 보아 카메라 수가 지금 것의 90% 이상이어야 교체
 *  - 교체는 임시 파일 → 이름 바꾸기로 해서 중간에 끊겨도 옛 데이터가 그대로
 *  - 실패하면 조용히 옛 데이터를 계속 쓴다 (알림 기능에는 영향 없음)
 *  - 앱을 새 버전으로 설치하면 보관본을 버리고 APK 안 데이터에서 다시 시작
 */
object DataUpdater {
    const val BASE = "https://github.com/n353579-ai/low-price/releases/download/data-latest"
    private const val FILE = "cameras.grid.txt"
    private const val MIN_INTERVAL_MS = 20L * 60 * 60 * 1000
    private const val MAX_BYTES = 40L * 1024 * 1024

    private fun sp(ctx: Context) = ctx.applicationContext.getSharedPreferences("dataupdate", Context.MODE_PRIVATE)
    fun overrideFile(ctx: Context) = File(ctx.applicationContext.filesDir, FILE)

    /** 앱을 새로 설치/업데이트했으면 보관본을 버린다 (APK 안 데이터가 더 새로울 수 있어서) */
    private fun dropIfAppUpdated(ctx: Context) {
        try {
            val t = ctx.packageManager.getPackageInfo(ctx.packageName, 0).lastUpdateTime
            val p = sp(ctx)
            if (p.getLong("apkTime", -1L) != t) {
                overrideFile(ctx).delete()
                p.edit().putLong("apkTime", t).remove("sha").remove("updated").apply()
                CameraRepository.reset()
            }
        } catch (_: Exception) {
        }
    }

    /** 지금 쓰는 데이터의 지문 (보관본이 있으면 그것, 없으면 APK 안 data_version.txt) */
    fun currentSha(ctx: Context): String {
        dropIfAppUpdated(ctx)
        val saved = sp(ctx).getString("sha", null)
        if (saved != null && overrideFile(ctx).exists()) return saved
        return try {
            ctx.applicationContext.assets.open("data_version.txt").bufferedReader().readText().trim()
        } catch (_: Exception) {
            ""
        }
    }

    fun lastUpdatedText(ctx: Context): String {
        dropIfAppUpdated(ctx)
        return sp(ctx).getString("updated", null) ?: "앱 설치 때 들어 있던 데이터"
    }

    fun lastStatus(ctx: Context): String = sp(ctx).getString("status", "") ?: ""

    private fun unmetered(ctx: Context): Boolean {
        val cm = ctx.getSystemService(ConnectivityManager::class.java) ?: return false
        val n = cm.activeNetwork ?: return false
        val c = cm.getNetworkCapabilities(n) ?: return false
        return c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            c.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    private fun online(ctx: Context): Boolean {
        val cm = ctx.getSystemService(ConnectivityManager::class.java) ?: return false
        val n = cm.activeNetwork ?: return false
        return cm.getNetworkCapabilities(n)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    }

    /**
     * 백그라운드 스레드에서 부른다. force=false 는 하루 1번 이하, Wi-Fi 같은 무제한 망에서만.
     * 반환: 사람이 읽을 결과 문장
     */
    fun check(ctx: Context, force: Boolean): String {
        val app = ctx.applicationContext
        val p = sp(app)
        dropIfAppUpdated(app)
        val now = System.currentTimeMillis()
        if (!force && now - p.getLong("checked", 0L) < MIN_INTERVAL_MS) return lastStatus(app)
        if (!(if (force) online(app) else unmetered(app))) {
            return if (force) "인터넷에 연결되어 있지 않아요" else lastStatus(app)
        }
        val result = try {
            val v = JSONObject(readText(open("$BASE/version.json")))
            val sha = v.getString("sha256")
            val updated = v.optString("updated", "")
            if (sha == currentSha(app)) "최신입니다 ($updated)" else download(app, sha, updated)
        } catch (e: Exception) {
            "확인하지 못했어요 (옛 데이터를 계속 씁니다)"
        }
        p.edit().putLong("checked", now).putString("status", result).apply()
        return result
    }

    private fun download(app: Context, sha: String, updated: String): String {
        val tmp = File(app.filesDir, "$FILE.tmp")
        try {
            val md = MessageDigest.getInstance("SHA-256")
            var total = 0L
            GZIPInputStream(open("$BASE/$FILE.gz")).use { gz ->
                tmp.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = gz.read(buf)
                        if (n < 0) break
                        total += n
                        if (total > MAX_BYTES) throw IllegalStateException("too big")
                        md.update(buf, 0, n)
                        out.write(buf, 0, n)
                    }
                }
            }
            val got = md.digest().joinToString("") { "%02x".format(it) }
            if (got != sha) return "받은 파일이 달라서 쓰지 않았어요"
            val newGrid = tmp.bufferedReader().useLines { CameraGrid.parse(it) }
            val oldCount = CameraRepository.load(app).count
            if (!acceptable(newGrid.count, oldCount)) return "새 데이터가 이상해서 쓰지 않았어요"
            val dst = overrideFile(app)
            if (!tmp.renameTo(dst)) tmp.copyTo(dst, overwrite = true)
            sp(app).edit().putString("sha", sha).putString("updated", updated.ifEmpty { "방금" }).apply()
            CameraRepository.reset()
            return "새 데이터로 바꿨어요 (${newGrid.count}곳). 다음 주행부터 적용돼요"
        } finally {
            tmp.delete()
        }
    }

    /** 새 데이터가 지금 것의 90% 이상이고 비어 있지 않을 때만 교체 */
    fun acceptable(newCount: Int, oldCount: Int): Boolean = newCount > 0 && newCount * 10 >= oldCount * 9

    private fun open(url: String): InputStream {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 30_000
        c.instanceFollowRedirects = true
        c.setRequestProperty("User-Agent", "camera-alert-data/1")
        if (c.responseCode != 200) throw IllegalStateException("http ${c.responseCode}")
        return c.inputStream
    }

    private fun readText(s: InputStream): String = s.bufferedReader().use { it.readText() }
}
