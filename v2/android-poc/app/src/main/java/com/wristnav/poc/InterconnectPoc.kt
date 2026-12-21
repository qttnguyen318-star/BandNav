package com.wristnav.poc

import android.content.Context
import android.util.Base64

// Khung PoC Giai đoạn 0: giữ chung packageName com.wristnav.poc với manifest.json của Vela
object InterconnectPoc {
    const val PACKAGE_NAME = "com.wristnav.poc"

    fun buildPingPayload(): ByteArray = """{"type":"ping"}""".toByteArray()

    fun buildImageChunks(pngBytes: ByteArray, chunkSize: Int = 4096): List<ByteArray> {
        val b64 = Base64.encodeToString(pngBytes, Base64.NO_WRAP)
        val result = mutableListOf<ByteArray>()
        result += """{"type":"img_start"}""".toByteArray()
        b64.chunked(chunkSize).forEach { part ->
            result += """{"type":"img_chunk","b64":"$part"}""".toByteArray()
        }
        result += """{"type":"img_end"}""".toByteArray()
        return result
    }

    fun sendPing(context: Context, nodeId: String, sendFn: (String, ByteArray) -> Unit) {
        sendFn(nodeId, buildPingPayload())
    }
}
