import { SLOTS, STATUS_COLOR, WEEKDAYS, WEEKDAY_SHORT, money } from '../format.js'

/** Monthly / daily / per-visit rate inputs (staff sign-up and profile). */
export function RateFields({ form, set }) {
  return (
    <fieldset>
      <legend>Your charges (₹). Fill in the ones that apply.</legend>
      <div className="rate-inputs">
        <label>Per month<span className="hint">regular work</span>
          <input type="number" min={0} inputMode="numeric" value={form.expectedMonthlyRate ?? ''} onChange={set('expectedMonthlyRate')} placeholder="e.g. 3000" />
        </label>
        <label>Per day<span className="hint">temporary / 1 day</span>
          <input type="number" min={0} inputMode="numeric" value={form.dailyRate ?? ''} onChange={set('dailyRate')} placeholder="e.g. 150" />
        </label>
        <label>Per visit<span className="hint">one-time job</span>
          <input type="number" min={0} inputMode="numeric" value={form.perVisitRate ?? ''} onChange={set('perVisitRate')} placeholder="e.g. 250" />
        </label>
      </div>
    </fieldset>
  )
}

/** Toggle buttons for working days and free time slots. */
export function AvailabilityFields({ workingDays, freeSlots, onChange }) {
  const toggle = (list, v) => (list.includes(v) ? list.filter((x) => x !== v) : [...list, v])
  return (
    <fieldset>
      <legend>When can you work?</legend>
      <div className="small muted">Working days</div>
      <div className="toggle-row">
        {WEEKDAYS.map((d) => (
          <button type="button" key={d} className={`toggle ${workingDays.includes(d) ? 'on' : ''}`}
            onClick={() => onChange({ workingDays: toggle(workingDays, d), freeSlots })}>
            {WEEKDAY_SHORT[d]}
          </button>
        ))}
      </div>
      <div className="small muted">Free for new work in the</div>
      <div className="toggle-row">
        {Object.entries(SLOTS).map(([k, label]) => (
          <button type="button" key={k} className={`toggle wide ${freeSlots.includes(k) ? 'on' : ''}`}
            onClick={() => onChange({ workingDays, freeSlots: toggle(freeSlots, k) })}>
            {label}
          </button>
        ))}
      </div>
    </fieldset>
  )
}

/** "₹3,000/month · ₹150/day · ₹250/visit". The rate that fits `highlight` (booking type) is emphasised. */
export function Rates({ staff, highlight }) {
  const items = [
    ['REGULAR', staff.expectedMonthlyRate, 'month'],
    ['TEMPORARY', staff.dailyRate, 'day'],
    ['ONE_TIME', staff.perVisitRate, 'visit'],
  ].filter(([, v]) => v != null)
  if (!items.length) return <div className="small muted">Rates not listed. Discuss directly.</div>
  return (
    <div className="rates">
      {items.map(([type, v, unit]) => (
        <span key={type} className={`rate ${highlight === type ? 'hl' : ''}`}>
          <b>{money(v)}</b>/{unit}
        </span>
      ))}
    </div>
  )
}

/** 7 small day tiles from the searched date: green = available, grey = weekly off, orange = leave, red = fully booked. */
export function WeekStrip({ days }) {
  if (!days?.length) return null
  const label = { AVAILABLE: 'Available', OFF_DAY: 'Weekly off', ON_LEAVE: 'On leave', FULLY_BOOKED: 'Fully booked' }
  return (
    <div className="week-strip" aria-label="Availability for the next 7 days">
      {days.map((d, i) => {
        const date = new Date(d.date)
        return (
          <div key={d.date} className={`day ${STATUS_COLOR[d.status]} ${i === 0 ? 'first' : ''}`}
            title={`${date.toLocaleDateString('en-IN', { weekday: 'long', day: 'numeric', month: 'short' })}: ${label[d.status]}`}>
            <span className="wd">{date.toLocaleDateString('en-IN', { weekday: 'narrow' })}</span>
            <span className="dn">{date.getDate()}</span>
          </div>
        )
      })}
    </div>
  )
}

export function FreeSlots({ slots }) {
  if (!slots?.length) return null
  return <div className="small">Free in the: {slots.map((s) => SLOTS[s]).join(' · ')}</div>
}
