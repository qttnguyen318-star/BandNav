package navcore

/** Quyết định lúc rung khi chỉ biết "mét còn lại" (chế độ đọc thông báo Google Maps). Mỗi mốc rung 1 lần cho mỗi bước. */
class CueTracker(private val thresholds: IntArray = intArrayOf(200, 100, 50)) {
    private var key: Int? = null
    private var lastD = Int.MAX_VALUE
    private var firedUpTo = -1

    fun update(stepKey: Int, meters: Int): Cue {
        // bước mới (đổi khóa) hoặc khoảng cách nhảy tăng mạnh => reset
        if (stepKey != key || meters > lastD + 80) { key = stepKey; firedUpTo = -1 }
        lastD = meters
        val k = thresholds.indices.lastOrNull { meters <= thresholds[it] } ?: return Cue.NONE
        if (k <= firedUpTo) return Cue.NONE
        firedUpTo = k
        return Cue.values()[k + 1]
    }
}
