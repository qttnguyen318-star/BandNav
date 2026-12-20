package navcore

import kotlin.math.*

data class LatLng(val lat: Double, val lng: Double)

/** Điểm theo mét trong hệ tọa độ phẳng cục bộ (x = đông, y = bắc). */
data class XY(val x: Double, val y: Double)

object Geo {
    const val R = 6_371_000.0

    fun haversine(a: LatLng, b: LatLng): Double {
        val p1 = Math.toRadians(a.lat); val p2 = Math.toRadians(b.lat)
        val dp = p2 - p1; val dl = Math.toRadians(b.lng - a.lng)
        val h = sin(dp / 2).pow(2) + cos(p1) * cos(p2) * sin(dl / 2).pow(2)
        return 2 * R * asin(sqrt(h))
    }

    /** Góc phương vị 0..360, 0 = bắc, theo chiều kim đồng hồ. */
    fun bearing(a: LatLng, b: LatLng): Double {
        val p1 = Math.toRadians(a.lat); val p2 = Math.toRadians(b.lat)
        val dl = Math.toRadians(b.lng - a.lng)
        val y = sin(dl) * cos(p2)
        val x = cos(p1) * sin(p2) - sin(p1) * cos(p2) * cos(dl)
        return (Math.toDegrees(atan2(y, x)) + 360) % 360
    }

    fun toXY(origin: LatLng, p: LatLng): XY {
        val x = Math.toRadians(p.lng - origin.lng) * R * cos(Math.toRadians(origin.lat))
        val y = Math.toRadians(p.lat - origin.lat) * R
        return XY(x, y)
    }

    fun angleDiff(a: Double, b: Double): Double = ((a - b + 540) % 360) - 180
}
