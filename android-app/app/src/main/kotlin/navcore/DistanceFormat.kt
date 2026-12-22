package navcore

/** <100 m: từng mét; 100–999 m: tròn bước 50 m; từ 1000 m: km, dấu phẩy. Bản JS: band-quickapp/src/common/format.js */
fun formatDistance(meters: Int): String {
    if (meters < 100) return "$meters m"
    if (meters < 1000) {
        val r = (meters + 25) / 50 * 50
        if (r < 1000) return "$r m"
        return "1,0 km"
    }
    val tenths = (meters + 50) / 100
    return "${tenths / 10},${tenths % 10} km"
}
