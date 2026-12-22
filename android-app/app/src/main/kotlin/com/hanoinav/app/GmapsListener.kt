package com.hanoinav.app

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import navcore.*

/** Chế độ Google Maps: đọc thông báo chỉ đường và đẩy lên band. Đặt ngôn ngữ Google Maps = English (US). */
class GmapsListener : NotificationListenerService() {
    private val cues = CueTracker()
    private var lastPayload = ""
    private var lastSentAt = 0L

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName != "com.google.android.apps.maps") return
        Prefs.init(this)
        if (Prefs.mode != "gmaps") return
        val ex = sbn.notification.extras
        fun f(k: String) = ex.getCharSequence(k)?.toString() ?: ""
        val title = f(Notification.EXTRA_TITLE); val text = f(Notification.EXTRA_TEXT)
        val sub = f(Notification.EXTRA_SUB_TEXT); val big = f(Notification.EXTRA_BIG_TEXT)
        val all = listOf(title, text, big).joinToString(" | ")
        val d = GmapsParser.parseDistanceM(title) ?: GmapsParser.parseDistanceM(text) ?: return
        val man = GmapsParser.parseManeuver(all)
        val street = GmapsParser.parseStreet(all).ifBlank { text.replace(Regex("""\d+([.,]\d+)?\s*(km|m|mi|ft|yd)\b"""), "").trim(' ', '·', '-', ',') }
        val eta = Regex("""\b\d{1,2}:\d{2}\b""").find("$sub $text $big")?.value ?: ""
        val remaining = GmapsParser.allDistancesM(sub).lastOrNull() ?: 0
        val cue = cues.update((man.code.toString() + street).hashCode(), d)

        val payload = Protocol.nav(man.code, d, street, (man.code.toString() + street).hashCode() and 0xFF, cue, false, eta, remaining, 0)
        val now = System.currentTimeMillis()
        if (payload == lastPayload && now - lastSentAt < 3000) return   // Maps hay đăng lại thông báo giống hệt
        lastPayload = payload; lastSentAt = now
        AppState.lastText = "${formatDistance(d)} · $street"
        Watch.adapter.send(this, payload)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (sbn.packageName != "com.google.android.apps.maps" || Prefs.mode != "gmaps") return
        lastPayload = ""
        Watch.adapter.send(this, Protocol.end())
    }
}
