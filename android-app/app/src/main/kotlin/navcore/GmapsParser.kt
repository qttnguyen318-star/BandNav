package navcore

/** Phân tích văn bản thông báo Google Maps (đặt ngôn ngữ Maps = English (US) cho ổn định nhất). */
object GmapsParser {
    private val dist = Regex("""(\d+(?:[.,]\d+)?)\s*(km|m|mi|ft|yd)\b""", RegexOption.IGNORE_CASE)

    fun parseDistanceM(text: String): Int? {
        val m = dist.find(text) ?: return null
        val v = m.groupValues[1].replace(',', '.').toDouble()
        return when (m.groupValues[2].lowercase()) {
            "km" -> v * 1000; "m" -> v; "mi" -> v * 1609.344; "ft" -> v * 0.3048; "yd" -> v * 0.9144
            else -> return null
        }.let { Math.round(it).toInt() }
    }

    fun parseManeuver(text: String): Maneuver {
        val t = text.lowercase()
        return when {
            "u-turn" in t -> Maneuver.UTURN
            "roundabout" in t || "traffic circle" in t -> Maneuver.ROUNDABOUT
            "sharp left" in t -> Maneuver.SHARP_LEFT
            "sharp right" in t -> Maneuver.SHARP_RIGHT
            "slight left" in t || "bear left" in t -> Maneuver.SLIGHT_LEFT
            "slight right" in t || "bear right" in t -> Maneuver.SLIGHT_RIGHT
            "merge" in t -> Maneuver.MERGE
            "arrive" in t || "destination" in t -> Maneuver.ARRIVE
            "left" in t -> Maneuver.LEFT
            "right" in t -> Maneuver.RIGHT
            else -> Maneuver.STRAIGHT
        }
    }

    /** "Turn right onto Nguyen Chi Thanh" -> "Nguyen Chi Thanh" */
    fun parseStreet(text: String): String =
        Regex("""\b(?:onto|on|toward|towards)\s+(.+)$""", RegexOption.IGNORE_CASE).find(text)?.groupValues?.get(1)?.trim() ?: ""
}

/** Tất cả khoảng cách trong một chuỗi, theo thứ tự xuất hiện (mét). */
fun GmapsParser.allDistancesM(text: String): List<Int> =
    Regex("""(\d+(?:[.,]\d+)?)\s*(km|m|mi|ft|yd)\b""", RegexOption.IGNORE_CASE).findAll(text).mapNotNull { parseDistanceM(it.value) }.toList()
