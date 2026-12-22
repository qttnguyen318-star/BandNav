import navcore.*
import kotlin.math.*

var passed = 0
fun ok(name: String, cond: Boolean, extra: String = "") {
    if (!cond) { println("FAIL  $name $extra"); kotlin.system.exitProcess(1) }
    passed++; println("ok    $name $extra")
}

// Tuyến thử: đi bắc 600 m rồi rẽ phải đi đông 400 m. (gần Hà Nội)
fun lat(m: Double) = 21.0285 + Math.toDegrees(m / Geo.R)
fun lng(m: Double) = 105.8542 + Math.toDegrees(m / (Geo.R * cos(Math.toRadians(21.0285))))
fun buildRoute(): Route {
    val pts = ArrayList<LatLng>()
    for (i in 0..60) pts.add(LatLng(lat(i * 10.0), lng(0.0)))         // đoạn bắc, mỗi 10 m (điểm thừa để test DP)
    for (i in 1..40) pts.add(LatLng(lat(600.0), lng(i * 10.0)))       // đoạn đông
    return Route(pts, listOf(Step(60, Maneuver.RIGHT, "Nguyen Chi Thanh"), Step(100, Maneuver.ARRIVE, "")))
}

fun main() {
    // --- Douglas-Peucker ---
    val route = buildRoute()
    val xy = route.points.map { Geo.toXY(route.points[0], it) }
    val keep = Simplify.douglasPeucker(xy, 3.0, setOf(60, 100))
    ok("DP giữ ngã rẽ", 60 in keep && 100 in keep)
    ok("DP giảm điểm mạnh", keep.size <= 4, "(${xy.size} -> ${keep.size})")

    // --- Codec route ---
    val simp = Route(keep.map { route.points[it] },
        route.steps.map { Step(keep.indexOf(it.pointIndex), it.maneuver, it.street) })
    val bytes = Codec.encodeRoute(simp)
    val dec = Codec.decodeRoute(bytes)
    ok("RouteBundle nhỏ", bytes.size < 100, "(${bytes.size} byte)")
    ok("Roundtrip điểm", dec.xy.indices.all { hypot(dec.xy[it].x - Geo.toXY(simp.points[0], simp.points[it]).x,
        dec.xy[it].y - Geo.toXY(simp.points[0], simp.points[it]).y) < 0.1 })
    ok("Roundtrip bước", dec.steps == simp.steps)
    ok("Cắt tên đường theo byte", Codec.shortenStreet("Đường Nguyễn Chí Thanh kéo dài").toByteArray().size <= 20)

    // --- Mô phỏng chạy xe: GPS mỗi 1 s, 10 m/s ---
    val eng = NavEngine(route)
    val cues = ArrayList<Pair<Int, Cue>>()
    var d = 0.0
    var last: NavState? = null
    while (d <= 590) {
        val s = eng.update(LatLng(lat(d), lng(0.0)), 0.0, 10.0)
        if (s.cue != Cue.NONE) cues.add(s.metersToTurn to s.cue)
        last = s; d += 10.0
    }
    ok("Rung đúng 3 lần", cues.size == 3, cues.toString())
    ok("Thứ tự FAR→NEAR→NOW", cues.map { it.second } == listOf(Cue.FAR, Cue.NEAR, Cue.NOW))
    ok("Mốc rung ~200/100/50", cues[0].first in 190..200 && cues[1].first in 90..100 && cues[2].first in 40..50)
    ok("Không báo lệch tuyến khi đi đúng", last!!.offRoute.not())
    // qua ngã rẽ → sang bước ARRIVE
    val after = eng.update(LatLng(lat(600.0), lng(40.0)), 90.0, 10.0)
    ok("Sang bước tiếp sau khi rẽ", after.stepIndex == 1 && after.maneuver == Maneuver.ARRIVE)

    // --- Lệch tuyến: 3 lần liên tiếp cách tuyến 60 m ---
    val e2 = NavEngine(route)
    var flagged = false
    repeat(3) { flagged = e2.update(LatLng(lat(100.0), lng(60.0)), 0.0, 8.0).offRoute }
    ok("Phát hiện lệch tuyến sau 3 lần", flagged)
    ok("Quay lại tuyến thì hết cờ", !e2.update(LatLng(lat(110.0), lng(0.0)), 0.0, 8.0).offRoute)
    val e3 = NavEngine(route)
    ok("Nhiễu GPS 1 lần không báo lệch", !e3.update(LatLng(lat(100.0), lng(60.0)), 0.0, 8.0).offRoute)

    // --- Hướng ---
    ok("Heading: GPS khi chạy nhanh", eng.pickHeading(90.0, 10.0, 8.0) == 90.0)
    ok("Heading: la bàn khi đứng yên", eng.pickHeading(90.0, 10.0, 0.5) == 10.0)

    // --- Pose ---
    val st = NavState(1, Maneuver.RIGHT, "x", 187, 42, -3.5, 271.3, 36, true, Cue.NEAR, 900)
    val pb = Codec.encodePose(7, st); val pd = Codec.decodePose(pb)
    ok("PoseUpdate 13 byte", pb.size == 13)
    ok("Pose roundtrip", pd.seq == 7 && pd.stepIndex == 1 && pd.offRoute && pd.cue == Cue.NEAR &&
        pd.segIndex == 42 && abs(pd.lateralM + 3.5) < 0.11 && abs(pd.headingDeg - 271.3) < 0.11 &&
        pd.metersToTurn == 187 && pd.speedKmh == 36)

    // --- Google Maps parser ---
    ok("Parse 200 m", GmapsParser.parseDistanceM("200 m") == 200)
    ok("Parse 1,2 km", GmapsParser.parseDistanceM("In 1,2 km turn left") == 1200)
    ok("Parse 0.3 mi", GmapsParser.parseDistanceM("0.3 mi") == 483)
    ok("Parse maneuver", GmapsParser.parseManeuver("Turn slight right onto X") == Maneuver.SLIGHT_RIGHT &&
        GmapsParser.parseManeuver("Make a U-turn") == Maneuver.UTURN &&
        GmapsParser.parseManeuver("Turn left") == Maneuver.LEFT)
    ok("Parse street", GmapsParser.parseStreet("Turn right onto Nguyen Chi Thanh") == "Nguyen Chi Thanh")

    // --- CueTracker (chế độ Google Maps) ---
    val ct = CueTracker()
    val seq = listOf(400 to Cue.NONE, 199 to Cue.FAR, 150 to Cue.NONE, 99 to Cue.NEAR, 70 to Cue.NONE, 49 to Cue.NOW, 20 to Cue.NONE)
    ok("CueTracker đúng chuỗi", seq.all { ct.update(1, it.first) == it.second })
    ok("CueTracker reset khi bước mới", ct.update(2, 190) == Cue.FAR)
    val ct2 = CueTracker(); ct2.update(1, 300)
    ok("CueTracker nhảy thẳng vào 40 m rung NOW 1 lần", ct2.update(1, 40) == Cue.NOW && ct2.update(1, 30) == Cue.NONE)

    // --- Link Google Maps ---
    ok("Link @lat,lng", LinkParser.parse("https://www.google.com/maps/place/X/@21.0285,105.8542,17z") == LatLng(21.0285, 105.8542))
    ok("Link !3d!4d ưu tiên", LinkParser.parse("https://www.google.com/maps/place/X/@21.1,105.1,17z/data=!3d21.0285!4d105.8542") == LatLng(21.0285, 105.8542))
    ok("Link q=lat,lng", LinkParser.parse("https://maps.google.com/?q=21.03,105.85") == LatLng(21.03, 105.85))
    ok("Link destination", LinkParser.parse("https://www.google.com/maps/dir/?api=1&destination=21.01,105.80") == LatLng(21.01, 105.80))
    ok("Link không có tọa độ", LinkParser.parse("https://example.com/") == null)
    ok("allDistances", GmapsParser.allDistancesM("12 min · 4.2 km · 13:39") == listOf(4200))

    // --- MapMath ---
    val w0 = MapMath.worldPx(LatLng(0.0, 0.0), 0)
    ok("worldPx(0,0,z0)=(128,128)", abs(w0.first - 128) < 1e-6 && abs(w0.second - 128) < 1e-6)
    val hn = LatLng(21.0285, 105.8542)
    ok("pickZoom 150 m -> 17", MapMath.pickZoom(hn.lat, 330.0, 236) in 16..17, MapMath.pickZoom(hn.lat, 330.0, 236).toString())
    val tl = MapMath.tilesFor(hn, 17, 195.0)
    ok("tilesFor 195 px: 4..9 ô", tl.size in 4..9, "(${tl.size})")
    // điểm phía bắc, heading 0 -> nằm trên người dùng; heading 90 (đông) -> điểm phía đông nằm trên
    val north = LatLng(hn.lat + Math.toDegrees(100.0 / Geo.R), hn.lng)
    val east = LatLng(hn.lat, hn.lng + Math.toDegrees(100.0 / (Geo.R * cos(Math.toRadians(hn.lat)))))
    val a = MapMath.toFrame(hn, north, 17, 0.0, 92.0, 170.0)
    ok("heading 0: điểm bắc ở trên", abs(a.first - 92) < 0.5 && a.second < 170 - 50, a.toString())
    val b = MapMath.toFrame(hn, east, 17, 90.0, 92.0, 170.0)
    ok("heading 90: điểm đông ở trên", abs(b.first - 92) < 0.5 && b.second < 170 - 50, b.toString())
    val c2 = MapMath.toFrame(hn, east, 17, 0.0, 92.0, 170.0)
    ok("heading 0: điểm đông ở bên phải", c2.first > 92 + 50 && abs(c2.second - 170) < 0.5, c2.toString())
    val scalePx = abs(a.second - 170)
    ok("tỉ lệ ~ 100 m = vài chục px ở z17", scalePx in 50.0..90.0, "(${scalePx.roundToInt()} px)")

    // --- Chunker ---
    val rnd = java.util.Random(7); val blob = ByteArray(7001).also { rnd.nextBytes(it) }
    val parts = Chunker.split(3, blob, 450)
    ok("Chunker số gói", parts.size == 16, "(${parts.size})")
    val back = java.io.ByteArrayOutputStream()
    parts.forEach { back.write(java.util.Base64.getDecoder().decode(Regex(""""d":"([^"]*)"""").find(it)!!.groupValues[1])) }
    ok("Chunker ghép lại đúng", back.toByteArray().contentEquals(blob))
    ok("Gói < 700 ký tự", parts.all { it.length < 700 }, "(max ${parts.maxOf { it.length }})")

    // --- Định dạng khoảng cách ---
    listOf(0 to "0 m", 42 to "42 m", 99 to "99 m", 100 to "100 m", 120 to "100 m", 125 to "150 m", 200 to "200 m", 446 to "450 m", 974 to "950 m", 975 to "1,0 km", 999 to "1,0 km", 1000 to "1,0 km", 1250 to "1,3 km", 6900 to "6,9 km", 12345 to "12,3 km").forEach { (m, want) -> ok("Khoảng cách $m", formatDistance(m) == want, "(${formatDistance(m)})") }

    println("\n$passed test đạt")
}
