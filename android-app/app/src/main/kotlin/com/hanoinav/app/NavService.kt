package com.hanoinav.app

import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.location.*
import android.os.*
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import kotlinx.coroutines.*
import navcore.*
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.*

/** Chế độ bản đồ trong app: GPS 1 Hz -> NavEngine -> band. Chạy foreground service loại location. */
class NavService : Service(), LocationListener {
    companion object {
        var route: RouteResult? = null
        var dest: LatLng? = null
        fun start(c: Context) = c.startForegroundService(Intent(c, NavService::class.java))
        fun stop(c: Context) = c.stopService(Intent(c, NavService::class.java))
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var engine: NavEngine? = null
    private var total = 1.0
    private var lastHeading = 0.0
    private var lastReroute = 0L
    private var lastMapAt = 0L
    private var mapBusy = false
    private var lastSent = ""
    private var lastSentAt = 0L
    private val fmt = SimpleDateFormat("HH:mm", Locale.US)

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        Prefs.init(this)
        val r = route ?: run { stopSelf(); return START_NOT_STICKY }
        engine = NavEngine(r.route); total = max(1.0, engine!!.totalM)
        val ch = "nav"
        getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(ch, "Dẫn đường", NotificationManager.IMPORTANCE_LOW))
        val n = NotificationCompat.Builder(this, ch).setSmallIcon(android.R.drawable.ic_menu_directions)
            .setContentTitle("Đang dẫn đường lên band").setOngoing(true).build()
        ServiceCompat.startForeground(this, 1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        AppState.running = true
        Watch.adapter.send(this, Protocol.config())
        try {
            (getSystemService(LOCATION_SERVICE) as LocationManager)
                .requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, this, Looper.getMainLooper())
        } catch (e: SecurityException) { AppState.status = "Thiếu quyền vị trí"; stopSelf() }
        return START_NOT_STICKY
    }

    override fun onLocationChanged(loc: Location) {
        val e = engine ?: return
        val pos = LatLng(loc.latitude, loc.longitude)
        val h = e.pickHeading(if (loc.hasBearing()) loc.bearing.toDouble() else null, lastHeading, loc.speed.toDouble())
        lastHeading = h
        val s = e.update(pos, h, loc.speed.toDouble())
        val dur = route?.durationSec ?: 0.0
        val eta = fmt.format(Date(System.currentTimeMillis() + (dur * (s.remainingM / total)).toLong() * 1000))

        val mode = Prefs.mapMode
        val wantMap = !s.offRoute && (mode == 2 || mode == 1 && s.metersToTurn <= 300)
        val payload = Protocol.nav(s, eta, wantMap)
        val now = System.currentTimeMillis()
        // chỉ gửi khi đổi hoặc quá 3 giây: tiết kiệm pin band
        if (s.cue != Cue.NONE || payload != lastSent && now - lastSentAt >= 1000 || now - lastSentAt >= 3000) {
            Watch.adapter.send(this, payload); lastSent = payload; lastSentAt = now
        }
        AppState.lastText = "${formatDistance(s.metersToTurn)} · ${s.street}"

        if (wantMap && !mapBusy && now - lastMapAt >= Prefs.mapIntervalSec * 1000L) {
            lastMapAt = now; mapBusy = true
            val r = route; val limit = speedLimitNow(s.stepIndex)
            scope.launch {
                try {
                    if (r != null) {
                        val jpeg = MapRenderer.render(pos, h, r.route, s.segIndex, limit)
                        if (jpeg != null) FrameSender.send(this@NavService, jpeg)
                        else AppState.status = "Chưa vẽ được bản đồ: ${TileSource.lastError.ifBlank { "không có ô bản đồ" }}"
                    }
                } finally { mapBusy = false }
            }
        }

        if (s.offRoute && now - lastReroute > 10_000) { lastReroute = now; reroute(pos) }
        if (s.maneuver == Maneuver.ARRIVE && s.metersToTurn < 20) { Watch.adapter.send(this, Protocol.end()); stopSelf() }
    }

    private fun speedLimitNow(stepIndex: Int): Int {
        val r = route ?: return 0
        return if (stepIndex <= 0) r.startSpeedLimit else r.route.steps.getOrNull(stepIndex - 1)?.speedLimit ?: 0
    }

    private fun reroute(from: LatLng) {
        val d = dest ?: return
        AppState.status = "Đang tính lại tuyến…"
        scope.launch {
            try {
                val r = withContext(Dispatchers.IO) { Valhalla.route(from, d) }
                route = r; engine = NavEngine(r.route); total = max(1.0, engine!!.totalM)
                AppState.status = "Đã tính lại"
            } catch (ex: Exception) { AppState.status = "Tính lại lỗi: ${ex.message}" }
        }
    }

    override fun onDestroy() {
        try { (getSystemService(LOCATION_SERVICE) as LocationManager).removeUpdates(this) } catch (e: Exception) {}
        Watch.adapter.send(this, Protocol.end())
        AppState.running = false
        scope.cancel()
        super.onDestroy()
    }
}
