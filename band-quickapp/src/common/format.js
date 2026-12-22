// Phải khớp navcore/DistanceFormat.kt
export function formatDistance(meters) {
  const m = Math.round(meters)
  if (m < 100) return m + ' m'
  if (m < 1000) {
    const r = Math.floor((m + 25) / 50) * 50
    return r < 1000 ? r + ' m' : '1,0 km'
  }
  const t = Math.floor((m + 50) / 100)
  return Math.floor(t / 10) + ',' + (t % 10) + ' km'
}
