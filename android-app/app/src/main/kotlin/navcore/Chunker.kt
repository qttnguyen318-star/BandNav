package navcore

import java.util.Base64

/** Chia ảnh thành các gói JSON nhỏ: {"t":"I","f":khung,"i":số thứ tự,"n":tổng,"d":base64}. Mỗi gói giải mã độc lập. */
object Chunker {
    /** rawBytes phải chia hết cho 3 để mỗi gói base64 không có phần đệm giữa chừng. */
    fun split(frameId: Int, data: ByteArray, rawBytes: Int = 450): List<String> {
        require(rawBytes % 3 == 0) { "rawBytes phải chia hết cho 3" }
        val n = (data.size + rawBytes - 1) / rawBytes
        val enc = Base64.getEncoder()
        return (0 until n).map { i ->
            val part = data.copyOfRange(i * rawBytes, minOf(data.size, (i + 1) * rawBytes))
            """{"t":"I","f":$frameId,"i":$i,"n":$n,"d":"${enc.encodeToString(part)}"}"""
        }
    }
}
