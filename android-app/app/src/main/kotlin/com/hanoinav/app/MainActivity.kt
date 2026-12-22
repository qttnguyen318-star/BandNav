package com.hanoinav.app

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import navcore.Maneuver
import navcore.formatDistance

val Lilac = Color(0xFFB69BF5); val Pink = Color(0xFFF4A6D7); val Bg = Color(0xFFFBF5FF); val Card = Color(0xFFF1E6FF)

class MainActivity : ComponentActivity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Prefs.init(this)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Lilac, secondary = Pink, background = Bg, surface = Bg, onPrimary = Color.White)) {
                Surface(Modifier.fillMaxSize(), color = Bg) { Root() }
            }
        }
    }
}

@Composable
fun Root() {
    var tab by remember { mutableIntStateOf(0) }
    Scaffold(
        containerColor = Bg,
        bottomBar = {
            NavigationBar(containerColor = Card) {
                listOf("Directions" to "🧭", "Screen" to "⌚", "Device" to "🔗").forEachIndexed { i, (t, e) ->
                    NavigationBarItem(selected = tab == i, onClick = { tab = i }, icon = { Text(e) }, label = { Text(t) })
                }
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) { 0 -> DirectionsTab(); 1 -> ScreenTab(); else -> DeviceTab() }
        }
    }
}

// ---------- trạng thái hệ thống ----------
fun notifAccess(c: Context) = NotificationManagerCompat.getEnabledListenerPackages(c).contains(c.packageName)
fun hasLoc(c: Context) = ContextCompat.checkSelfPermission(c, Manifest.permission.ACCESS_FINE_LOCATION) == 0
fun batteryOk(c: Context) = (c.getSystemService(Context.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(c.packageName)

@Composable fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).clip(RoundedCornerShape(20.dp)).background(Card).padding(16.dp)) {
        Text(title, fontSize = 16.sp, color = Color(0xFF5B3FA0)); Spacer(Modifier.height(8.dp)); content()
    }
}
@Composable fun Check(ok: Boolean, text: String, action: String? = null, onClick: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(if (ok) "✅" else "⬜", Modifier.padding(end = 8.dp)); Text(text, Modifier.weight(1f), fontSize = 14.sp)
        if (!ok && action != null) TextButton(onClick = onClick) { Text(action) }
    }
}

