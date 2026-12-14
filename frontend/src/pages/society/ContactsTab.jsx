import { Building2, Contact, MapPin, Phone, ShieldCheck, Siren, Users, Wrench, X } from 'lucide-react'
import { Ic } from '../../components/icons.jsx'
import { useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../../api.js'
import { useApi } from '../../hooks.js'
import { Empty, ErrorBox } from '../../components/ui.jsx'

const GROUPS = [
  ['OFFICE', 'Society office', Building2],
  ['COMMITTEE', 'Committee', Users],
  ['SECURITY', 'Security', ShieldCheck],
  ['MAINTENANCE', 'Maintenance', Wrench],
  ['EMERGENCY', 'Emergency', Siren],
  ['OTHER', 'Other', Contact],
]

export default function ContactsTab({ sid, isAdmin }) {
  const { data, error, reload } = useApi(`/societies/${sid}/directory`)
  const [err, setErr] = useState(null)

  const remove = async (c) => {
    if (!confirm(`Remove ${c.name} from the directory?`)) return
    try { await api(`/societies/${sid}/contacts/${c.id}`, { method: 'DELETE' }); reload() } catch (e) { setErr(e.message) }
  }

  if (!data) return <ErrorBox error={error} />
  return (
    <>
      <ErrorBox error={err} />
      {data.society.address && <p className="small muted"><Ic as={MapPin} /> {data.society.name}, {data.society.address}{data.society.city && `, ${data.society.city}`}</p>}

      {GROUPS.map(([cat, label, GroupIcon]) => {
        const list = data.contacts.filter((c) => c.category === cat)
        const guards = cat === 'SECURITY' ? data.securityTeam : []
        if (!list.length && !guards.length) return null
        return (
          <section key={cat}>
            <h3 className="group-title with-ic"><Ic as={GroupIcon} />{label}</h3>
            <ul className="list">
              {list.map((c) => (
                <li key={c.id} className="card contact">
                  <div className="grow">
                    <div className="title">{c.name}</div>
                    <div className="small muted">{[c.title, c.hours].filter(Boolean).join(' · ')}</div>
                  </div>
                  <a className="call-btn" href={`tel:${c.phone}`} aria-label={`Call ${c.name}`}><Ic as={Phone} /> {c.phone}</a>
                  {isAdmin && <button className="icon-btn" title="Remove" onClick={() => remove(c)}><Ic as={X} /></button>}
                </li>
              ))}
              {guards.map((g) => (
                <li key={`g${g.id}`} className="card contact">
                  <div className="grow">
                    <div className="title">{g.name}</div>
                    <div className="small muted">Security guard</div>
                  </div>
                  <a className="call-btn" href={`tel:${g.phone}`}><Ic as={Phone} /> {g.phone}</a>
                </li>
              ))}
            </ul>
          </section>
        )
      })}
      {!data.contacts.length && !data.securityTeam.length && <Empty>No contacts added yet.</Empty>}

      {isAdmin && (
        <>
          <ContactForm sid={sid} onAdded={reload} />
          <p className="small"><Link to="/admin/guards">Manage security guard accounts →</Link></p>
        </>
      )}
    </>
  )
}

function ContactForm({ sid, onAdded }) {
  const empty = { name: '', title: '', phone: '', category: 'OFFICE', hours: '' }
  const [open, setOpen] = useState(false)
  const [form, setForm] = useState(empty)
  const [error, setError] = useState(null)
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value })

  const save = async (e) => {
    e.preventDefault()
    try {
      await api(`/societies/${sid}/contacts`, { method: 'POST', body: form })
      setForm(empty)
      setOpen(false)
      setError(null)
      onAdded()
    } catch (err) { setError(err.message) }
  }

  if (!open) return <button className="primary add-btn" onClick={() => setOpen(true)}>＋ Add a contact</button>
  return (
    <form className="card" onSubmit={save}>
      <label>Name<input value={form.name} onChange={set('name')} placeholder="e.g. Mr. Sharma / Society office" required /></label>
      <div className="row gap">
        <label className="grow">Role / title<input value={form.title} onChange={set('title')} placeholder="e.g. Chairman" /></label>
        <label className="grow">Group
          <select value={form.category} onChange={set('category')}>
            {GROUPS.map(([k, l]) => <option key={k} value={k}>{l}</option>)}
          </select>
        </label>
      </div>
      <div className="row gap">
        <label className="grow">Phone<input value={form.phone} onChange={set('phone')} required /></label>
        <label className="grow">Hours<input value={form.hours} onChange={set('hours')} placeholder="e.g. 9 AM - 6 PM" /></label>
      </div>
      <ErrorBox error={error} />
      <div className="row gap">
        <button type="button" className="secondary grow" onClick={() => setOpen(false)}>Cancel</button>
        <button className="primary grow">Add</button>
      </div>
    </form>
  )
}
