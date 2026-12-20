package com.hanoinav.app

import android.content.Context
import android.location.LocationManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.*
import navcore.*
import kotlin.math.max

object AppState {
    var dest by mutableStateOf<Place?>(null)
    var results by mutableStateOf(listOf<Place>())
    var status by mutableStateOf("")
    var running by mutableStateOf(false)
    var lastText by mutableStateOf("")
    var busy by mutableStateOf(false)
    var mapStat by mutableStateOf("")
}

object Actions {
    @Suppress("MissingPermission")
    fun lastKnown(c: Context): LatLng? {
        val lm = c.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val l = try { listOf("gps", "network", "passive").mapNotNull { lm.getLastKnownLocation(it) }.maxByOrNull { it.time } } catch (e: SecurityException) { null }
        return l?.let { LatLng(it.latitude, it.longitude) }
    }

    val HANOI = LatLng(21.0285, 105.8542)

    suspend fun begin(c: Context) {
        val d = AppState.dest ?: run { AppState.status = "Chưa chọn điểm đến"; return }
        val from = lastKnown(c) ?: run { AppState.status = "Chưa có vị trí GPS: mở ngoài trời vài giây rồi thử lại"; return }
        AppState.busy = true; AppState.status = "Đang tìm đường…"
        try {
            val r = withContext(Dispatchers.IO) { Valhalla.route(from, d.ll) }
            NavService.route = r; NavService.dest = d.ll
            NavService.start(c)
            AppState.status = "Đang dẫn đường (${r.route.steps.size} bước)"
        } catch (e: Exception) { AppState.status = "Lỗi tìm đường: ${e.message}" }
        AppState.busy = false
    }

    /** Chạy thử giao diện band không cần ra đường: rẽ phải 200→100→50 m, kèm ảnh bản đồ nếu bật (cần ô bản đồ tải được). */
    suspend fun demo(c: Context) {
        val a = Watch.adapter
        a.send(c, Protocol.config())
        val origin = lastKnown(c) ?: HANOI
        // tuyến giả: đi bắc 300 m rồi rẽ phải đi đông 300 m
        fun north(m: Double) = LatLng(origin.lat + Math.toDegrees(m / Geo.R), origin.lng)
        val turn = north(300.0)
        val pts = ArrayList<LatLng>()
        for (i in 0..30) pts.add(north(i * 10.0))
        for (i in 1..30) pts.add(LatLng(turn.lat, turn.lng + Math.toDegrees(i * 10.0 / (Geo.R * Math.cos(Math.toRadians(turn.lat))))))
        val route = Route(pts, listOf(Step(30, Maneuver.RIGHT, "Nguyen Chi Thanh", 50), Step(60, Maneuver.ARRIVE, "")))
        val seq = listOf(260 to Cue.NONE, 200 to Cue.FAR, 150 to Cue.NONE, 100 to Cue.NEAR, 60 to Cue.NONE, 50 to Cue.NOW, 20 to Cue.NONE)
        val wantMap = Prefs.mapMode > 0
        AppState.status = ""
        for ((d, cue) in seq) {
            a.send(c, Protocol.nav(Maneuver.RIGHT.code, d, "Nguyen Chi Thanh", 1, cue, false, "13:39", 4200, 32, wantMap))
            if (wantMap) {
                val me = north(300.0 - d)
                val jpeg = MapRenderer.render(me, 0.0, route, max(0, 30 - d / 10 - 1), 50)
                if (jpeg != null) FrameSender.send(c, jpeg)
                else { AppState.status = "Chưa vẽ được bản đồ: ${TileSource.lastError.ifBlank { "không có ô bản đồ" }}"; }
            }
            delay(2000)
        }
        a.send(c, Protocol.end())
    }
}
