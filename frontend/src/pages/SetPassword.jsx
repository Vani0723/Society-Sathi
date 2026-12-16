import { useState } from 'react'
import { api } from '../api.js'
import { useAuth } from '../auth.jsx'
import { ErrorBox } from '../components/ui.jsx'
import AuthShell from '../components/AuthShell.jsx'

/** First login with the temporary password from the email. Nothing else opens until this is done (the server enforces it too). */
export default function SetPassword() {
  const { user, refresh, logout } = useAuth()
  const [form, setForm] = useState({ password: '', again: '' })
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)

  const save = async (e) => {
    e.preventDefault()
    if (form.password !== form.again) { setError("The two passwords don't match"); return }
    setBusy(true)
    setError(null)
    try {
      await api('/auth/set-password', { method: 'POST', body: { newPassword: form.password } })
      await refresh()
    } catch (err) { setError(err.message); setBusy(false) }
  }

  return (
    <AuthShell title={`Welcome, ${user.name.split(' ')[0]}!`} subtitle="Choose your own password to start using the app.">
      <form className="card" onSubmit={save}>
        <p className="small muted">
          You logged in with the temporary password the society office sent you{user.flatNumber ? <> for flat <b>{user.flatNumber}</b></> : null}.
          Set a password only you know. You'll use it with your mobile number <b>{user.phone}</b> from now on.
        </p>
        <label>New password (min. 6)
          <input type="password" minLength={6} autoComplete="new-password" value={form.password} onChange={(e) => setForm({ ...form, password: e.target.value })} required autoFocus />
        </label>
        <label>Type it again
          <input type="password" minLength={6} autoComplete="new-password" value={form.again} onChange={(e) => setForm({ ...form, again: e.target.value })} required />
        </label>
        <ErrorBox error={error} />
        <button className="primary" disabled={busy}>{busy ? 'Saving…' : 'Save and continue'}</button>
        <button type="button" className="link-muted small" onClick={logout}>Log out</button>
      </form>
    </AuthShell>
  )
}
