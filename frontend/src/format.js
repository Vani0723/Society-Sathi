export const CATEGORIES = {
  COOK: { label: 'Cook', icon: '🍳' },
  MAID: { label: 'Maid', icon: '🧹' },
  ELECTRICIAN: { label: 'Electrician', icon: '💡' },
  PLUMBER: { label: 'Plumber', icon: '🔧' },
  CARPENTER: { label: 'Carpenter', icon: '🪚' },
  OTHER_REPAIR: { label: 'Other repair', icon: '🛠️' },
}

export const catLabel = (c) => `${CATEGORIES[c]?.icon ?? ''} ${CATEGORIES[c]?.label ?? c}`

export const fmtTime = (iso) =>
  iso ? new Date(iso).toLocaleTimeString('en-IN', { hour: 'numeric', minute: '2-digit' }) : '—'

/** "8 Dec", or "1 Jun 2025" when not in the current year. */
export const fmtDate = (iso) => {
  if (!iso) return '—'
  const d = new Date(iso)
  const opts = { day: 'numeric', month: 'short', ...(d.getFullYear() !== new Date().getFullYear() && { year: 'numeric' }) }
  return d.toLocaleDateString('en-IN', opts)
}

export const fmtDateTime = (iso) =>
  iso ? new Date(iso).toLocaleString('en-IN', { day: 'numeric', month: 'short', hour: 'numeric', minute: '2-digit' }) : '—'

/** yyyy-mm-dd in local time, for <input type="date"> */
export const isoDay = (d = new Date()) => {
  const z = new Date(d.getTime() - d.getTimezoneOffset() * 60000)
  return z.toISOString().slice(0, 10)
}

export const duration = (from, to) => {
  if (!from || !to) return ''
  const mins = Math.round((new Date(to) - new Date(from)) / 60000)
  return mins < 60 ? `${mins} min` : `${Math.floor(mins / 60)} h ${mins % 60} min`
}

// ---------------------------------------------------------------- staff rates & availability

export const WEEKDAYS = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY']
export const WEEKDAY_SHORT = { MONDAY: 'Mon', TUESDAY: 'Tue', WEDNESDAY: 'Wed', THURSDAY: 'Thu', FRIDAY: 'Fri', SATURDAY: 'Sat', SUNDAY: 'Sun' }
export const SLOTS = { MORNING: '🌅 Morning', AFTERNOON: '☀️ Afternoon', EVENING: '🌆 Evening' }

/** JS getDay() (0 = Sunday) → Java DayOfWeek name. */
export const dayName = (date) => WEEKDAYS[(new Date(date).getDay() + 6) % 7]

export const money = (n) => (n == null ? null : `₹${Number(n).toLocaleString('en-IN')}`)

/** Human text for a staff member's status on a date. */
export function statusText(staff, date) {
  switch (staff.statusOnDate) {
    case 'AVAILABLE': return `Available on ${fmtWeekday(date)}`
    case 'OFF_DAY': return `Off on ${WEEKDAY_SHORT[dayName(date)]}days`
    case 'ON_LEAVE': return `On leave till ${fmtDate(staff.leaveUntil)}`
    case 'FULLY_BOOKED':
      if (!staff.availableForWork) return 'Not taking new work right now'
      if (isRepair(staff.category)) return `Fully booked on ${fmtWeekday(date)} (${staff.maxJobsPerDay} jobs a day)`
      return `Works for ${staff.maxFlats} flats, no room for more`
    default: return ''
  }
}

export const STATUS_COLOR = { AVAILABLE: 'green', OFF_DAY: 'grey', ON_LEAVE: 'orange', FULLY_BOOKED: 'red' }

export const fmtWeekday = (iso) =>
  new Date(iso).toLocaleDateString('en-IN', { weekday: 'short', day: 'numeric', month: 'short' })

/** Days from start to end (inclusive) on which the staff member works. */
export function workingDaysBetween(start, end, workingDays) {
  if (!start || !end) return 0
  let n = 0
  for (let d = new Date(start); d <= new Date(end); d.setDate(d.getDate() + 1)) {
    if (workingDays.includes(dayName(d))) n++
  }
  return n
}

/** "08:00:00" → "8:00 AM" */
export function fmtClock(t) {
  if (!t) return ''
  const [h, m] = t.split(':').map(Number)
  return `${((h + 11) % 12) + 1}:${String(m).padStart(2, '0')} ${h < 12 ? 'AM' : 'PM'}`
}

/** "8:00 AM & 7:00 PM · about an hour", or the old free-text timing. */
export function visitText(e) {
  const times = [e.visitTime, e.secondVisitTime].filter(Boolean).map(fmtClock).join(' & ')
  return [times, e.timing].filter(Boolean).join(' · ')
}

/** Cooks and maids 7 AM – 9 PM, repair workers 9 AM – 9 PM (the server checks the same rule). */
export const isRepair = (category) => category !== 'COOK' && category !== 'MAID'
export const workWindow = (category) => (isRepair(category) ? ['09:00', '21:00'] : ['07:00', '21:00'])
