package navcore

import kotlin.math.*

/** Lõi dẫn đường: snap vào tuyến, tính khoảng cách tới ngã rẽ, phát hiện lệch tuyến, quyết định lúc rung. */
class NavEngine(
    private val route: Route,
    private val offRouteM: Double = 30.0,
    private val offRouteFixes: Int = 3,
    private val cueDistances: IntArray = intArrayOf(200, 100, 50),
    private val stepAdvanceM: Double = 15.0,
) {
    private val origin = route.points.first()
    private val xy = route.points.map { Geo.toXY(origin, it) }
    private val cum = DoubleArray(xy.size).also { c ->
        for (i in 1 until xy.size) c[i] = c[i - 1] + hypot(xy[i].x - xy[i - 1].x, xy[i].y - xy[i - 1].y)
    }
    private var stepIdx = 0
    private var lastSeg = 0
    private var badFixes = 0
    private val cueFired = HashSet<Pair<Int, Int>>()   // (step, mốc) đã rung

    val totalM get() = cum.last()

    /** Hướng: dùng hướng GPS khi đủ nhanh, ngược lại dùng la bàn. */
    fun pickHeading(gpsCourse: Double?, compass: Double?, speedMs: Double): Double =
        if (speedMs > 2.0 && gpsCourse != null) gpsCourse else (compass ?: gpsCourse ?: 0.0)

    fun update(pos: LatLng, heading: Double, speedMs: Double): NavState {
        val p = Geo.toXY(origin, pos)
        // chỉ tìm segment trong cửa sổ quanh vị trí cũ để không nhảy sang đoạn đường song song / vòng lại
        val lo = max(0, lastSeg - 2); val hi = min(xy.size - 2, lastSeg + 30)
        var best = Double.MAX_VALUE; var bestSeg = lastSeg; var bestAlong = cum[lastSeg]
        for (i in lo..hi) {
            val a = xy[i]; val b = xy[i + 1]
            val dx = b.x - a.x; val dy = b.y - a.y; val l2 = dx * dx + dy * dy
            val t = if (l2 == 0.0) 0.0 else (((p.x - a.x) * dx + (p.y - a.y) * dy) / l2).coerceIn(0.0, 1.0)
            val d = hypot(p.x - (a.x + t * dx), p.y - (a.y + t * dy))
            if (d < best) { best = d; bestSeg = i; bestAlong = cum[i] + t * sqrt(l2) }
        }
        val off = best > offRouteM
        badFixes = if (off) badFixes + 1 else 0
        if (!off) lastSeg = bestSeg

        // sang bước kế tiếp khi đã qua ngã rẽ
        while (stepIdx < route.steps.lastIndex &&
            bestAlong > cum[route.steps[stepIdx].pointIndex] + stepAdvanceM) stepIdx++

        val step = route.steps[stepIdx]
        val toTurn = max(0.0, cum[step.pointIndex] - bestAlong)

        var cue = Cue.NONE
        if (!off) {
            // mốc sâu nhất đã lọt vào; chỉ rung nếu mốc đó chưa rung, và đánh dấu luôn các mốc nông hơn
            val k = cueDistances.indices.lastOrNull { toTurn <= cueDistances[it] }
            if (k != null && (stepIdx to k) !in cueFired) {
                for (j in 0..k) cueFired.add(stepIdx to j)
                cue = Cue.values()[k + 1]
            }
        }
        return NavState(
            stepIdx, step.maneuver, step.street, toTurn.roundToInt(), bestSeg, best, heading,
            (speedMs * 3.6).roundToInt(), badFixes >= offRouteFixes, cue, max(0.0, totalM - bestAlong).roundToInt(),
        )
    }
}
