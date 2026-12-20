package navcore

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

/**
 * Định dạng nhị phân gửi sang đồng hồ.
 *  RouteBundle (gửi 1 lần / khi đổi tuyến):
 *    'R' ver nPts(varint) nSteps(varint)
 *    nPts  x (zigzag-varint dx, dy)  đơn vị decimet, delta so với điểm trước, điểm đầu = (0,0)
 *    nSteps x (varint pointIndex, u8 maneuver, u8 len, utf8 street)
 *  PoseUpdate (13 byte, gửi 1-2 giây/lần).
 */
object Codec {
    const val VERSION = 1
    const val MAX_STREET_BYTES = 20

    private fun ByteArrayOutputStream.varint(v: Int) {
        var x = v
        while (x and 0x7F.inv() != 0) { write((x and 0x7F) or 0x80); x = x ushr 7 }
        write(x)
    }
    private fun ByteArrayOutputStream.zigzag(v: Int) = varint((v shl 1) xor (v shr 31))

    private class Reader(val b: ByteArray, var i: Int = 0) {
        fun u8() = b[i++].toInt() and 0xFF
        fun varint(): Int { var r = 0; var s = 0; while (true) { val c = u8(); r = r or ((c and 0x7F) shl s); if (c and 0x80 == 0) return r; s += 7 } }
        fun zigzag(): Int { val v = varint(); return (v ushr 1) xor -(v and 1) }
    }

    fun shortenStreet(name: String): String {
        var out = name.trim()
        while (out.toByteArray(Charsets.UTF_8).size > MAX_STREET_BYTES) out = out.dropLast(1)
        return out
    }

    /** points đã được đơn giản hóa; steps.pointIndex tham chiếu vào danh sách đó. */
    fun encodeRoute(route: Route): ByteArray {
        val o = ByteArrayOutputStream()
        o.write('R'.code); o.write(VERSION)
        o.varint(route.points.size); o.varint(route.steps.size)
        val origin = route.points.first()
        var px = 0; var py = 0
        for (p in route.points) {
            val m = Geo.toXY(origin, p)
            val x = (m.x * 10).roundToInt(); val y = (m.y * 10).roundToInt()
            o.zigzag(x - px); o.zigzag(y - py); px = x; py = y
        }
        for (s in route.steps) {
            o.varint(s.pointIndex); o.write(s.maneuver.code)
            val nb = shortenStreet(s.street).toByteArray(Charsets.UTF_8)
            o.write(nb.size); o.write(nb)
        }
        return o.toByteArray()
    }

    /** Giải mã trả điểm theo mét (decimet/10) tương đối điểm đầu — đúng thứ mà đồng hồ cần để vẽ. */
    data class DecodedRoute(val xy: List<XY>, val steps: List<Step>)

    fun decodeRoute(b: ByteArray): DecodedRoute {
        val r = Reader(b)
        require(r.u8() == 'R'.code) { "bad magic" }
        require(r.u8() == VERSION) { "bad version" }
        val n = r.varint(); val ns = r.varint()
        var x = 0; var y = 0
        val pts = ArrayList<XY>(n)
        repeat(n) { x += r.zigzag(); y += r.zigzag(); pts.add(XY(x / 10.0, y / 10.0)) }
        val steps = ArrayList<Step>(ns)
        repeat(ns) {
            val idx = r.varint(); val m = Maneuver.of(r.u8()); val len = r.u8()
            val name = String(b, r.i, len, Charsets.UTF_8); r.i += len
            steps.add(Step(idx, m, name))
        }
        return DecodedRoute(pts, steps)
    }

    const val POSE_SIZE = 13
    fun encodePose(seq: Int, s: NavState): ByteArray {
        val bb = ByteBuffer.allocate(POSE_SIZE).order(ByteOrder.LITTLE_ENDIAN)
        bb.put(2.toByte()).put(seq.toByte()).put(s.stepIndex.toByte())
        bb.put(((if (s.offRoute) 1 else 0) or (s.cue.code shl 1)).toByte())
        bb.putShort(s.segIndex.toShort())
        bb.putShort((s.lateralM * 10).roundToInt().coerceIn(-32768, 32767).toShort())
        bb.putShort((s.headingDeg * 10).roundToInt().coerceIn(0, 3599).toShort())
        bb.putShort(s.metersToTurn.coerceIn(0, 65535).toShort())
        bb.put(s.speedKmh.coerceIn(0, 255).toByte())
        return bb.array()
    }

    data class Pose(val seq: Int, val stepIndex: Int, val offRoute: Boolean, val cue: Cue,
                    val segIndex: Int, val lateralM: Double, val headingDeg: Double, val metersToTurn: Int, val speedKmh: Int)

    fun decodePose(b: ByteArray): Pose {
        val bb = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN)
        require(bb.get().toInt() == 2) { "not pose" }
        val seq = bb.get().toInt() and 0xFF; val step = bb.get().toInt() and 0xFF
        val f = bb.get().toInt() and 0xFF
        return Pose(seq, step, f and 1 == 1, Cue.values()[(f shr 1) and 3],
            bb.short.toInt() and 0xFFFF, bb.short / 10.0, (bb.short.toInt() and 0xFFFF) / 10.0,
            bb.short.toInt() and 0xFFFF, bb.get().toInt() and 0xFF)
    }
}
