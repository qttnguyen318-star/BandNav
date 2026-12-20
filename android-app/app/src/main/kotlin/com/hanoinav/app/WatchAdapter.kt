package com.hanoinav.app

import android.content.Context
import android.content.Intent

/** Khai báo khả năng của đồng hồ, để thêm hãng khác mà không sửa lõi. */
data class WatchCaps(val name: String, val screenW: Int, val screenH: Int, val vibrate: Boolean, val canvas: Boolean, val mapW: Int = 0, val mapH: Int = 0)

interface WatchAdapter {
    val caps: WatchCaps
    /** true nếu đã phát được gói (không đảm bảo band đã nhận). */
    fun send(ctx: Context, payload: String): Boolean
}

/** Mi Band 9/10 qua Gadgetbridge (Intent API SEND_WATCH_APP_MESSAGE, mặc định tắt: phải bật trong cài đặt thiết bị của GB). */
object MiBandGbAdapter : WatchAdapter {
    override val caps = WatchCaps("Xiaomi Smart Band 9", 192, 490, vibrate = true, canvas = false, mapW = 184, mapH = 264)
    private const val ACTION = "nodomain.freeyourgadget.gadgetbridge.command.SEND_WATCH_APP_MESSAGE"
    val GB_PACKAGES = listOf("nodomain.freeyourgadget.gadgetbridge", "nodomain.freeyourgadget.gadgetbridge.nightly")

    fun findGb(ctx: Context): String? = GB_PACKAGES.firstOrNull {
        try { ctx.packageManager.getPackageInfo(it, 0); true } catch (e: Exception) { false }
    }

    var sent = 0
    override fun send(ctx: Context, payload: String): Boolean {
        val pkg = findGb(ctx) ?: return false
        val mac = Prefs.deviceMac
        if (mac.isBlank()) return false
        ctx.sendBroadcast(Intent(ACTION).setPackage(pkg)
            .putExtra("device", mac).putExtra("appId", Prefs.appId).putExtra("payload", payload))
        sent++
        return true
    }
}

object Watch { val adapter: WatchAdapter = MiBandGbAdapter }
