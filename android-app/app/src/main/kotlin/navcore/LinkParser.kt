package navcore

/** Lấy tọa độ từ link Google Maps (đã mở rộng link rút gọn). Trả null nếu không thấy. */
object LinkParser {
    private val num = """(-?\d{1,3}\.\d+)"""
    private val patterns = listOf(
        Regex("""!3d$num!4d$num"""),            // điểm đến thật của địa điểm
        Regex("""[?&](?:destination|q|ll|daddr)=$num,\s*$num"""),
        Regex("""[?&](?:destination|q|ll|daddr)=$num%2C$num"""),
        Regex("""/maps/place/[^/]*/@$num,$num"""),
        Regex("""@$num,$num"""),
    )
    fun parse(url: String): LatLng? {
        for (p in patterns) {
            val m = p.find(url) ?: continue
            val lat = m.groupValues[1].toDouble(); val lng = m.groupValues[2].toDouble()
            if (lat in -90.0..90.0 && lng in -180.0..180.0) return LatLng(lat, lng)
        }
        return null
    }
}
