import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api.js'
import { useAuth } from '../auth.jsx'
import { ErrorBox } from '../components/ui.jsx'
import AuthShell from '../components/AuthShell.jsx'
import { CATEGORIES, WEEKDAYS } from '../format.js'
import { AvailabilityFields, CapacityFields, RateFields } from '../components/StaffFields.jsx'
import VerifyEmail from '../components/VerifyEmail.jsx'

export default function Register() {
  const { register } = useAuth()
  const [societies, setSocieties] = useState([])
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const [verification, setVerification] = useState(null)
  const [form, setForm] = useState({
    role: 'RESIDENT', name: '', phone: '', password: '', email: '',
    societyId: '', flatNumber: '', maxFlats: '', maxJobsPerDay: '',
    category: 'COOK', experienceYears: '', expectedMonthlyRate: '', dailyRate: '', perVisitRate: '', hometown: '', skills: '', societyIds: [],
    workingDays: WEEKDAYS.slice(0, 6), freeSlots: ['MORNING', 'EVENING'],
  })

  useEffect(() => { api('/societies').then(setSocieties).catch((e) => setError(e.message)) }, [])

  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value })
  const toggleSociety = (id) =>
    setForm({ ...form, societyIds: form.societyIds.includes(id) ? form.societyIds.filter((x) => x !== id) : [...form.societyIds, id] })

  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    const num = (v) => (v === '' ? null : Number(v))
    try {
      const res = await register({
        ...form,
        email: form.role === 'RESIDENT' ? form.email.trim() : null,
        societyId: num(form.societyId),
        experienceYears: num(form.experienceYears),
        expectedMonthlyRate: num(form.expectedMonthlyRate),
        dailyRate: num(form.dailyRate),
        perVisitRate: num(form.perVisitRate),
        maxFlats: num(form.maxFlats),
        maxJobsPerDay: num(form.maxJobsPerDay),
      })
      if (res.verification) { setVerification(res.verification); setBusy(false) }
    } catch (err) {
      setError(err.message)
      setBusy(false)
    }
  }

  const isStaff = form.role === 'STAFF'
  if (verification) {
    return (
      <AuthShell title="Check your email" subtitle="One last step and you're in.">
        <VerifyEmail verification={verification} onBack={() => setVerification(null)} />
      </AuthShell>
    )
  }
  return (
    <AuthShell title="Create your account" subtitle="It takes a minute.">
      <form className="card" onSubmit={submit}>
        <div className="segmented">
          <button type="button" className={!isStaff ? 'on' : ''} onClick={() => setForm({ ...form, role: 'RESIDENT' })}>I live in a society</button>
          <button type="button" className={isStaff ? 'on' : ''} onClick={() => setForm({ ...form, role: 'STAFF' })}>I'm a cook / maid / worker</button>
        </div>

        <label>Full name<input value={form.name} onChange={set('name')} required /></label>
        <label>Mobile number<input inputMode="numeric" maxLength={10} value={form.phone} onChange={set('phone')} required /></label>
        <label>Password (min. 6)<input type="password" minLength={6} value={form.password} onChange={set('password')} required /></label>

        {!isStaff ? (
          <>
            <label>Society
              <select value={form.societyId} onChange={set('societyId')} required>
                <option value="">Choose…</option>
                {societies.map((s) => <option key={s.id} value={s.id}>{s.name}</option>)}
              </select>
            </label>
            <label>Flat number<input value={form.flatNumber} onChange={set('flatNumber')} placeholder="e.g. A-101" required /></label>
            <label>Email<span className="hint">we'll send a code to confirm it's you</span>
              <input type="email" value={form.email} onChange={set('email')} autoComplete="email" placeholder="you@example.com" required />
            </label>
          </>
        ) : (
          <>
            <label>Work type
              <select value={form.category} onChange={set('category')}>
                {Object.entries(CATEGORIES).map(([k, v]) => <option key={k} value={k}>{v.icon} {v.label}</option>)}
              </select>
            </label>
            <label>Skills<input value={form.skills} onChange={set('skills')} placeholder="e.g. North Indian, rotis, tiffin" /></label>
            <label>Experience (years)<input type="number" min={0} value={form.experienceYears} onChange={set('experienceYears')} /></label>
            <RateFields form={form} set={set} />
            <AvailabilityFields workingDays={form.workingDays} freeSlots={form.freeSlots} onChange={(v) => setForm({ ...form, ...v })} />
            <CapacityFields category={form.category} form={form} set={set} />
            <label>Hometown<input value={form.hometown} onChange={set('hometown')} /></label>
            <fieldset>
              <legend>Societies where you work / can work</legend>
              {societies.map((s) => (
                <label key={s.id} className="check">
                  <input type="checkbox" checked={form.societyIds.includes(s.id)} onChange={() => toggleSociety(s.id)} /> {s.name}
                </label>
              ))}
            </fieldset>
          </>
        )}

        <ErrorBox error={error} />
        <button className="primary" disabled={busy}>{busy ? 'Creating…' : 'Create account'}</button>
        <p className="muted small">Already registered? <Link to="/login">Log in</Link></p>
        {!isStaff && <p className="muted small">Moving in? Your society office can also create your account and SMS you a password.</p>}
        <p className="muted small">Security guards: your society admin creates your account.</p>
      </form>
    </AuthShell>
  )
}
