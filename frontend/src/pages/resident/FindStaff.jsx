import { Check, ListChecks, TriangleAlert, X } from 'lucide-react'
import { CAT_ICONS, CatLabel, Ic } from '../../components/icons.jsx'
import { useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { api } from '../../api.js'
import { useApi } from '../../hooks.js'
import { Empty, ErrorBox } from '../../components/ui.jsx'
import { Capacity, FreeSlots, Rates, WeekStrip } from '../../components/StaffFields.jsx'
import {
  CATEGORIES, STATUS_COLOR, WEEKDAY_SHORT, fmtClock, fmtDate, fmtWeekday, isoDay, isRepair, money,
  workWindow, workingDaysBetween, BOOKING_TYPES, dayOpen, rateFor, rateUnit, typeLabel, unavailableReason,
} from '../../format.js'
import { initials } from '../Profile.jsx'

export default function FindStaff() {
  const [params, setParams] = useSearchParams()
  const category = params.get('category') || 'COOK'
  const date = params.get('date') || isoDay()
  const onlyAvailable = params.get('all') !== '1'
  // From "book a temporary replacement": open bookings on Per day instead of Monthly.
  const preferType = ['REGULAR', 'TEMPORARY', 'ONE_TIME'].includes(params.get('book')) ? params.get('book') : null
  const update = (k, v) => { const p = new URLSearchParams(params); p.set(k, v); setParams(p) }

  const { data, error, loading } = useApi(`/staff?category=${category}&date=${date}&onlyAvailable=${onlyAvailable}`)
  const [booking, setBooking] = useState(null)
  const [done, setDone] = useState(null)

  return (
    <>
      <div className="page-head">
        <h1>Find staff</h1>
        <p className="muted">Pick what you need and the day you need them. Rates and availability are set by the staff themselves.</p>
      </div>

      <div className="filters card">
        <div className="chips">
          {Object.entries(CATEGORIES).map(([k, v]) => (
            <button key={k} className={`chip ${k === category ? 'on' : ''}`} onClick={() => update('category', k)}><Ic as={CAT_ICONS[k]} /> {v.label}</button>
          ))}
        </div>
        <div className="row gap wrap">
          <label className="grow">Needed on
            <input type="date" value={date} min={isoDay()} onChange={(e) => update('date', e.target.value)} />
          </label>
          <label className="check"><input type="checkbox" checked={!onlyAvailable} onChange={(e) => update('all', e.target.checked ? '1' : '0')} /> Also show people who aren't free</label>
        </div>
      </div>

      {done && <div className="success">{done}</div>}
      <ErrorBox error={error} />
      {!loading && data?.length === 0 && (
        <Empty>No {CATEGORIES[category].label.toLowerCase()} is free on {fmtWeekday(date)}. Try another date or tick "Also show people who aren't free".</Empty>
      )}

      <ul className="list grid">
        {data?.map((s) => (
          // key includes the searched date, so a new search starts each card fresh
          <StaffCard key={`${s.id}-${date}`} s={s} date={date} preferType={preferType} onRequest={setBooking} />
        ))}
      </ul>

      {booking && (
        <BookingSheet staff={booking.staff} date={booking.date} type={booking.type} onClose={() => setBooking(null)}
          onDone={() => { setBooking(null); setDone(`Request sent to ${booking.staff.name}. You'll get an alert when they reply.`) }} />
      )}
    </>
  )
}

/**
 * One provider's card. Its date and price choice live in its own state, so cards never affect each other.
 * The selected price is derived from the selected type (not stored twice), so they can't disagree.
 */
function StaffCard({ s, date, preferType, onRequest }) {
  const first = s.name.split(' ')[0]
  const dayOf = (iso) => s.nextDays?.find((d) => d.date === iso)
  const [selectedDate, setSelectedDate] = useState(date)
  const day = dayOf(selectedDate)
  const [selectedPricingType, setSelectedPricingType] = useState(() => {
    const wanted = preferType ?? (isRepair(s.category) ? 'ONE_TIME' : 'REGULAR')
    if (!unavailableReason(s, day, wanted)) return wanted
    return BOOKING_TYPES.map(([t]) => t).find((t) => !unavailableReason(s, day, t)) ?? wanted
  })
  const selectedPrice = rateFor(s, selectedPricingType)
  const problem = unavailableReason(s, day, selectedPricingType)
  // Capacity for the selected day, not just the searched one.
  const load = day ? { ...s, flatsTaken: day.flatsTaken, jobsOnDate: day.jobsTaken } : s

  return (
    <li className={`card staff-card ${problem ? 'dim' : ''}`}>
      <div className="staff-top">
        <span className="avatar mid">{initials(s.name)}</span>
        <div className="grow">
          <div className="title">{s.name} {s.verified && <span className="verified" title={`ID verified by ${s.verifiedBy}`}><Ic as={Check} /> Verified</span>}</div>
          <div className="small muted">
            <CatLabel c={s.category} />{s.experienceYears != null && ` · ${s.experienceYears} yrs`}{s.hometown && ` · ${s.hometown}`}
          </div>
        </div>
      </div>

      {problem
        ? <div className={`day-status ${day && day.status !== 'AVAILABLE' ? STATUS_COLOR[day.status] : 'red'}`}>Unavailable: {problem}</div>
        : <div className="day-status green">Available on {fmtWeekday(selectedDate)}</div>}
      <Capacity staff={load} dateLabel={`on ${fmtDate(selectedDate)}`} />

      <Rates staff={s} selected={selectedPricingType} onSelect={setSelectedPricingType}
        isOpen={(t) => !unavailableReason(s, day, t)} />

      <div>
        <div className="small muted strip-label">Next 7 days from {fmtDate(date)} · tap a day</div>
        <WeekStrip days={s.nextDays} selected={selectedDate} onSelect={setSelectedDate} isOpen={(d) => dayOpen(s, d)} />
      </div>
      <FreeSlots slots={s.freeSlots} />
      {s.workingDays.length < 7 && (
        <div className="small muted">Weekly off: {Object.keys(WEEKDAY_SHORT).filter((d) => !s.workingDays.includes(d)).map((d) => WEEKDAY_SHORT[d]).join(', ')}</div>
      )}
      {s.skills && <div className="small with-ic"><Ic as={ListChecks} />{s.skills}</div>}
      <div className="small muted">Works in: {s.societies.map((x) => x.name).join(', ') || '—'}</div>

      <div className="booking-pick small">
        {fmtWeekday(selectedDate)} · {typeLabel(selectedPricingType)}{' '}
        {selectedPrice != null && <b>{money(selectedPrice)}/{rateUnit(selectedPricingType)}</b>}
      </div>
      <button className="primary" disabled={!!problem}
        title={problem ?? undefined}
        onClick={() => onRequest({ staff: s, date: selectedDate, type: selectedPricingType })}>
        Request {first}
      </button>
    </li>
  )
}

function BookingSheet({ staff, date, type, onClose, onDone }) {
  const repair = isRepair(staff.category)
  const [from, to] = workWindow(staff.category)
  const [form, setForm] = useState({
    type, startDate: date, endDate: type === 'ONE_TIME' ? date : '', timing: '', note: '',
    visitTime: repair ? '10:00' : staff.category === 'COOK' ? '08:00' : '09:00', secondVisitTime: '',
  })
  const [error, setError] = useState(null)
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value })
  const inHours = (t) => !t || (t >= from && t <= to)
  const timesOk = inHours(form.visitTime) && inHours(form.secondVisitTime)
  const day = staff.nextDays?.find((d) => d.date === form.startDate)
  const problem = unavailableReason(staff, day, form.type)
  const price = rateFor(staff, form.type)

  const submit = async (e) => {
    e.preventDefault()
    if (problem || price == null) return
    try {
      await api('/engagements', {
        method: 'POST',
        body: {
          ...form, staffId: staff.id, endDate: form.endDate || null, price,
          secondVisitTime: form.type === 'ONE_TIME' ? null : form.secondVisitTime || null,
        },
      })
      onDone()
    } catch (err) {
      setError(err.message)
    }
  }

  return (
    <div className="sheet-backdrop" onClick={onClose}>
      <form className="sheet" onClick={(e) => e.stopPropagation()} onSubmit={submit}>
        <div className="row between">
          <h3>Request {staff.name}</h3>
          <button type="button" className="icon-btn" onClick={onClose} aria-label="Close"><Ic as={X} /></button>
        </div>
        <FreeSlots slots={staff.freeSlots} />

        <div className="field-label">How do you want to book?</div>
        <div className="plan-list book-types" role="radiogroup" aria-label="Booking type">
          {BOOKING_TYPES.map(([k, label, , unit]) => {
            const rate = rateFor(staff, k)
            const blocked = !!unavailableReason(staff, day, k)
            const hint = { REGULAR: 'Regular work', TEMPORARY: 'For a few days', ONE_TIME: 'One visit' }[k]
            return (
              <button type="button" key={k} role="radio" aria-checked={form.type === k}
                className={`plan ${form.type === k ? 'on' : ''}`} disabled={blocked && form.type !== k}
                title={blocked ? unavailableReason(staff, day, k) : undefined}
                onClick={() => setForm({ ...form, type: k, endDate: k === 'ONE_TIME' ? form.startDate : k === 'REGULAR' ? '' : form.endDate })}>
                <span className="plan-name">{label}</span>
                <b>{rate != null ? money(rate) : '—'}</b>
                <span className="plan-hint">{rate == null ? 'not offered' : blocked ? 'not available' : `per ${unit}`}</span>
                <span className="plan-hint muted">{hint}</span>
              </button>
            )
          })}
        </div>

        <div className="row gap">
          <label className="grow">{form.type === 'ONE_TIME' ? 'On' : 'From'}
            <input type="date" min={isoDay()} value={form.startDate}
              onChange={(e) => setForm({ ...form, startDate: e.target.value, ...(form.type === 'ONE_TIME' && { endDate: e.target.value }) })} required />
          </label>
          {form.type !== 'ONE_TIME' && (
            <label className="grow">Until{form.type === 'REGULAR' && ' (optional)'}
              <input type="date" min={form.startDate} value={form.endDate} onChange={set('endDate')} required={form.type === 'TEMPORARY'} />
            </label>
          )}
        </div>

        {problem && <div className="warn"><Ic as={TriangleAlert} /> {problem}. Choose another date or option.</div>}

        <Estimate staff={staff} form={form} />

        <div className="row gap wrap">
          <label className="grow">{form.type === 'ONE_TIME' ? 'Time to come' : 'Time to come daily'}
            <input type="time" min={from} max={to} step={900} value={form.visitTime} onChange={set('visitTime')} required />
          </label>
          {form.type !== 'ONE_TIME' && (
            <label className="grow">Second visit <span className="hint">optional, e.g. dinner</span>
              <input type="time" min={from} max={to} step={900} value={form.secondVisitTime} onChange={set('secondVisitTime')} />
            </label>
          )}
        </div>
        <div className={`small ${timesOk ? 'muted' : 'error'}`}>
          {repair ? 'Repair workers' : 'Cooks and maids'} can be booked from {fmtClock(from)} to {fmtClock(to)}.
        </div>
        <label>How long / other timing <span className="hint">optional</span><input value={form.timing} onChange={set('timing')} placeholder="e.g. about 1 hour" maxLength={100} /></label>
        <label>Note<textarea rows={3} value={form.note} onChange={set('note')} placeholder="e.g. 3 people, veg only / fan not working in bedroom" /></label>
        <ErrorBox error={error} />
        <div className="row gap">
          <button type="button" className="secondary grow" onClick={onClose}>Cancel</button>
          <button className="primary grow" disabled={!timesOk || !!problem || price == null}>Send request</button>
        </div>
      </form>
    </div>
  )
}

/** Price estimate from the staff member's own rates. Final price is agreed between them. */
function Estimate({ staff, form }) {
  let text = null
  if (form.type === 'REGULAR') {
    text = staff.expectedMonthlyRate != null ? <><b>{money(staff.expectedMonthlyRate)}</b> per month</> : null
  } else if (form.type === 'ONE_TIME') {
    text = staff.perVisitRate != null ? <><b>{money(staff.perVisitRate)}</b> for the visit</> : null
  } else if (staff.dailyRate != null && form.endDate) {
    const days = workingDaysBetween(form.startDate, form.endDate, staff.workingDays)
    const off = 7 - staff.workingDays.length
    text = <>{days} working day{days === 1 ? '' : 's'} × {money(staff.dailyRate)} = <b>{money(days * staff.dailyRate)}</b>{off > 0 && <span className="muted"> (weekly off days not counted)</span>}</>
  } else if (staff.dailyRate != null) {
    text = <><b>{money(staff.dailyRate)}</b> per day. Pick an end date for the total.</>
  }
  return (
    <div className="estimate">
      <span className="muted small">Estimated cost</span>
      <div>{text ?? <span className="muted">This rate isn't listed. Agree on a price directly.</span>}</div>
    </div>
  )
}
