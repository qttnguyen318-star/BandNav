const fs = require('fs')
const src = fs.readFileSync(__dirname + '/../src/common/format.js', 'utf8').replace('export function', 'function')
const formatDistance = new Function(src + '\nreturn formatDistance')()
const cases = [[0, '0 m'], [42, '42 m'], [99, '99 m'], [100, '100 m'], [120, '100 m'], [125, '150 m'], [200, '200 m'], [446, '450 m'], [974, '950 m'], [975, '1,0 km'], [999, '1,0 km'], [1000, '1,0 km'], [1250, '1,3 km'], [6900, '6,9 km'], [12345, '12,3 km']]
for (const [m, want] of cases) {
  const got = formatDistance(m)
  if (got !== want) { console.log('FAIL', m, got, want); process.exit(1) }
}
console.log(cases.length + ' test khoảng cách đạt')
