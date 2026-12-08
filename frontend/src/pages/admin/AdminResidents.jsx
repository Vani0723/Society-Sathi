import { useState } from 'react'
import { api } from '../../api.js'
import { useApi } from '../../hooks.js'
import { Empty, ErrorBox } from '../../components/ui.jsx'
import { AccountPill } from './AdminGuards.jsx'

export default function AdminResidents() {
  const { data, error, reload } = useApi('/admin/residents')
  const [q, setQ] = useState('')
  const [err, setErr] = useState(null)

  const act = async (path) => {
    try { await api(path, { method: 'POST' }); setErr(null); reload() } catch (e) { setErr(e.message) }
  }

  const term = q.trim().toLowerCase()
  const list = (data ?? []).filter((u) => !term || u.name.toLowerCase().includes(term) || (u.flatNumber ?? '').toLowerCase().includes(term) || u.phone.includes(term))

  return (
    <>
      <h2>Residents</h2>
      <input className="search" placeholder="Search by name, flat or phone…" value={q} onChange={(e) => setQ(e.target.value)} />
      <ErrorBox error={error || err} />
      {data && list.length === 0 && <Empty>No residents found.</Empty>}
      <ul className="list">
        {list.map((u) => (
          <li key={u.id} className="card row between">
            <div>
              <div className="title">{u.flatNumber} · {u.name}</div>
              <div className="small muted">{u.phone}</div>
            </div>
            <div className="col-end">
              <AccountPill status={u.status} />
              {u.status === 'PENDING' && <button className="primary small" onClick={() => act(`/admin/residents/${u.id}/approve`)}>Approve</button>}
              {u.status === 'ACTIVE' && <button className="secondary small" onClick={() => confirm(`Disable ${u.name}? They will be logged out.`) && act(`/admin/users/${u.id}/disable`)}>Disable</button>}
              {u.status === 'DISABLED' && <button className="secondary small" onClick={() => act(`/admin/users/${u.id}/enable`)}>Enable</button>}
            </div>
          </li>
        ))}
      </ul>
    </>
  )
}
