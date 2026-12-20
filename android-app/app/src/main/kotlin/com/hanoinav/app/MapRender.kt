package com.hanoinav.app

import android.graphics.*
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import navcore.*
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.*

/** Tải và nhớ đệm ô bản đồ raster. Mẫu URL có {z} {x} {y} {s} {key}. */
object TileSource {
    private val cache = LruCache<String, Bitmap>(48)
    var lastError = ""

    fun urlFor(z: Int, x: Int, y: Int): String? {
        val t = Prefs.tileUrl
        if (t.contains("{key}") && Prefs.tileKey.isBlank()) { lastError = "Thiếu khóa API cho nguồn bản đồ"; return null }
        return t.replace("{z}", z.toString()).replace("{x}", x.toString()).replace("{y}", y.toString())
            .replace("{key}", Prefs.tileKey).replace("{s}", "abcd"[(x + y) and 3].toString())
    }

    /** Chặn luồng: gọi từ Dispatchers.IO. */
    fun get(z: Int, x: Int, y: Int): Bitmap? {
        val k = "${Prefs.tileUrl}|$z/$x/$y"
        cache.get(k)?.let { return it }
        val u = urlFor(z, x, y) ?: return null
        return try {
            val c = URL(u).openConnection() as HttpURLConnection
            c.connectTimeout = 6000; c.readTimeout = 8000
            c.setRequestProperty("User-Agent", "HanoiNav/1.0 (personal navigation app)")
            if (c.responseCode != 200) { lastError = "Ô bản đồ lỗi HTTP ${c.responseCode}"; null }
            else c.inputStream.use { BitmapFactory.decodeStream(it) }?.also { cache.put(k, it) }
        } catch (e: Exception) { lastError = "Ô bản đồ: ${e.message}"; null }
    }
}

/** Vẽ ảnh bản đồ heading-up cho band: nền ô bản đồ, tuyến xanh, mũi tên vị trí, biển tốc độ. */
object MapRenderer {
    const val W = 184
    const val H = 264
    private const val ME_X = 92f
    private const val ME_Y = 190f      // người dùng nằm thấp để thấy nhiều đường phía trước

    /** Trả về JPEG, hoặc null nếu không có ô bản đồ nào (chưa có mạng / thiếu khóa). */
    suspend fun render(pos: LatLng, headingDeg: Double, route: Route, fromSeg: Int, speedLimit: Int): ByteArray? {
        val z = MapMath.pickZoom(pos.lat, Prefs.mapRange * 2.2, H)
        val radius = hypot(max(ME_X, W - ME_X), max(ME_Y, H - ME_Y)).toDouble() + 4
        val tiles = MapMath.tilesFor(pos, z, radius)
        val bitmaps = coroutineScope { tiles.map { t -> async(Dispatchers.IO) { TileSource.get(t.first, t.second, t.third) } }.awaitAll() }
        if (bitmaps.none { it != null }) return null

        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        cv.drawColor(0xFFE9E3F3.toInt())
        val (cx, cy) = MapMath.worldPx(pos, z)
        cv.save()
        cv.translate(ME_X, ME_Y); cv.rotate((-headingDeg).toFloat()); cv.translate(-cx.toFloat(), -cy.toFloat())
        tiles.forEachIndexed { i, t -> bitmaps[i]?.let { cv.drawBitmap(it, (t.second * MapMath.TILE).toFloat(), (t.third * MapMath.TILE).toFloat(), null) } }
        cv.restore()

        // tuyến: từ đoạn hiện tại tới khoảng 700 m phía trước, tối đa 120 điểm
        val path = Path(); var started = false; var acc = 0.0; var prev: LatLng? = null
        for (i in max(0, fromSeg) until min(route.points.size, fromSeg + 120)) {
            val p = route.points[i]
            prev?.let { acc += Geo.haversine(it, p) }; prev = p
            val (fx, fy) = MapMath.toFrame(pos, p, z, headingDeg, ME_X.toDouble(), ME_Y.toDouble())
            if (!started) { path.moveTo(ME_X, ME_Y); started = true }   // bắt đầu từ vị trí người dùng
            path.lineTo(fx.toFloat(), fy.toFloat())
            if (acc > 700) break
        }
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND }
        line.color = Color.WHITE; line.strokeWidth = 12f; cv.drawPath(path, line)
        line.color = 0xFF2979FF.toInt(); line.strokeWidth = 7f; cv.drawPath(path, line)

        // mũi tên vị trí
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        fill.color = Color.WHITE; cv.drawCircle(ME_X, ME_Y, 15f, fill)
        fill.color = 0xFF2979FF.toInt()
        val tri = Path().apply { moveTo(ME_X, ME_Y - 10); lineTo(ME_X + 8, ME_Y + 8); lineTo(ME_X, ME_Y + 3); lineTo(ME_X - 8, ME_Y + 8); close() }
        cv.drawPath(tri, fill)

        // biển giới hạn tốc độ (nếu Valhalla có dữ liệu)
        if (speedLimit > 0) {
            val sx = W - 26f; val sy = 28f
            fill.color = Color.WHITE; cv.drawCircle(sx, sy, 20f, fill)
            val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 5f; color = 0xFFD32F2F.toInt() }
            cv.drawCircle(sx, sy, 18f, ring)
            val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 19f; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }
            cv.drawText(speedLimit.toString(), sx, sy + 7f, tp)
        }

        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, Prefs.jpegQuality.coerceIn(20, 90), out)
        bmp.recycle()
        return out.toByteArray()
    }
}

/** Chia JPEG thành gói và gửi tuần tự (giãn nhịp để không làm nghẽn hàng đợi Gadgetbridge). */
object FrameSender {
    private var frameId = 0
    suspend fun send(ctx: android.content.Context, jpeg: ByteArray) {
        frameId = (frameId + 1) and 0x7FFF
        val chunks = Chunker.split(frameId, jpeg, 450)
        for (c in chunks) { Watch.adapter.send(ctx, c); kotlinx.coroutines.delay(30) }
        AppState.mapStat = "Khung gần nhất: ${"%.1f".format(jpeg.size / 1024.0)} KB, ${chunks.size} gói"
    }
}
