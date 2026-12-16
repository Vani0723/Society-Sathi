import { useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api.js'
import { useAuth } from '../auth.jsx'
import { ErrorBox } from '../components/ui.jsx'
import AuthShell from '../components/AuthShell.jsx'

/** Phone → code to the account's email → new password (and logged in). */
export default function ForgotPassword() {
  const { acceptAuth } = useAuth()
  const [phone, setPhone] = useState('')
  const [sent, setSent] = useState(null)
  const [code, setCode] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)

  const send = async (e) => {
    e?.preventDefault()
    setBusy(true)
    setError(null)
    try { setSent(await api('/auth/forgot-password', { method: 'POST', body: { phone } })) } catch (err) { setError(err.message) } finally { setBusy(false) }
  }

  const reset = async (e) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      const res = await api('/auth/reset-password', { method: 'POST', body: { phone, code, newPassword: password } })
      if (res.token) acceptAuth(res)
      else setError('Password changed. Your account is still waiting for the society admin. Log in later.')
    } catch (err) { setError(err.message) } finally { setBusy(false) }
  }

  return (
    <AuthShell title="Forgot password" subtitle="We'll email you a code to set a new one.">
      {!sent ? (
        <form className="card" onSubmit={send}>
          <label>Mobile number<input inputMode="numeric" maxLength={10} value={phone} onChange={(e) => setPhone(e.target.value.replace(/\D/g, ''))} required /></label>
          <ErrorBox error={error} />
          <button className="primary" disabled={busy || phone.length !== 10}>{busy ? 'Sending…' : 'Send code'}</button>
          <p className="muted small">No email on your account? Ask your society office to add it and send you a new password.</p>
          <p className="muted small"><Link to="/login">Back to log in</Link></p>
        </form>
      ) : (
        <form className="card" onSubmit={reset}>
          <p className="small">{sent.message}</p>
          {sent.demoCode && <div className="warn small">Demo mode: no email is sent, so here is the code: <b className="demo-code">{sent.demoCode}</b></div>}
          {sent.emailMasked ? (
            <>
              <label>Code<input className="code-input" inputMode="numeric" autoComplete="one-time-code" maxLength={6} value={code}
                onChange={(e) => setCode(e.target.value.replace(/\D/g, ''))} placeholder="••••••" required /></label>
              <label>New password (min. 6)<input type="password" minLength={6} value={password} onChange={(e) => setPassword(e.target.value)} autoComplete="new-password" required /></label>
              <ErrorBox error={error} />
              <button className="primary" disabled={busy || code.length !== 6}>{busy ? 'Saving…' : 'Set password and log in'}</button>
              <button type="button" className="link-inline small" onClick={() => send()}>Send the code again</button>
            </>
          ) : (
            <button type="button" className="secondary" onClick={() => setSent(null)}>Try another number</button>
          )}
          <p className="muted small"><Link to="/login">Back to log in</Link></p>
        </form>
      )}
    </AuthShell>
  )
}
