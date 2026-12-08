import { useState } from 'react'
import { Link } from 'react-router-dom'
import { useAuth } from '../auth.jsx'
import { ErrorBox } from '../components/ui.jsx'
import AuthShell from '../components/AuthShell.jsx'

const DEMO = [
  ['Resident', '9100000001'],
  ['Cook (staff)', '9200000001'],
  ['Security guard', '9000000001'],
  ['Society admin', '9300000001'],
]

export default function Login() {
  const { login } = useAuth()
  const [phone, setPhone] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)

  const submit = async (e) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      await login(phone, password)
    } catch (err) {
      setError(err.message)
    } finally {
      setBusy(false)
    }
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
        <p className="muted small">New here? <Link to="/register">Create an account</Link></p>
      </form>

      <div className="card demo">
        <div className="small muted">Try a demo account (password <b>password123</b>)</div>
        <div className="demo-grid">
          {DEMO.map(([label, p]) => (
            <button key={p} type="button" className="secondary small" onClick={() => { setPhone(p); setPassword('password123') }}>
              <b>{label}</b><span className="muted">{p}</span>
            </button>
          ))}
        </div>
      </div>
    </AuthShell>
  )
}