// ---------- Tab 1: Directions ----------
@Composable
fun DirectionsTab() {
    val c = LocalContext.current; val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf(Prefs.mode) }
    var q by remember { mutableStateOf("") }
    var link by remember { mutableStateOf("") }
    var tick by remember { mutableIntStateOf(0) }
    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { tick++ }
    val gb = MiBandGbAdapter.findGb(c) != null
    val missing = !notifAccess(c) && mode == "gmaps" || !hasLoc(c) && mode == "inapp" || !gb || Prefs.deviceMac.isBlank()

    Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
        Text("Directions", fontSize = 26.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp), color = Color(0xFF5B3FA0))
        key(tick) {
            Section(if (missing) "Còn thiếu vài bước thiết lập" else "Sẵn sàng") {
                Check(gb, "Đã cài Gadgetbridge (bản có Intent API gửi tin cho app trên band)")
                Check(Prefs.deviceMac.isNotBlank(), "Đã nhập địa chỉ MAC của band (tab Device)")
                if (mode == "gmaps") Check(notifAccess(c), "Quyền đọc thông báo (để lấy chỉ dẫn Google Maps)", "Cấp") { c.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                else Check(hasLoc(c), "Quyền vị trí", "Cấp") { perm.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.POST_NOTIFICATIONS)) }
                Check(batteryOk(c), "Không giới hạn pin (tránh HyperOS ngắt nền)", "Cấp") {
                    c.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${c.packageName}")))
                }
            }
        }
        Section("Chế độ dẫn đường") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(mode == "gmaps", { mode = "gmaps"; Prefs.mode = "gmaps" }, { Text("Use Google Maps") })
                FilterChip(mode == "inapp", { mode = "inapp"; Prefs.mode = "inapp" }, { Text("Bản đồ trong app") })
            }
            if (mode == "gmaps") {
                Spacer(Modifier.height(8.dp))
                Text("Mở Google Maps, bấm Bắt đầu. App đọc thông báo chỉ đường và đẩy lên band. Đặt ngôn ngữ Google Maps là English (US).", fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Button(onClick = { c.packageManager.getLaunchIntentForPackage("com.google.android.apps.maps")?.let { c.startActivity(it) } }) { Text("Mở Google Maps") }
            }
        }
        if (mode == "inapp") {
            Section("Điểm đến (xe máy)") {
                OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), label = { Text("Tìm địa điểm") }, singleLine = true)
                Button(onClick = {
                    scope.launch {
                        AppState.status = "Đang tìm…"
                        try { AppState.results = withContext(Dispatchers.IO) { Photon.search(q, Actions.lastKnown(c) ?: Actions.HANOI) }; AppState.status = if (AppState.results.isEmpty()) "Không thấy kết quả: thử dán link Google Maps" else "" }
                        catch (e: Exception) { AppState.status = "Lỗi tìm: ${e.message}" }
                    }
                }, Modifier.padding(top = 6.dp)) { Text("Tìm") }
                AppState.results.forEach { p ->
                    Text(p.name, Modifier.fillMaxWidth().clickable { AppState.dest = p; AppState.results = emptyList() }.padding(vertical = 8.dp), fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(link, { link = it }, Modifier.fillMaxWidth(), label = { Text("Hoặc dán link Google Maps") }, singleLine = true)
                Button(onClick = {
                    scope.launch {
                        val p = withContext(Dispatchers.IO) { LinkResolver.resolve(link) }
                        if (p != null) { AppState.dest = p; AppState.status = "" } else AppState.status = "Không đọc được tọa độ từ link"
                    }
                }, Modifier.padding(top = 6.dp)) { Text("Lấy điểm từ link") }
                AppState.dest?.let { Text("Đã chọn: ${it.name}", Modifier.padding(top = 8.dp), color = Color(0xFF5B3FA0)) }
            }
            Section("Chạy") {
                if (!AppState.running) Button(onClick = { scope.launch { Actions.begin(c) } }, enabled = !AppState.busy && AppState.dest != null) { Text("Bắt đầu dẫn đường") }
                else Button(onClick = { NavService.stop(c) }, colors = ButtonDefaults.buttonColors(containerColor = Pink)) { Text("Dừng") }
                if (AppState.lastText.isNotBlank()) Text(AppState.lastText, Modifier.padding(top = 6.dp), fontSize = 13.sp)
            }
        }
        if (AppState.status.isNotBlank()) Text(AppState.status, Modifier.padding(horizontal = 20.dp), fontSize = 13.sp)
        Text("Bản đồ © OpenStreetMap contributors (ODbL). Tuyến: Valhalla (FOSSGIS). Tìm kiếm: Photon (komoot). Chỉ mang tính tham khảo, luôn theo biển báo.",
            Modifier.padding(20.dp), fontSize = 11.sp, color = Color.Gray)
    }
}

// ---------- Tab 2: Screen ----------
val accents = listOf("#E7B8FF", "#FFB3D9", "#B8D8FF", "#FFFFFF", "#FFE08A")

