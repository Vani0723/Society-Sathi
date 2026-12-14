import { Check, Phone } from 'lucide-react'
import { CatLabel, Ic } from '../../components/icons.jsx'
import { useState } from 'react'
import { api } from '../../api.js'
import { useApi } from '../../hooks.js'
import { Empty, ErrorBox } from '../../components/ui.jsx'
import { fmtDate } from '../../format.js'

export default function AdminStaff() {
  const { data, error, reload } = useApi('/admin/staff')
  const [err, setErr] = useState(null)
  const [filter, setFilter] = useState('ALL')

  const act = async (s, verify) => {
    if (verify && !confirm(`Confirm you have checked ${s.name}'s ID (Aadhaar / voter ID) and address?`)) return
    try { await api(`/admin/staff/${s.id}/${verify ? 'verify' : 'unverify'}`, { method: 'POST' }); setErr(null); reload() } catch (e) { setErr(e.message) }
  }

  const list = (data ?? []).filter((s) => filter === 'ALL' || (filter === 'UNVERIFIED' ? !s.verified : s.verified))

  return (
    <>
      <h2>Staff working in this society</h2>
      <p className="small muted">Verify a cook, maid or worker after checking their ID. Residents see a Verified badge when they search.</p>
      <div className="chips">
        {[['ALL', 'All'], ['UNVERIFIED', 'Not verified'], ['VERIFIED', 'Verified']].map(([k, l]) => (
          <button key={k} className={`chip ${filter === k ? 'on' : ''}`} onClick={() => setFilter(k)}>{l}</button>
        ))}
      </div>
      <ErrorBox error={error || err} />
      {data && list.length === 0 && <Empty>No staff here.</Empty>}
      <ul className="list">
        {list.map((s) => (
          <li key={s.id} className="card">
            <div className="row between">
              <div>
                <div className="title">{s.name}</div>
                <div className="small muted"><CatLabel c={s.category} />{s.hometown && ` · from ${s.hometown}`}</div>
              </div>
              {s.verified ? <span className="pill green"><Ic as={Check} /> Verified</span> : <span className="pill grey">Not verified</span>}
            </div>
            <div className="small">
              <a href={`tel:${s.phone}`}><Ic as={Phone} /> {s.phone}</a>
              {s.onLeave && <> · on leave till {fmtDate(s.leaveUntil)}</>}
              {s.verified && s.verifiedBy && <span className="muted"> · verified by {s.verifiedBy}</span>}
            </div>
            {s.verified
              ? <button className="secondary small" onClick={() => act(s, false)}>Remove verification</button>
              : <button className="primary small" onClick={() => act(s, true)}>Mark ID verified</button>}
          </li>
        ))}
      </ul>
    </>
  )
}
