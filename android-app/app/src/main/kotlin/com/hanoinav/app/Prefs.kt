package com.hanoinav.app

import android.content.Context
import android.content.SharedPreferences

/** Cấu hình lưu trên máy. Gọi Prefs.init(context) một lần ở Application/Activity. */
object Prefs {
    private lateinit var sp: SharedPreferences
    fun init(c: Context) { if (!::sp.isInitialized) sp = c.applicationContext.getSharedPreferences("hanoinav", Context.MODE_PRIVATE) }

    private fun s(k: String, d: String) = sp.getString(k, d) ?: d
    private fun i(k: String, d: Int) = sp.getInt(k, d)
    private fun b(k: String, d: Boolean) = sp.getBoolean(k, d)

    var deviceMac: String get() = s("mac", ""); set(v) = sp.edit().putString("mac", v.trim()).apply()
    var appId: String get() = s("appId", "com.hanoinav.band"); set(v) = sp.edit().putString("appId", v.trim()).apply()
    var mode: String get() = s("mode", "gmaps"); set(v) = sp.edit().putString("mode", v).apply()   // gmaps | inapp
    var arrowSize: Int get() = i("as", 96); set(v) = sp.edit().putInt("as", v).apply()
    var distSize: Int get() = i("ds", 44); set(v) = sp.edit().putInt("ds", v).apply()
    var nameSize: Int get() = i("ns", 22); set(v) = sp.edit().putInt("ns", v).apply()
    var accent: String get() = s("ac", "#E7B8FF"); set(v) = sp.edit().putString("ac", v).apply()
    var vibrate: Boolean get() = b("vib", true); set(v) = sp.edit().putBoolean("vib", v).apply()
    var keepOn: Boolean get() = b("keep", true); set(v) = sp.edit().putBoolean("keep", v).apply()
    /** 0 = tắt, 1 = Thông minh (ảnh bản đồ khi còn <= 300 m tới ngã rẽ), 2 = luôn bật (thử nghiệm, có thể nặng cho band) */
    var mapMode: Int get() = i("mapMode", 1); set(v) = sp.edit().putInt("mapMode", v).apply()
    var mapRange: Int get() = i("range", 150); set(v) = sp.edit().putInt("range", v).apply()        // mét nhìn xa phía trước
    var jpegQuality: Int get() = i("jq", 45); set(v) = sp.edit().putInt("jq", v).apply()
    var mapIntervalSec: Int get() = i("mi", 4); set(v) = sp.edit().putInt("mi", v).apply()
    var tileUrl: String get() = s("tileUrl", TILE_CARTO); set(v) = sp.edit().putString("tileUrl", v.trim()).apply()
    var tileKey: String get() = s("tileKey", ""); set(v) = sp.edit().putString("tileKey", v.trim()).apply()
    var stripVn: Boolean get() = b("strip", false); set(v) = sp.edit().putBoolean("strip", v).apply() // bỏ dấu tên đường
    const val TILE_CARTO = "https://basemaps.cartocdn.com/rastertiles/voyager/{z}/{x}/{y}.png?key={key}"
    const val TILE_OSM = "https://tile.openstreetmap.org/{z}/{x}/{y}.png"
}