@Composable
fun ScreenTab() {
    val c = LocalContext.current; val scope = rememberCoroutineScope()
    var arrow by remember { mutableFloatStateOf(Prefs.arrowSize.toFloat()) }
    var dist by remember { mutableFloatStateOf(Prefs.distSize.toFloat()) }
    var name by remember { mutableFloatStateOf(Prefs.nameSize.toFloat()) }
    var accent by remember { mutableStateOf(Prefs.accent) }
    var vib by remember { mutableStateOf(Prefs.vibrate) }
    var keep by remember { mutableStateOf(Prefs.keepOn) }
    var mapMode by remember { mutableIntStateOf(Prefs.mapMode) }
    var range by remember { mutableFloatStateOf(Prefs.mapRange.toFloat()) }
    var quality by remember { mutableFloatStateOf(Prefs.jpegQuality.toFloat()) }
    var interval by remember { mutableFloatStateOf(Prefs.mapIntervalSec.toFloat()) }
    var tileKey by remember { mutableStateOf(Prefs.tileKey) }
    var tileUrl by remember { mutableStateOf(Prefs.tileUrl) }
    var strip by remember { mutableStateOf(Prefs.stripVn) }
    val k = 0.8f   // tỉ lệ xem trước: 192 px thiết kế -> 154 dp

    Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
        Text("Screen", fontSize = 26.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp), color = Color(0xFF5B3FA0))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Column(Modifier.width((192 * k).dp).height((420 * k).dp).clip(RoundedCornerShape(28.dp)).background(Color.Black).border(2.dp, Lilac, RoundedCornerShape(28.dp)).padding(top = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text("● Đang dẫn đường", fontSize = 10.sp, color = Color(0xFF9A9AA6))
                Image(painterResource(R.drawable.m2), null, Modifier.padding(top = 6.dp).size((arrow * k).dp))
                Text(formatDistance(200), fontSize = (dist * k).sp, color = Color(android.graphics.Color.parseColor(accent)))
                Text("Nguyen Chi Thanh", fontSize = (name * k).sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                if (mapMode > 0) Box(Modifier.padding(top = 8.dp).size((176 * k).dp, (110 * k).dp).background(Color(0xFFE9E3F3), RoundedCornerShape(8.dp)).border(1.dp, Color(0xFF3A3A46), RoundedCornerShape(8.dp)))
                Text("Đến 13:39  ${formatDistance(4200)}", fontSize = 10.sp, color = Color(0xFF9A9AA6), modifier = Modifier.padding(top = 6.dp))
            }
        }
        Section("Tùy chỉnh hiển thị") {
            Text("Cỡ mũi tên ${arrow.toInt()}"); Slider(arrow, { arrow = it; Prefs.arrowSize = it.toInt() }, valueRange = 56f..120f)
            Text("Cỡ số mét ${dist.toInt()}"); Slider(dist, { dist = it; Prefs.distSize = it.toInt() }, valueRange = 28f..56f)
            Text("Cỡ tên đường ${name.toInt()}"); Slider(name, { name = it; Prefs.nameSize = it.toInt() }, valueRange = 16f..28f)
            Text("Màu nhấn")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                accents.forEach { hex ->
                    Box(Modifier.size(34.dp).clip(CircleShape).background(Color(android.graphics.Color.parseColor(hex)))
                        .border(if (hex == accent) 3.dp else 1.dp, if (hex == accent) Color(0xFF5B3FA0) else Color.Gray, CircleShape)
                        .clickable { accent = hex; Prefs.accent = hex })
                }
            }
            @Composable fun sw(t: String, v: Boolean, on: (Boolean) -> Unit) = Row(verticalAlignment = Alignment.CenterVertically) { Text(t, Modifier.weight(1f)); Switch(v, on) }
            sw("Rung khi sắp rẽ (1/2/3 nhịp ở 200/100/50 m)", vib) { vib = it; Prefs.vibrate = it }
            sw("Giữ màn hình band sáng", keep) { keep = it; Prefs.keepOn = it }
            sw("Bỏ dấu tên đường (nếu band không hiện được tiếng Việt)", strip) { strip = it; Prefs.stripVn = it }
        }
        Section("Bản đồ trên band (chỉ ở chế độ bản đồ trong app)") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(mapMode == 0, { mapMode = 0; Prefs.mapMode = 0 }, { Text("Tắt") })
                FilterChip(mapMode == 1, { mapMode = 1; Prefs.mapMode = 1 }, { Text("Thông minh") })
                FilterChip(mapMode == 2, { mapMode = 2; Prefs.mapMode = 2 }, { Text("Luôn bật") })
            }
            Text(when (mapMode) { 0 -> "Chỉ mũi tên, số mét, tên đường."; 1 -> "Thêm ảnh bản đồ khi còn ≤ 300 m tới ngã rẽ."; else -> "Ảnh bản đồ suốt tuyến: thử nghiệm, nặng cho band và pin." }, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            Text("Nhìn xa ${range.toInt()} m"); Slider(range, { range = it; Prefs.mapRange = it.toInt() }, valueRange = 80f..300f)
            Text("Chất lượng ảnh ${quality.toInt()} (thấp = nhẹ, gửi nhanh)"); Slider(quality, { quality = it; Prefs.jpegQuality = it.toInt() }, valueRange = 25f..80f)
            Text("Làm mới ảnh mỗi ${interval.toInt()} giây"); Slider(interval, { interval = it; Prefs.mapIntervalSec = it.toInt() }, valueRange = 2f..10f)
            Text("Nguồn ô bản đồ", Modifier.padding(top = 8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(tileUrl == Prefs.TILE_CARTO, { tileUrl = Prefs.TILE_CARTO; Prefs.tileUrl = Prefs.TILE_CARTO }, { Text("CARTO (cần khóa)") })
                FilterChip(tileUrl == Prefs.TILE_OSM, { tileUrl = Prefs.TILE_OSM; Prefs.tileUrl = Prefs.TILE_OSM }, { Text("OSM chuẩn") })
            }
            OutlinedTextField(tileKey, { tileKey = it; Prefs.tileKey = it }, Modifier.fillMaxWidth().padding(top = 6.dp), label = { Text("Khóa API CARTO (miễn phí)") }, singleLine = true)
            TextButton(onClick = { c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://carto.com/basemaps/apikey"))) }) { Text("Xin khóa miễn phí") }
            Text("CARTO: miễn phí tới 5 triệu ô/tháng, dùng phi thương mại, phải giữ ghi nguồn. OSM chuẩn chỉ nên dùng nhẹ theo chính sách của OSMF. © OpenStreetMap contributors, © CARTO.", fontSize = 11.sp, color = Color.Gray)
        }
        Section("Đẩy lên đồng hồ") {
            Button(onClick = { Watch.adapter.send(c, Protocol.config()) }) { Text("Gửi cấu hình xuống band") }
            Button(onClick = { scope.launch { Actions.demo(c) } }, Modifier.padding(top = 6.dp)) { Text("Hiện thử trên band (không cần ra đường)") }
        }
    }
}

// ---------- Tab 3: Device ----------
@Composable
fun DeviceTab() {
    val c = LocalContext.current
    var mac by remember { mutableStateOf(Prefs.deviceMac) }
    var appId by remember { mutableStateOf(Prefs.appId) }
    var tick by remember { mutableIntStateOf(0) }
    val gb = MiBandGbAdapter.findGb(c)
    Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
        Text("Device", fontSize = 26.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp), color = Color(0xFF5B3FA0))
        Section("Kết nối: Via Gadgetbridge") {
            Check(gb != null, if (gb != null) "Tìm thấy $gb" else "Chưa cài Gadgetbridge")
            OutlinedTextField(mac, { mac = it; Prefs.deviceMac = it }, Modifier.fillMaxWidth(), label = { Text("Địa chỉ MAC của band (AA:BB:CC:DD:EE:FF)") }, singleLine = true)
            OutlinedTextField(appId, { appId = it; Prefs.appId = it }, Modifier.fillMaxWidth().padding(top = 6.dp), label = { Text("Package app trên band") }, singleLine = true)
            Text("Đã phát ${MiBandGbAdapter.sent} gói tới Gadgetbridge", Modifier.padding(top = 6.dp), fontSize = 12.sp)
            if (AppState.mapStat.isNotBlank()) Text(AppState.mapStat, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                Button(onClick = { gb?.let { p -> c.packageManager.getLaunchIntentForPackage(p)?.let(c::startActivity) } }, enabled = gb != null) { Text("Mở Gadgetbridge") }
                Button(onClick = { Watch.adapter.send(c, Protocol.end()); tick++ }) { Text("Gửi thử") }
            }
        }
        Section("App trên band") {
            Text("Cài file com.hanoinav.band.*.rpk lên band bằng Gadgetbridge: Thiết bị → App management → cài .rpk. Rồi bật: Cài đặt thiết bị → Developer → Intent API → cho phép gửi tin tới app trên đồng hồ.", fontSize = 13.sp)
            Button(onClick = { Watch.adapter.send(c, Protocol.end()) }, Modifier.padding(top = 8.dp)) { Text("Đóng nhanh màn hình dẫn đường trên band") }
        }
        Section("Chạy nền (HyperOS / Android)") {
            Text("Nếu không làm các bước này, hệ thống sẽ ngắt kết nối khi tắt màn hình.", fontSize = 13.sp)
            Button(onClick = { c.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${c.packageName}"))) }, Modifier.padding(top = 6.dp)) { Text("1. Không giới hạn pin") }
            Button(onClick = {
                try { c.startActivity(Intent().setComponent(ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"))) }
                catch (e: Exception) { c.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${c.packageName}"))) }
            }, Modifier.padding(top = 6.dp)) { Text("2. Tự khởi chạy (Xiaomi)") }
            Button(onClick = { c.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }, Modifier.padding(top = 6.dp)) { Text("3. Quyền đọc thông báo") }
            Text("4. Mở màn hình đa nhiệm, giữ thẻ Hanoi Nav và chọn Khóa.", Modifier.padding(top = 6.dp), fontSize = 13.sp)
        }
    }
}
