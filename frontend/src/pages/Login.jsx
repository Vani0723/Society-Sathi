import { useState } from 'react'
import { Link } from 'react-router-dom'
import { useAuth } from '../auth.jsx'
import { ErrorBox } from '../components/ui.jsx'
import AuthShell from '../components/AuthShell.jsx'
import VerifyEmail from '../components/VerifyEmail.jsx'
import { api } from '../api.js'

const DEMO = [
  ['Resident', '9100000001'],
  ['Cook (staff)', '9200000001'],
  ['Security guard', '9000000001'],
  ['Society admin', '9300000001'],
  ['New resident (1st login)', '9100000004', 'welcome123'],
]

export default function Login() {
  const { login } = useAuth()
  const [phone, setPhone] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const [verification, setVerification] = useState(null)

  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      await login(phone, password)
    } catch (err) {
      if (err.code === 'EMAIL_NOT_VERIFIED') {
        // Signed up earlier but never typed the code: send one now and show the code step.
        try {
          setVerification(await api('/auth/resend-code', { method: 'POST', body: { phone } }))
        } catch (e2) {
          setError(`${err.message} ${e2.message}`)
        }
      } else {
        setError(err.message)
      }
    } finally {
      setBusy(false)
    }
  }

  if (verification) {
    return (
      <AuthShell title="One more step" subtitle="Confirm your email to finish signing up.">
        <VerifyEmail verification={verification} onBack={() => setVerification(null)} />
      </AuthShell>
    )
  }

  return (
    <AuthShell title="Welcome back" subtitle="Log in with your mobile number.">
      <form className="card" onSubmit={submit}>
        <label>Mobile number
          <input inputMode="numeric" maxLength={10} value={phone} onChange={(e) => setPhone(e.target.value)} autoComplete="username" required />
        </label>
        <label>Password
          <input type="password" value={password} onChange={(e) => setPassword(e.target.value)} autoComplete="current-password" required />
        </label>
        <ErrorBox error={error} />
        <button className="primary" disabled={busy}>{busy ? 'Logging in…' : 'Log in'}</button>
        <div className="row between small">
          <span className="muted">New here? <Link to="/register">Create an account</Link></span>
          <Link to="/forgot">Forgot password?</Link>
        </div>
      </form>

      <div className="card demo">
        <div className="small muted">Try a demo account (password <b>password123</b> unless shown)</div>
        <div className="demo-grid">
          {DEMO.map(([label, p, pw = 'password123']) => (
            <button key={p} type="button" className="secondary small" onClick={() => { setPhone(p); setPassword(pw) }}>
              <b>{label}</b><span className="muted">{p}{pw !== 'password123' && ` · ${pw}`}</span>
            </button>
          ))}
        </div>
      </div>
    </AuthShell>
  )
}
