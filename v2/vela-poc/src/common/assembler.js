import { b64decode } from './b64.js'

// Ghép các gói ảnh {f: khung, i: thứ tự, n: tổng, d: base64}. Khung mới đến thì bỏ khung dở dang.
export class ImageAssembler {
  constructor() { this.f = -1; this.n = 0; this.got = 0; this.parts = [] }

  // Trả về Uint8Array khi đủ gói, ngược lại null.
  push(m) {
    if (m.f !== this.f) { this.f = m.f; this.n = m.n; this.got = 0; this.parts = new Array(m.n) }
    if (m.i < 0 || m.i >= this.n || this.parts[m.i]) return null   // sai chỉ số hoặc gói lặp
    this.parts[m.i] = b64decode(m.d)
    this.got++
    if (this.got < this.n) return null
    let total = 0
    for (let i = 0; i < this.n; i++) total += this.parts[i].length
    const out = new Uint8Array(total)
    let o = 0
    for (let i = 0; i < this.n; i++) { out.set(this.parts[i], o); o += this.parts[i].length }
    this.parts = []; this.got = 0; this.n = 0   // khung này xong; gói lặp muộn sẽ bị coi là khung mới dở dang
    this.f = -1
    return out
  }
}
