package com.hanoinav.app

import navcore.*
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class Place(val name: String, val ll: LatLng)
data class RouteResult(val route: Route, val durationSec: Double, val startSpeedLimit: Int = 0)

private const val UA = "HanoiNav/1.0 (personal navigation app)"

private fun http(url: String, post: String? = null): String {
    val c = URL(url).openConnection() as HttpURLConnection
    c.connectTimeout = 10_000; c.readTimeout = 15_000
    c.setRequestProperty("User-Agent", UA)
    if (post != null) {
        c.requestMethod = "POST"; c.doOutput = true
        c.setRequestProperty("Content-Type", "application/json")
        c.outputStream.use { it.write(post.toByteArray()) }
    }
    val code = c.responseCode
    val stream = if (code in 200..299) c.inputStream else c.errorStream
    val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
    if (code !in 200..299) error("HTTP $code: ${text.take(200)}")
    return text
}

/** Tìm địa điểm bằng Photon (OSM). Dữ liệu địa chỉ VN còn thưa: nên bổ sung bằng dán link Google Maps. */
object Photon {
    fun search(q: String, near: LatLng): List<Place> {
        val url = "https://photon.komoot.io/api/?q=${URLEncoder.encode(q, "UTF-8")}&limit=6&lat=${near.lat}&lon=${near.lng}"
        val f = JSONObject(http(url)).getJSONArray("features")
        return (0 until f.length()).map { i ->
            val o = f.getJSONObject(i); val p = o.getJSONObject("properties")
            val c = o.getJSONObject("geometry").getJSONArray("coordinates")
            val label = listOf("name", "street", "district", "city").mapNotNull { k -> p.optString(k).takeIf { it.isNotBlank() } }.distinct().joinToString(", ")
            Place(label, LatLng(c.getDouble(1), c.getDouble(0)))
        }
    }
}

object LinkResolver {
    /** Nhận link Google Maps (kể cả link rút gọn maps.app.goo.gl), trả điểm đến hoặc null. */
    fun resolve(link: String): Place? {
        val trimmed = Regex("""https?://\S+""").find(link)?.value ?: return null
        LinkParser.parse(trimmed)?.let { return Place("Điểm từ link", it) }
        return try {
            val c = URL(trimmed).openConnection() as HttpURLConnection
            c.instanceFollowRedirects = true; c.connectTimeout = 10_000; c.readTimeout = 10_000
            c.setRequestProperty("User-Agent", UA)
            c.responseCode
            LinkParser.parse(c.url.toString())?.let { Place("Điểm từ link", it) }
        } catch (e: Exception) { null }
    }
}

/** Định tuyến bằng Valhalla (profile xe máy). Server công cộng của FOSSGIS: dùng cá nhân thôi, tự host nếu dùng nhiều. */
object Valhalla {
    var server = "https://valhalla1.openstreetmap.de/route"

    fun route(from: LatLng, to: LatLng, costing: String = "motor_scooter"): RouteResult {
        val body = JSONObject()
            .put("locations", org.json.JSONArray()
                .put(JSONObject().put("lat", from.lat).put("lon", from.lng))
                .put(JSONObject().put("lat", to.lat).put("lon", to.lng)))
            .put("costing", costing)
            .put("directions_options", JSONObject().put("language", "en-US")).toString()
        val trip = JSONObject(http(server, body)).getJSONObject("trip")
        val leg = trip.getJSONArray("legs").getJSONObject(0)
        val pts = decodePolyline6(leg.getString("shape"))
        val man = leg.getJSONArray("maneuvers")
        val steps = ArrayList<Step>()
        var startLimit = 0
        for (i in 0 until man.length()) {
            val m = man.getJSONObject(i)
            val type = m.getInt("type")
            if (type in 1..3) { startLimit = m.optInt("speed_limit", 0); continue }   // "bắt đầu": không phải ngã rẽ
            val names = m.optJSONArray("street_names")
            val street = if (names != null && names.length() > 0) names.getString(0) else ""
            steps.add(Step(m.getInt("begin_shape_index").coerceIn(0, pts.lastIndex), maneuverOf(type), street, m.optInt("speed_limit", 0)))
        }
        if (steps.isEmpty() || steps.last().maneuver != Maneuver.ARRIVE) steps.add(Step(pts.lastIndex, Maneuver.ARRIVE, ""))
        return RouteResult(Route(pts, steps), trip.getJSONObject("summary").getDouble("time"), startLimit)
    }

    private fun maneuverOf(t: Int): Maneuver = when (t) {
        4, 5, 6 -> Maneuver.ARRIVE
        9, 18, 20, 23 -> Maneuver.SLIGHT_RIGHT
        16, 19, 21, 24 -> Maneuver.SLIGHT_LEFT
        10 -> Maneuver.RIGHT
        15 -> Maneuver.LEFT
        11 -> Maneuver.SHARP_RIGHT
        14 -> Maneuver.SHARP_LEFT
        12, 13 -> Maneuver.UTURN
        26, 27 -> Maneuver.ROUNDABOUT
        25 -> Maneuver.MERGE
        else -> Maneuver.STRAIGHT
    }

    /** Valhalla dùng polyline độ chính xác 6 chữ số thập phân. */
    fun decodePolyline6(s: String): List<LatLng> {
        val out = ArrayList<LatLng>(); var i = 0; var lat = 0; var lng = 0
        fun next(): Int { var r = 0; var sh = 0; var b: Int
            do { b = s[i++].code - 63; r = r or ((b and 0x1f) shl sh); sh += 5 } while (b >= 0x20)
            return if (r and 1 != 0) (r shr 1).inv() else r shr 1 }
        while (i < s.length) { lat += next(); lng += next(); out.add(LatLng(lat / 1e6, lng / 1e6)) }
        return out
    }
}
