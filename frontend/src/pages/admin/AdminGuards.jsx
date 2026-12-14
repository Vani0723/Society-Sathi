import { useState } from 'react'
import { api } from '../../api.js'
import { useApi } from '../../hooks.js'
import { Empty, ErrorBox } from '../../components/ui.jsx'

export function AccountPill({ status }) {
  const map = { ACTIVE: ['Active', 'green'], PENDING: ['Pending', 'orange'], DISABLED: ['Disabled', 'red'], UNVERIFIED: ['Email not confirmed', 'grey'] }
  const [label, color] = map[status] ?? [status, 'grey']
  return <span className={`pill ${color}`}>{label}</span>
}

export default function AdminGuards() {
  const { data, error, reload } = useApi('/admin/guards')
  const empty = { name: '', phone: '', password: '' }
  const [form, setForm] = useState(empty)
  const [err, setErr] = useState(null)
  const [created, setCreated] = useState(null)
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value })

  const create = async (e) => {
    e.preventDefault()
    try {
      const g = await api('/admin/guards', { method: 'POST', body: form })
      setCreated(`Guard account created. ${g.name} can log in with ${g.phone} and the password you set.`)
      setErr(null)
      setForm(empty)
      reload()
    } catch (e2) { setErr(e2.message); setCreated(null) }
  }

  const toggle = async (g) => {
    const enable = g.status !== 'ACTIVE'
    if (!enable && !confirm(`Disable ${g.name}? They will be logged out immediately.`)) return
    try { await api(`/admin/users/${g.id}/${enable ? 'enable' : 'disable'}`, { method: 'POST' }); reload() } catch (e) { setErr(e.message) }
  }

  return (
    <>
      <h2>Security guards</h2>
      <ErrorBox error={error} />
      {data?.length === 0 && <Empty>No guards yet. Create an account below for each guard or shift.</Empty>}
      <ul className="list">
        {data?.map((g) => (
          <li key={g.id} className="card row between">
            <div>
              <div className="title">{g.name}</div>
              <div className="small muted">{g.phone}</div>
            </div>
            <div className="col-end">
              <AccountPill status={g.status} />
              <button className="secondary small" onClick={() => toggle(g)}>{g.status === 'ACTIVE' ? 'Disable' : 'Enable'}</button>
            </div>
          </li>
        ))}
      </ul>

      <h2>Add a guard</h2>
      <form className="card" onSubmit={create}>
        <label>Name<input value={form.name} onChange={set('name')} placeholder="e.g. Ramesh (night shift)" required /></label>
        <label>Mobile number<input inputMode="numeric" maxLength={10} value={form.phone} onChange={set('phone')} required /></label>
        <label>Password (min. 6)<input minLength={6} value={form.password} onChange={set('password')} required /></label>
        <p className="small muted">Share the password with the guard in person. They log in on the gate phone or tablet.</p>
        <ErrorBox error={err} />
        {created && <div className="success">{created}</div>}
        <button className="primary">Create guard account</button>
      </form>
    </>
  )
}
