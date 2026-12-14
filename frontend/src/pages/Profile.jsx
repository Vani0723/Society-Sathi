import { Building2, Check, KeyRound, Lock, Pencil, Phone, Plus, Smartphone } from 'lucide-react'
import { AmenityIcon, CatLabel, Ic } from '../components/icons.jsx'
import { useEffect, useState } from 'react'
import { Link, useLocation } from 'react-router-dom'
import { api } from '../api.js'
import { useAuth } from '../auth.jsx'
import { useApi } from '../hooks.js'
import { Empty, ErrorBox, Pill } from '../components/ui.jsx'
import { fmtDate, isoDay, visitText, workWindow } from '../format.js'
import StaffProfile from './staff/StaffProfile.jsx'

const ROLE_LABEL = { RESIDENT: 'Resident', STAFF: 'Staff', SECURITY: 'Security guard', ADMIN: 'Society admin' }

export const initials = (name = '') =>
  name.replace(/^Admin - /, 'Society Admin ').replace(/\(.*?\)/g, '').trim().split(/\s+/)
    .filter((w) => /^\p{L}/u.test(w)).slice(0, 2).map((w) => w[0].toUpperCase()).join('') || '?'

export default function Profile() {
  const { user, logout } = useAuth()
  const { hash } = useLocation()
  // Links like /profile#my-staff jump to that section once it has rendered.
  useEffect(() => {
    if (!hash) return
    const t = setTimeout(() => document.querySelector(hash)?.scrollIntoView({ behavior: 'smooth' }), 400)
    return () => clearTimeout(t)
  }, [hash])
  return (
    <div className="two-col profile">
      <section>
      <div className="card profile-head">
        <div className="avatar big">{initials(user.name)}</div>
        <div>
          <div className="title">{user.name}</div>
          <div className="small muted">{ROLE_LABEL[user.role]}{user.residentType && ` · ${user.residentType === 'OWNER' ? 'Owner' : 'Tenant'}`}</div>
          <div className="small muted">
            <Ic as={Smartphone} /> {user.phone}{user.alternatePhone && ` · ${user.alternatePhone}`}
          </div>
          {user.societyName && <div className="small muted"><Ic as={Building2} /> {user.societyName}{user.flatNumber && ` · Flat ${user.flatNumber}`}</div>}
          {user.createdAt && <div className="small muted">Member since {fmtDate(user.createdAt)}</div>}
        </div>
      </div>

      <EditAccount />
      <ChangePassword />
      <button className="secondary logout-btn" onClick={logout}>Log out</button>
      </section>
      <section>
      {user.role === 'RESIDENT' && <MyStaff />}
      {user.role === 'RESIDENT' && <MyClubAccess societyId={user.societyId} />}
      {user.role === 'STAFF' && <StaffProfile />}
      </section>
    </div>
  )
}

// ---------------------------------------------------------------- account

function EditAccount() {
  const { user, refresh } = useAuth()
  const [open, setOpen] = useState(false)
  const [form, setForm] = useState({ name: user.name, alternatePhone: user.alternatePhone ?? '', residentType: user.residentType ?? '' })
  const [error, setError] = useState(null)
  const [saved, setSaved] = useState(false)
  const set = (k) => (e) => { setSaved(false); setForm({ ...form, [k]: e.target.value }) }

  const save = async (e) => {
    e.preventDefault()
    try {
      await api('/profile', { method: 'PUT', body: { ...form, residentType: form.residentType || null } })
      await refresh()
      setError(null)
      setSaved(true)
    } catch (err) { setError(err.message) }
  }

  return (
    <>
      <h2>Account</h2>
      {!open ? <button className="secondary" onClick={() => setOpen(true)}><Ic as={Pencil} /> Edit my details</button> : (
        <form className="card" onSubmit={save}>
          <label>Name<input value={form.name} onChange={set('name')} required maxLength={80} /></label>
          <label>Mobile number (login)<input value={user.phone} disabled /></label>
          <label>Alternate number (optional)<input inputMode="numeric" maxLength={10} value={form.alternatePhone} onChange={set('alternatePhone')} placeholder="e.g. a family member" /></label>
          {user.role === 'RESIDENT' && (
            <label>I am the
              <select value={form.residentType} onChange={set('residentType')}>
                <option value="">Prefer not to say</option>
                <option value="OWNER">Owner</option>
                <option value="TENANT">Tenant</option>
              </select>
            </label>
          )}
          {user.role === 'RESIDENT' && <p className="small muted">Moved to another flat? Ask your society admin to update it.</p>}
          <ErrorBox error={error} />
          {saved && <div className="success">Saved.</div>}
          <div className="row gap">
            <button type="button" className="secondary grow" onClick={() => setOpen(false)}>Close</button>
            <button className="primary grow">Save</button>
          </div>
        </form>
      )}
    </>
  )
}

