import { useEffect, useState } from 'react'
import { api } from '../api.js'
import { useAuth } from '../auth.jsx'
import { ErrorBox } from './ui.jsx'

/**
 * Step 2 of resident sign-up (and of logging in with an unconfirmed email):
 * type the 6-digit code from the email. Success logs the resident in.
 */
export default function VerifyEmail({ verification, onBack }) {
  const { acceptAuth } = useAuth()
  const [info, setInfo] = useState(verification)
  const [code, setCode] = useState('')
  const [error, setError] = useState(null)
  const [note, setNote] = useState(null)
  const [busy, setBusy] = useState(false)
  const [wait, setWait] = useState(verification.resendInSeconds ?? 60)

  useEffect(() => {
    if (wait <= 0) return
    const t = setTimeout(() => setWait((w) => w - 1), 1000)
    return () => clearTimeout(t)
  }, [wait])

  const verify = async (e) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      acceptAuth(await api('/auth/verify-email', { method: 'POST', body: { phone: info.phone, code } }))
    } catch (err) {
      setError(err.message)
      setBusy(false)
    }
  }

  const resend = async () => {
    setError(null)
    try {
      const v = await api('/auth/resend-code', { method: 'POST', body: { phone: info.phone } })
      setInfo(v)
      setWait(v.resendInSeconds ?? 60)
      setCode('')
      setNote('New code sent.')
    } catch (err) { setError(err.message) }
  }

  return (
    <form className="card" onSubmit={verify}>
      <div className="title">Confirm your email</div>
      <p className="small muted">We sent a 6-digit code to <b>{info.emailMasked}</b>. It works for 10 minutes. Check spam if you can't see it.</p>
      {info.demoCode && (
        <div className="warn small">Demo mode: this server doesn't send emails yet, so here is your code: <b className="demo-code">{info.demoCode}</b></div>
      )}
      <label>Code
        <input className="code-input" inputMode="numeric" autoComplete="one-time-code" maxLength={6} value={code}
          onChange={(e) => setCode(e.target.value.replace(/\D/g, ''))} placeholder="••••••" autoFocus required />
      </label>
      <ErrorBox error={error} />
      {note && !error && <div className="success small">{note}</div>}
      <button className="primary" disabled={busy || code.length !== 6}>{busy ? 'Checking…' : 'Confirm and continue'}</button>
      <div className="row between small">
        <button type="button" className="link-inline" disabled={wait > 0} onClick={resend}>
          {wait > 0 ? `Send a new code in ${wait}s` : 'Send a new code'}
        </button>
        {onBack && <button type="button" className="link-inline" onClick={onBack}>Change details</button>}
      </div>
    </form>
  )
}
