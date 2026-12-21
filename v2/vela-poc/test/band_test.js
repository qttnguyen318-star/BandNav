const fs = require('fs')
const load = (p) => fs.readFileSync(p, 'utf8')
const b64src = load(__dirname + '/../src/common/b64.js').replace('export function', 'function')
const asmsrc = load(__dirname + '/../src/common/assembler.js').replace(/import .*\n/, '').replace('export class', 'class')
const { b64decode, ImageAssembler } = new Function(b64src + '\n' + asmsrc + '\nreturn { b64decode, ImageAssembler }')()
let n = 0
const eq = (name, cond) => { if (!cond) { console.log('FAIL', name); process.exit(1) } n++; console.log('ok   ', name) }
const crypto = require('crypto')

// 1) giải mã base64 với mọi độ dài 0..70 (có đệm '=')
let all = true
for (let L = 0; L <= 70; L++) {
  const buf = crypto.randomBytes(L), dec = b64decode(buf.toString('base64'))
  if (Buffer.compare(Buffer.from(dec), buf) !== 0) { all = false; console.log('lỗi ở độ dài', L) }
}
eq('b64decode đúng với độ dài 0..70', all)

// 2) tách ảnh 7001 byte như phía điện thoại (450 byte/gói), ghép lại
const img = crypto.randomBytes(7001), RAW = 450
const chunks = []
for (let i = 0; i * RAW < img.length; i++) chunks.push({ t: 'I', f: 5, i, n: Math.ceil(img.length / RAW), d: img.subarray(i * RAW, (i + 1) * RAW).toString('base64') })
let asm = new ImageAssembler(), res = null
for (const c of chunks) { const r = asm.push(c); if (r) res = r }
eq('Ghép đúng thứ tự', res && Buffer.compare(Buffer.from(res), img) === 0)

// 3) lộn xộn + lặp gói
asm = new ImageAssembler(); res = null
const shuffled = chunks.slice().sort(() => Math.random() - 0.5)
for (const c of shuffled.concat(shuffled.slice(0, 3))) { const r = asm.push(c); if (r && !res) res = r }
eq('Ghép đúng khi lộn thứ tự và lặp gói', res && Buffer.compare(Buffer.from(res), img) === 0)

// 4) khung dở dang bị bỏ khi có khung mới
asm = new ImageAssembler()
asm.push({ ...chunks[0], f: 6 }); asm.push({ ...chunks[1], f: 6 })
res = null
for (const c of chunks) { const r = asm.push({ ...c, f: 7 }); if (r) res = r }
eq('Khung mới thay khung dở dang', res && Buffer.compare(Buffer.from(res), img) === 0)

// 5) thiếu 1 gói thì không bao giờ trả ảnh
asm = new ImageAssembler(); res = null
for (const c of chunks.slice(0, -1)) { const r = asm.push(c); if (r) res = r }
eq('Thiếu gói thì không trả ảnh hỏng', res === null)
console.log(n + ' test đạt')
