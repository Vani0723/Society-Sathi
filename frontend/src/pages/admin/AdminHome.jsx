import { Phone } from 'lucide-react'
import { Ic } from '../../components/icons.jsx'
import { useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../../api.js'
import { useApi } from '../../hooks.js'
import { Empty, ErrorBox, Pill } from '../../components/ui.jsx'
import { fmtDateTime } from '../../format.js'

export default function AdminHome() {
  const summary = useApi('/admin/summary', { pollMs: 60000, live: ['gate', 'notification'] })
  const pending = useApi('/admin/residents?status=PENDING', { pollMs: 60000, live: ['notification'] })
  const [error, setError] = useState(null)

  const act = async (path) => {
    try {
      await api(path, { method: 'POST' })
      setError(null)
      pending.reload()
      summary.reload()
    } catch (e) { setError(e.message) }
  }

  const s = summary.data
  return (
    <>
      <h2>{s?.societyName ?? 'Society'} overview</h2>
      <ErrorBox error={summary.error || error} />
      {s && (
        <div className="stats">
          <Stat value={s.insideNow} label="Staff inside now" to="/register-book" />
          <Stat value={s.entriesToday} label="Gate entries today" to="/register-book" />
          <Stat value={s.residents} label="Residents" to="/admin/residents" />
          <Stat value={s.guards} label="Guards · manage" to="/admin/guards" />
          <Stat value={`${s.verifiedStaff}/${s.staffServing}`} label="Staff verified" to="/admin/staff" />
          <Stat value={s.pendingResidents} label="Waiting approval" highlight={s.pendingResidents > 0} />
        </div>
      )}

      <h2>Waiting for approval {pending.data?.length > 0 && <span className="count">{pending.data.length}</span>}</h2>
      <p className="small muted">Check that the person really lives in this flat before approving.</p>
      <ErrorBox error={pending.error} />
      {pending.data?.length === 0 && <Empty>No new sign-ups.</Empty>}
      <ul className="list">
        {pending.data?.map((u) => (
          <li key={u.id} className="card">
            <div className="row between">
              <div>
                <div className="title">{u.name}</div>
                <div className="small muted">Flat {u.flatNumber} · signed up {fmtDateTime(u.createdAt)}</div>
              </div>
              <Pill status="REQUESTED">Pending</Pill>
            </div>
            <a className="small" href={`tel:${u.phone}`}><Ic as={Phone} /> {u.phone}</a>
            <div className="row gap">
              <button className="danger small grow" onClick={() => confirm(`Reject ${u.name}? They won't be able to log in.`) && act(`/admin/users/${u.id}/disable`)}>Reject</button>
              <button className="primary small grow" onClick={() => act(`/admin/residents/${u.id}/approve`)}>Approve</button>
            </div>
          </li>
        ))}
      </ul>
    </>
  )
}

function Stat({ value, label, to, highlight }) {
  const body = (
    <>
      <div className="stat-value">{value}</div>
      <div className="small muted">{label}</div>
    </>
  )
  return to
    ? <Link to={to} className={`card stat ${highlight ? 'hl' : ''}`}>{body}</Link>
    : <div className={`card stat ${highlight ? 'hl' : ''}`}>{body}</div>
}
