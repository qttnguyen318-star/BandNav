package com.hanoinav.app

import navcore.Codec
import navcore.Cue
import navcore.NavState
import org.json.JSONObject
import java.text.Normalizer

/** Gói tin JSON gửi tới quick app trên band. Khóa ngắn khớp pages/index/index.ux. */
object Protocol {
    fun config(): String = JSONObject()
        .put("t", "c").put("as", Prefs.arrowSize).put("ds", Prefs.distSize).put("ns", Prefs.nameSize)
        .put("ac", Prefs.accent)
        .put("vib", if (Prefs.vibrate) 1 else 0).put("keep", if (Prefs.keepOn) 1 else 0).toString()

    fun nav(maneuver: Int, meters: Int, street: String, step: Int, cue: Cue, off: Boolean,
            eta: String, remainingM: Int, speedKmh: Int, hasMap: Boolean = false): String = JSONObject()
        .put("t", "n").put("m", maneuver).put("d", meters).put("s", clean(street)).put("i", step)
        .put("c", cue.code).put("o", if (off) 1 else 0).put("e", eta).put("r", remainingM).put("v", speedKmh).put("mp", if (hasMap) 1 else 0).toString()

    fun nav(s: NavState, eta: String, hasMap: Boolean = false) = nav(s.maneuver.code, s.metersToTurn, s.street, s.stepIndex, s.cue, s.offRoute, eta, s.remainingM, s.speedKmh, hasMap)

    fun end() = """{"t":"x"}"""

    fun clean(name: String): String {
        var n = name
        if (Prefs.stripVn) n = Normalizer.normalize(n, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").replace('đ', 'd').replace('Đ', 'D')
        return Codec.shortenStreet(n)
    }
}
