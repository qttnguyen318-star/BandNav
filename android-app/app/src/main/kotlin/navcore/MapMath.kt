package navcore

import kotlin.math.*

/** Toán Web Mercator + xoay "hướng đi lên" để điện thoại vẽ ảnh bản đồ cho band. */
object MapMath {
    const val TILE = 256

    /** Tọa độ pixel toàn cầu (gốc trên-trái, y hướng xuống) ở mức zoom z. */
    fun worldPx(p: LatLng, z: Int): Pair<Double, Double> {
        val n = TILE * 2.0.pow(z)
        val x = (p.lng + 180.0) / 360.0 * n
        val s = sin(Math.toRadians(p.lat.coerceIn(-85.05, 85.05)))
        val y = (0.5 - ln((1 + s) / (1 - s)) / (4 * PI)) * n
        return x to y
    }

    fun metersPerPixel(lat: Double, z: Int) = 156543.03392 * cos(Math.toRadians(lat)) / 2.0.pow(z)

    /** Chọn zoom sao cho chiều cao khung (px) phủ khoảng spanM mét. */
    fun pickZoom(lat: Double, spanM: Double, framePx: Int, minZ: Int = 14, maxZ: Int = 18): Int {
        val mpp = spanM / framePx
        val z = ln(156543.03392 * cos(Math.toRadians(lat)) / mpp) / ln(2.0)
        return z.roundToInt().coerceIn(minZ, maxZ)
    }

    /** Các ô (z,x,y) cần để phủ hình tròn bán kính radiusPx quanh tâm. */
    fun tilesFor(center: LatLng, z: Int, radiusPx: Double): List<Triple<Int, Int, Int>> {
        val (cx, cy) = worldPx(center, z)
        val n = 1 shl z
        val x0 = floor((cx - radiusPx) / TILE).toInt(); val x1 = floor((cx + radiusPx) / TILE).toInt()
        val y0 = floor((cy - radiusPx) / TILE).toInt(); val y1 = floor((cy + radiusPx) / TILE).toInt()
        val out = ArrayList<Triple<Int, Int, Int>>()
        for (ty in y0..y1) for (tx in x0..x1) if (ty in 0 until n) out.add(Triple(z, ((tx % n) + n) % n, ty))
        return out
    }

    /**
     * Vị trí pixel của điểm p trong khung heading-up: người dùng ở (meX, meY), hướng đi trỏ lên trên.
     * Giống hệt phép biến đổi canvas: translate(me) -> rotate(-heading) -> translate(-center).
     */
    fun toFrame(center: LatLng, p: LatLng, z: Int, headingDeg: Double, meX: Double, meY: Double): Pair<Double, Double> {
        val (cx, cy) = worldPx(center, z); val (px, py) = worldPx(p, z)
        val dx = px - cx; val dy = py - cy
        val t = Math.toRadians(headingDeg)
        return (dx * cos(t) + dy * sin(t) + meX) to (-dx * sin(t) + dy * cos(t) + meY)
    }
}