function ChangePassword() {
  const [open, setOpen] = useState(false)
  const [form, setForm] = useState({ currentPassword: '', newPassword: '', confirm: '' })
  const [error, setError] = useState(null)
  const [done, setDone] = useState(false)
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value })

  const save = async (e) => {
    e.preventDefault()
    if (form.newPassword !== form.confirm) return setError('The new passwords do not match')
    try {
      await api('/profile/password', { method: 'POST', body: { currentPassword: form.currentPassword, newPassword: form.newPassword } })
      setError(null)
      setDone(true)
      setForm({ currentPassword: '', newPassword: '', confirm: '' })
    } catch (err) { setError(err.message) }
  }

  if (!open) return <button className="secondary" onClick={() => setOpen(true)}><Ic as={KeyRound} /> Change password</button>
  return (
    <form className="card" onSubmit={save}>
      <label>Current password<input type="password" value={form.currentPassword} onChange={set('currentPassword')} required autoComplete="current-password" /></label>
      <label>New password (min. 6)<input type="password" minLength={6} value={form.newPassword} onChange={set('newPassword')} required autoComplete="new-password" /></label>
      <label>Repeat new password<input type="password" minLength={6} value={form.confirm} onChange={set('confirm')} required autoComplete="new-password" /></label>
      <ErrorBox error={error} />
      {done && <div className="success">Password changed.</div>}
      <div className="row gap">
        <button type="button" className="secondary grow" onClick={() => setOpen(false)}>Close</button>
        <button className="primary grow">Change password</button>
      </div>
    </form>
  )
}

// ---------------------------------------------------------------- resident: staff working for me

function MyStaff() {
  const { data, error, reload } = useApi('/engagements/mine', { live: ['notification'] })
  const current = (data ?? []).filter((e) => e.status === 'ACTIVE')
  const waiting = (data ?? []).filter((e) => e.status === 'REQUESTED')

  return (
    <>
      <h2 id="my-staff">Staff working for me</h2>
      <ErrorBox error={error} />
      {data && current.length === 0 && waiting.length === 0 && (
        <Empty>No staff yet. Already have a cook or maid? Add them below, or <Link to="/find">find someone new</Link>.</Empty>
      )}
      <ul className="list">
        {[...current, ...waiting].map((e) => (
          <li key={e.id} className="card row between">
            <div>
              <div className="title">{e.staff.name}</div>
              <div className="small muted">
                <CatLabel c={e.staff.category} />{visitText(e) && ` · ${visitText(e)}`} · since {fmtDate(e.startDate)}
                {e.endDate && ` → ${fmtDate(e.endDate)}`}
              </div>
              {e.staff.phone && <a className="small" href={`tel:${e.staff.phone}`}><Ic as={Phone} /> {e.staff.phone}</a>}
            </div>
            <Pill status={e.status}>{e.status === 'REQUESTED' ? 'Waiting for them to confirm' : undefined}</Pill>
          </li>
        ))}
      </ul>
      <AddExistingStaff onAdded={reload} />
    </>
  )
}

