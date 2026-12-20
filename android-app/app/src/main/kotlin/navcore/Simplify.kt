package navcore

import kotlin.math.*

object Simplify {
    private fun distToSeg(p: XY, a: XY, b: XY): Double {
        val dx = b.x - a.x; val dy = b.y - a.y
        val len2 = dx * dx + dy * dy
        if (len2 == 0.0) return hypot(p.x - a.x, p.y - a.y)
        val t = (((p.x - a.x) * dx + (p.y - a.y) * dy) / len2).coerceIn(0.0, 1.0)
        return hypot(p.x - (a.x + t * dx), p.y - (a.y + t * dy))
    }

    /** Douglas-Peucker. Trả về chỉ số các điểm được giữ lại (luôn gồm đầu và cuối). */
    fun douglasPeucker(pts: List<XY>, toleranceM: Double, forceKeep: Set<Int> = emptySet()): List<Int> {
        if (pts.size <= 2) return pts.indices.toList()
        val keep = BooleanArray(pts.size)
        keep[0] = true; keep[pts.lastIndex] = true
        forceKeep.forEach { if (it in pts.indices) keep[it] = true }
        val stack = ArrayDeque<Pair<Int, Int>>()
        // chia theo các điểm bắt buộc giữ để không bao giờ mất ngã rẽ
        val anchors = keep.indices.filter { keep[it] }
        for (i in 0 until anchors.lastIndex) stack.addLast(anchors[i] to anchors[i + 1])
        while (stack.isNotEmpty()) {
            val (s, e) = stack.removeLast()
            var maxD = -1.0; var idx = -1
            for (i in s + 1 until e) {
                val d = distToSeg(pts[i], pts[s], pts[e])
                if (d > maxD) { maxD = d; idx = i }
            }
            if (idx != -1 && maxD > toleranceM) {
                keep[idx] = true
                stack.addLast(s to idx); stack.addLast(idx to e)
            }
        }
        return keep.indices.filter { keep[it] }
    }
}
