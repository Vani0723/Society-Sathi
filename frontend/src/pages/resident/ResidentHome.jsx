import { Phone } from 'lucide-react'
import { CatLabel, Ic } from '../../components/icons.jsx'
import { useState } from 'react'
import { Link } from 'react-router-dom'
import { useApi } from '../../hooks.js'
import { Empty, ErrorBox, Pill } from '../../components/ui.jsx'
import { duration, fmtDate, fmtTime, visitText } from '../../format.js'

export default function ResidentHome() {
  const { data, error, loading } = useApi('/resident/my-staff', { pollMs: 60000, live: ['notification'] })
  const [openStaff, setOpenStaff] = useState(null)

  return (
    <>
      <h2>Your staff today</h2>
      <p className="muted small">Updates automatically when the guard marks entry or exit at the gate.</p>
      <ErrorBox error={error} />
      {!loading && data?.length === 0 && (
        <Empty>
          No one works for you yet. <Link to="/find">Find a cook, maid or repair worker</Link>, or{' '}
          <Link to="/profile#my-staff">add staff who already work for you</Link>.
        </Empty>
      )}
      <ul className="list">
        {data?.map(({ engagement: e, status, entryTime, exitTime }) => (
          <li key={e.id} className="card">
            <div className="row between">
              <div>
                <div className="title">{e.staff.name}</div>
                <div className="small muted"><CatLabel c={e.staff.category} /> · {visitText(e) || 'no timing set'}</div>
              </div>
              <Pill status={status} />
            </div>
            <div className="small">
              {status === 'INSIDE' && <>Entered at <b>{fmtTime(entryTime)}</b></>}
              {status === 'LEFT' && <>Came {fmtTime(entryTime)}, left {fmtTime(exitTime)} ({duration(entryTime, exitTime)})</>}
              {status === 'ON_LEAVE' && (
                <>On leave until <b>{fmtDate(e.staff.leaveUntil)}</b>. <Link to={`/find?category=${e.staff.category}&book=TEMPORARY`}>Book a temporary replacement →</Link></>
              )}
              {status === 'NOT_ARRIVED' && 'Not entered the gate yet today.'}
            </div>
            <div className="row gap">
              {e.staff.phone && <a className="secondary small btn" href={`tel:${e.staff.phone}`}><Ic as={Phone} /> Call</a>}
              <button className="secondary small" onClick={() => setOpenStaff(openStaff === e.staff.id ? null : e.staff.id)}>
                {openStaff === e.staff.id ? 'Hide' : 'Attendance (30 days)'}
              </button>
            </div>
            {openStaff === e.staff.id && <Attendance staffId={e.staff.id} />}
          </li>
        ))}
      </ul>
    </>
  )
}

function Attendance({ staffId }) {
  const { data, error } = useApi(`/resident/my-staff/${staffId}/attendance?days=30`)
  if (error) return <ErrorBox error={error} />
  if (!data) return <div className="muted small">Loading…</div>
  const days = new Set(data.map((l) => l.entryTime.slice(0, 10))).size
  return (
    <div className="attendance">
      <div className="small"><b>{days}</b> days present in the last 30 days</div>
      <table>
        <thead><tr><th>Date</th><th>In</th><th>Out</th></tr></thead>
        <tbody>
          {data.map((l) => (
            <tr key={l.id}><td>{fmtDate(l.entryTime)}</td><td>{fmtTime(l.entryTime)}</td><td>{fmtTime(l.exitTime)}</td></tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}

