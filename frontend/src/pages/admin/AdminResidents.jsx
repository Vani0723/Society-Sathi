import { BadgeCheck, CircleCheck, Copy, KeyRound, X } from 'lucide-react'
import { Ic } from '../../components/icons.jsx'
import { useState } from 'react'
import { api } from '../../api.js'
import { useApi } from '../../hooks.js'
import { Empty, ErrorBox } from '../../components/ui.jsx'
import { fmtDate } from '../../format.js'
import { AccountPill } from './AdminGuards.jsx'

export default function AdminResidents() {
  const { data, error, reload } = useApi('/admin/residents')
  const [q, setQ] = useState('')
  const [err, setErr] = useState(null)
  const [adding, setAdding] = useState(false)
  const [creds, setCreds] = useState(null) // result of add / reset: email sent, or the password to pass on (demo)

  const act = async (path) => {
    try { await api(path, { method: 'POST' }); setErr(null); reload() } catch (e) { setErr(e.message) }
  }

  const resetPassword = async (u) => {
    if (!confirm(`Send ${u.name} a new temporary password by email? Their old password stops working.`)) return
    try {
      setCreds(await api(`/admin/users/${u.id}/reset-password`, { method: 'POST' }))
      setErr(null)
      reload()
      window.scrollTo({ top: 0, behavior: 'smooth' })
    } catch (e) { setErr(e.message) }
  }

  const term = q.trim().toLowerCase()
  const list = (data ?? []).filter((u) => !term || u.name.toLowerCase().includes(term) || (u.flatNumber ?? '').toLowerCase().includes(term) || u.phone.includes(term))

  return (
    <>
      <h2>Residents</h2>
      {creds && <Credentials c={creds} onClose={() => setCreds(null)} />}
      {!adding
        ? <button className="primary add-btn" onClick={() => { setAdding(true); setCreds(null) }}>＋ Add a new resident</button>
        : <AddResident onCancel={() => setAdding(false)} onDone={(c) => { setAdding(false); setCreds(c); reload() }} />}

      <input className="search" placeholder="Search by name, flat or phone…" value={q} onChange={(e) => setQ(e.target.value)} />
      <ErrorBox error={error || err} />
      {data && list.length === 0 && <Empty>No residents found.</Empty>}
      <ul className="list">
        {list.map((u) => (
          <li key={u.id} className="card row between">
            <div className="grow">
              <div className="title">{u.flatNumber} · {u.name}</div>
              <div className="small muted">{u.phone}{u.email && ` · ${u.email}`}{u.email && u.emailVerified && <> <Ic as={BadgeCheck} className="ok" /></>}</div>
              {u.mustChangePassword && <div className="small muted"><Ic as={KeyRound} /> Hasn't set their own password yet</div>}
            </div>
            <div className="col-end">
              <AccountPill status={u.status} />
              {u.status === 'PENDING' && <button className="primary small" onClick={() => act(`/admin/residents/${u.id}/approve`)}>Approve</button>}
              {u.status === 'ACTIVE' && <button className="secondary small" onClick={() => resetPassword(u)}>Send new password</button>}
              {u.status === 'ACTIVE' && <button className="secondary small" onClick={() => confirm(`Disable ${u.name}? They will be logged out.`) && act(`/admin/users/${u.id}/disable`)}>Disable</button>}
              {u.status === 'DISABLED' && <button className="secondary small" onClick={() => act(`/admin/users/${u.id}/enable`)}>Enable</button>}
            </div>
          </li>
        ))}
      </ul>
    </>
  )
}

/** Login = mobile number; a temporary password goes out by email; they choose their own on first login. */
function AddResident({ onCancel, onDone }) {
  const [form, setForm] = useState({ name: '', phone: '', flatNumber: '', email: '' })
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const set = (k) => (e) => setForm({ ...form, [k]: k === 'phone' ? e.target.value.replace(/\D/g, '') : e.target.value })

  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    try {
      onDone(await api('/admin/residents', { method: 'POST', body: { ...form, email: form.email.trim() } }))
    } catch (err) { setError(err.message); setBusy(false) }
  }

  return (
    <form className="card" onSubmit={submit}>
      <div className="title">New resident</div>
      <p className="small muted">They log in with their mobile number. We email them a temporary password (valid 7 days), and the app makes them choose their own the first time they log in.</p>
      <div className="row gap wrap">
        <label className="grow">Full name<input value={form.name} onChange={set('name')} required maxLength={80} /></label>
        <label>Flat<input value={form.flatNumber} onChange={set('flatNumber')} placeholder="e.g. B-204" required maxLength={20} /></label>
      </div>
      <div className="row gap wrap">
        <label className="grow">Mobile number<input inputMode="numeric" maxLength={10} value={form.phone} onChange={set('phone')} required /></label>
        <label className="grow">Email <span className="hint">their login details are sent here</span><input type="email" required value={form.email} onChange={set('email')} /></label>
      </div>
      <ErrorBox error={error} />
      <div className="row gap">
        <button type="button" className="secondary grow" onClick={onCancel}>Cancel</button>
        <button className="primary grow" disabled={busy || form.phone.length !== 10 || !form.email.trim()}>{busy ? 'Adding…' : 'Add and send email'}</button>
      </div>
    </form>
  )
}

function Credentials({ c, onClose }) {
  const copy = () => navigator.clipboard?.writeText(c.messageText)
  return (
    <div className={`card ${c.emailSent ? 'success-card' : 'demo-card'}`}>
      <div className="row between">
        <div className="title">{c.emailSent ? <><Ic as={CircleCheck} className="ok" /> Email sent to {c.sentTo}</> : `Account ready for ${c.user.name}`}</div>
        <button className="icon-btn" onClick={onClose} aria-label="Close"><Ic as={X} /></button>
      </div>
      {c.emailSent ? (
        <p className="small">{c.user.name} (flat {c.user.flatNumber}) got their login details by email. The temporary password works until {fmtDate(c.validUntil)}.</p>
      ) : (
        <>
          <div className="warn small">{c.user.email ? "Demo mode: email isn't set up on this server, so nothing was sent." : 'This resident has no email on file, so nothing was sent.'} Give them these details yourself:</div>
          <div className="cred-grid">
            <span className="muted">Login</span><b>{c.user.phone}</b>
            <span className="muted">Temporary password</span><b className="demo-code">{c.demoPassword}</b>
            <span className="muted">Valid until</span><span>{fmtDate(c.validUntil)}</span>
          </div>
          <button className="secondary small" onClick={copy}><Ic as={Copy} /> Copy message</button>
        </>
      )}
    </div>
  )
}