function AddExistingStaff({ onAdded }) {
  const [open, setOpen] = useState(false)
  const [phone, setPhone] = useState('')
  const [found, setFound] = useState(null)
  const [form, setForm] = useState({ startDate: isoDay(), visitTime: '' })
  const [error, setError] = useState(null)
  const [done, setDone] = useState(null)

  const lookup = async (e) => {
    e.preventDefault()
    setFound(null)
    setDone(null)
    try { setFound(await api(`/staff/lookup?phone=${encodeURIComponent(phone)}`)); setError(null) } catch (err) { setError(err.message) }
  }

  const add = async (e) => {
    e.preventDefault()
    try {
      await api('/engagements', {
        method: 'POST',
        body: { staffId: found.id, type: 'REGULAR', startDate: form.startDate, visitTime: form.visitTime || null, alreadyWorking: true },
      })
      setDone(`Sent to ${found.name}. They'll appear here once they confirm in their app.`)
      setFound(null)
      setPhone('')
      setError(null)
      onAdded()
    } catch (err) { setError(err.message) }
  }

  if (!open) return <button className="secondary" onClick={() => setOpen(true)}><Ic as={Plus} /> Add staff who already works for me</button>
  return (
    <div className="card">
      <div className="title">Add someone who already works for you</div>
      <p className="small muted">Enter their mobile number. They must have SocietySathi and will be asked to confirm, so nobody can be added without agreeing.</p>
      <form className="row gap" onSubmit={lookup}>
        <input className="grow" inputMode="numeric" maxLength={10} placeholder="10-digit mobile number" value={phone} onChange={(e) => setPhone(e.target.value.replace(/\D/g, ''))} />
        <button className="secondary" disabled={phone.length !== 10}>Find</button>
      </form>
      {found && (
        <form className="found" onSubmit={add}>
          <div className="title">{found.name} {found.verified && <span className="verified"><Ic as={Check} /> Verified</span>}</div>
          <div className="small muted"><CatLabel c={found.category} />{found.hometown && ` · from ${found.hometown}`}</div>
          <div className="row gap">
            <label className="grow">Working for me since<input type="date" max={isoDay()} value={form.startDate} onChange={(e) => setForm({ ...form, startDate: e.target.value })} required /></label>
            <label className="grow">Usually comes at<input type="time" min={workWindow(found.category)[0]} max={workWindow(found.category)[1]} step={900} value={form.visitTime} onChange={(e) => setForm({ ...form, visitTime: e.target.value })} /></label>
          </div>
          <button className="primary">Send for confirmation</button>
        </form>
      )}
      <ErrorBox error={error} />
      {done && <div className="success">{done}</div>}
      <button className="link-muted small" onClick={() => setOpen(false)}>Close</button>
    </div>
  )
}

// ---------------------------------------------------------------- resident: clubhouse access

function MyClubAccess({ societyId }) {
  const { data } = useApi(societyId ? `/societies/${societyId}/amenities` : null)
  const membersOnly = (data ?? []).filter((a) => a.membersOnly)
  if (!membersOnly.length) return null
  return (
    <>
      <h2>My clubhouse access</h2>
      <div className="card">
        {membersOnly.map((a) => (
          <div key={a.id} className="row between access-row">
            <span className="with-ic"><AmenityIcon type={a.type} />{a.name}</span>
            {a.myAccess
              ? <span className="pill green"><Ic as={Check} /> Member{a.myValidUntil ? ` till ${fmtDate(a.myValidUntil)}` : ''}</span>
              : a.myRequestPending
                ? <span className="pill orange">⏳ Waiting for office</span>
                : <Link className="pill grey" to="/society?tab=club"><Ic as={Lock} /> Not a member · I am →</Link>}
          </div>
        ))}
        <Link className="small" to="/society?tab=club">See all facilities →</Link>
      </div>
    </>
  )
}

