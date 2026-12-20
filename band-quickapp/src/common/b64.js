// Giải mã base64 thuần JS (không dựa vào atob, vì runtime của band có thể không có).
const T = {}
const A = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/'
for (let i = 0; i < A.length; i++) T[A.charAt(i)] = i

export function b64decode(s) {
  let len = s.length
  while (len > 0 && s.charAt(len - 1) === '=') len--
  const out = new Uint8Array(Math.floor(len * 3 / 4))
  let o = 0, buf = 0, bits = 0
  for (let i = 0; i < len; i++) {
    const v = T[s.charAt(i)]
    if (v === undefined) continue
    buf = (buf << 6) | v
    bits += 6
    if (bits >= 8) {
      bits -= 8
      out[o++] = (buf >> bits) & 0xFF
      buf &= (1 << bits) - 1
    }
  }
  return o === out.length ? out : out.subarray(0, o)
}
