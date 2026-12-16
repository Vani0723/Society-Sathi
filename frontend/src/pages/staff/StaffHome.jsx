import { Phone } from 'lucide-react'
import { Ic } from '../../components/icons.jsx'
import { useState } from 'react'
import { api } from '../../api.js'
import { useApi } from '../../hooks.js'
import { Empty, ErrorBox, Pill } from '../../components/ui.jsx'
import { fmtDate, fmtDateTime, fmtTime, isoDay, visitText, money, rateUnit } from '../../format.js'

export default function StaffHome() {
  const jobs = useApi('/engagements/mine', { pollMs: 60000, live: ['notification'] })
  const [msg, setMsg] = useState(null)

  const act = async (id, action) => {
    try {
      await api(`/engagements/${id}/${action}`, { method: 'POST' })
      setMsg(null)
      jobs.reload()
    } catch (e) { setMsg(e.message) }
  }

  const list = jobs.data ?? []
  const requests = list.filter((e) => e.status === 'REQUESTED')
  const active = list.filter((e) => e.status === 'ACTIVE')

  return (
    <div className="two-col">
      <section>
      <ErrorBox error={jobs.error || msg} />

      <h2>New requests {requests.length > 0 && <span className="count">{requests.length}</span>}</h2>
      {requests.length === 0 && <Empty>No new requests.</Empty>}
      <ul className="list">
        {requests.map((e) => (
          <li key={e.id} className="card">
            <div className="title">{e.residentName} · Flat {e.flatNumber}</div>
            <div className="small muted">{e.societyName}</div>
            <div className="small">
              <b>{e.type.toLowerCase().replace('_', '-')}</b> · {fmtDate(e.startDate)} → {e.endDate ? fmtDate(e.endDate) : 'ongoing'}
              {visitText(e) && ` · ${visitText(e)}`}
              {e.rate != null && <> · <b>{money(e.rate)}/{rateUnit(e.type)}</b></>}
            </div>
            {e.note && <div className="small note">“{e.note}”</div>}
            <div className="row gap">
              <button className="danger small grow" onClick={() => act(e.id, 'reject')}>Decline</button>
              <button className="primary small grow" onClick={() => act(e.id, 'accept')}>Accept</button>
            </div>
          </li>
        ))}
      </ul>

      <h2>Where I work</h2>
      {active.length === 0 && <Empty>No active work yet.</Empty>}
      <ul className="list">
        {active.map((e) => (
          <li key={e.id} className="card">
            <div className="row between">
              <div>
                <div className="title">Flat {e.flatNumber} · {e.residentName}</div>
                <div className="small muted">{e.societyName}{visitText(e) && ` · ${visitText(e)}`}</div>
              </div>
              <Pill status={e.type === 'REGULAR' ? 'ACTIVE' : 'REQUESTED'}>{e.type.toLowerCase().replace('_', '-')}</Pill>
            </div>
            {e.residentPhone && <a className="small" href={`tel:${e.residentPhone}`}><Ic as={Phone} /> {e.residentPhone}</a>}
            <button className="secondary small" onClick={() => confirm('Stop working at this flat? The resident will be told.') && act(e.id, 'end')}>Stop working here</button>
          </li>
        ))}
      </ul>

      </section>
      <section>
      <Leaves />
      <MyVisits />
      </section>
    </div>
  )
}

function Leaves() {
  const { data, error, reload } = useApi('/staff/me/leaves')
  const [form, setForm] = useState({ fromDate: isoDay(), toDate: '', reason: '' })
  const [err, setErr] = useState(null)
  const [saved, setSaved] = useState(null)
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value })

  const add = async (e) => {
    e.preventDefault()
    try {
      await api('/staff/me/leaves', { method: 'POST', body: form })
      setErr(null)
      setSaved('Leave saved. Your families have been informed.')
      setForm({ fromDate: isoDay(), toDate: '', reason: '' })
      reload()
    } catch (e2) { setErr(e2.message) }
  }

  const remove = async (id) => {
    if (!confirm('Cancel this leave?')) return
    await api(`/staff/me/leaves/${id}`, { method: 'DELETE' }).catch((e2) => setErr(e2.message))
    reload()
  }

  const upcoming = (data ?? []).filter((l) => l.toDate >= isoDay())
  return (
    <>
      <h2>Leave / going home</h2>
      <p className="small muted">Going home for December or June? Add it here so your families can arrange someone in time.</p>
      <form className="card" onSubmit={add}>
        <div className="row gap">
          <label className="grow">From<input type="date" value={form.fromDate} onChange={set('fromDate')} required /></label>
          <label className="grow">To<input type="date" min={form.fromDate} value={form.toDate} onChange={set('toDate')} required /></label>
        </div>
        <label>Reason (optional)<input value={form.reason} onChange={set('reason')} placeholder="e.g. Going to village" /></label>
        <ErrorBox error={error || err} />
        {saved && <div className="success">{saved}</div>}
        <button className="primary">Add leave</button>
      </form>
      <ul className="list">
        {upcoming.map((l) => (
          <li key={l.id} className="card row between">
            <div>
              <div className="title">{fmtDate(l.fromDate)} → {fmtDate(l.toDate)}</div>
              {l.reason && <div className="small muted">{l.reason}</div>}
            </div>
            <button className="secondary small" onClick={() => remove(l.id)}>Cancel</button>
          </li>
        ))}
      </ul>
    </>
  )
}

function MyVisits() {
  const { data } = useApi('/staff/me/attendance')
  if (!data?.length) return null
  return (
    <>
      <h2>My gate entries (30 days)</h2>
      <div className="card attendance">
        <table>
          <thead><tr><th>Society</th><th>In</th><th>Out</th></tr></thead>
          <tbody>
            {data.map((l) => (
              <tr key={l.id}><td>{l.societyName}</td><td>{fmtDateTime(l.entryTime)}</td><td>{fmtTime(l.exitTime)}</td></tr>
            ))}
          </tbody>
        </table>
      </div>
    </>
  )
}
