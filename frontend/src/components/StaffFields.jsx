import { Clock, House, Wrench } from 'lucide-react'
import { Ic } from './icons.jsx'
import { SLOTS, STATUS_COLOR, WEEKDAYS, WEEKDAY_SHORT, fmtClock, isRepair, money, workWindow } from '../format.js'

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
/**
 * The staff member's rates. Read-only by default; with `onSelect` each rate is a button and
 * `selected` is the chosen booking type (one at a time). `isOpen(type)` says whether it can be picked.
 */
export function Rates({ staff, highlight, selected, onSelect, isOpen = () => true }) {
  const items = [
    ['REGULAR', staff.expectedMonthlyRate, 'month', 'Monthly'],
    ['TEMPORARY', staff.dailyRate, 'day', 'Per day'],
    ['ONE_TIME', staff.perVisitRate, 'visit', 'Per visit'],
  ].filter(([, v]) => v != null)
  if (!items.length) return <div className="small muted">Rates not listed. Discuss directly.</div>
  if (!onSelect) {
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
  return (
    <div className="rates" role="radiogroup" aria-label="Price option">
      {items.map(([type, v, unit, label]) => {
        const open = isOpen(type)
        return (
          <button type="button" key={type} role="radio" aria-checked={selected === type}
            className={`rate pick ${selected === type ? 'hl' : ''}`} disabled={!open}
            title={open ? `${label}: ${money(v)} per ${unit}` : `${label} isn't possible on the selected date`}
            onClick={() => onSelect(type)}>
            <b>{money(v)}</b>/{unit}
          </button>
        )
      })}
    </div>
  )
}

/**
 * 7 small day tiles from the searched date: green = available, grey = weekly off, orange = leave, red = fully booked.
 * With `onSelect` each day is a button: `selected` is the chosen ISO date, `isOpen(day)` whether it can be picked.
 */
export function WeekStrip({ days, selected, onSelect, isOpen = () => true }) {
  if (!days?.length) return null
  const label = { AVAILABLE: 'Available', OFF_DAY: 'Weekly off', ON_LEAVE: 'On leave', FULLY_BOOKED: 'Fully booked' }
  return (
    <div className="week-strip" role={onSelect ? 'radiogroup' : undefined} aria-label="Availability for the next 7 days">
      {days.map((d, i) => {
        const date = new Date(d.date)
        const title = `${date.toLocaleDateString('en-IN', { weekday: 'long', day: 'numeric', month: 'short' })}: ${label[d.status]}`
        const inner = (
          <>
            <span className="wd">{date.toLocaleDateString('en-IN', { weekday: 'narrow' })}</span>
            <span className="dn">{date.getDate()}</span>
          </>
        )
        if (!onSelect) {
          return <div key={d.date} className={`day ${STATUS_COLOR[d.status]} ${i === 0 ? 'first' : ''}`} title={title}>{inner}</div>
        }
        const open = isOpen(d)
        return (
          <button type="button" key={d.date} role="radio" aria-checked={selected === d.date} disabled={!open}
            className={`day pick ${STATUS_COLOR[d.status]} ${selected === d.date ? 'selected' : ''}`}
            title={open ? title : `${title}, can't be booked`} onClick={() => onSelect(d.date)}>
            {inner}
          </button>
        )
      })}
    </div>
  )
}

export function FreeSlots({ slots }) {
  if (!slots?.length) return null
  return <div className="small">Free in the: {slots.map((s) => SLOTS[s]).join(' · ')}</div>
}

/** Defaults the server uses until the staff member sets their own. */
export const defaultLimits = (category) => (isRepair(category)
  ? { maxFlats: 2, maxJobsPerDay: 4 }
  : { maxFlats: category === 'MAID' ? 6 : 5, maxJobsPerDay: 2 })

/** Staff decide how much work they take: flats at the same time, and one-time jobs a day. */
export function CapacityFields({ category, form, set }) {
  const d = defaultLimits(category)
  const [from, to] = workWindow(category)
  return (
    <fieldset>
      <legend>How much work can you take?</legend>
      <div className="rate-inputs two">
        <label>Flats at a time<span className="hint">monthly / temporary work</span>
          <input type="number" min={1} max={50} inputMode="numeric" value={form.maxFlats ?? ''} onChange={set('maxFlats')} placeholder={String(d.maxFlats)} />
        </label>
        <label>One-time jobs a day<span className="hint">repairs, single visits</span>
          <input type="number" min={1} max={20} inputMode="numeric" value={form.maxJobsPerDay ?? ''} onChange={set('maxJobsPerDay')} placeholder={String(d.maxJobsPerDay)} />
        </label>
      </div>
      <span className="hint">
        Only you know how long each flat takes. Once you reach these numbers, new requests are stopped until you
        finish one or raise the limit. {isRepair(category) ? 'Repair workers' : 'Cooks and maids'} can be booked
        from {fmtClock(from)} to {fmtClock(to)}.
      </span>
    </fieldset>
  )
}

/** "7 AM – 9 PM · Flats 3/5 · Jobs on 13 Dec 1/2" on staff cards. */
export function Capacity({ staff, dateLabel }) {
  const flatsFull = staff.flatsTaken >= staff.maxFlats
  const jobsFull = staff.jobsOnDate >= staff.maxJobsPerDay
  return (
    <div className="capacity small">
      <span className="with-ic"><Ic as={Clock} />{fmtClock(staff.workStart)} – {fmtClock(staff.workEnd)}</span>
      <span className={`with-ic ${flatsFull ? 'full' : ''}`}><Ic as={House} />Flats {staff.flatsTaken}/{staff.maxFlats}{flatsFull && ' · full'}</span>
      <span className={`with-ic ${jobsFull ? 'full' : ''}`}><Ic as={Wrench} />Jobs {dateLabel} {staff.jobsOnDate}/{staff.maxJobsPerDay}{jobsFull && ' · full'}</span>
    </div>
  )
}
