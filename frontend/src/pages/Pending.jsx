import { useState } from 'react'
import { useAuth } from '../auth.jsx'

/** Shown to residents whose sign-up has not been approved by the society admin yet. */
export default function Pending() {
  const { user, refresh, logout } = useAuth()
  const [checking, setChecking] = useState(false)

  const check = async () => {
    setChecking(true)
    await refresh()
    setChecking(false)
  }

  const disabled = user.status === 'DISABLED'
  return (
    <div className="auth-page">
      <h1 className="brand big">SocietySathi</h1>
      <div className="card">
        <div className="title">{disabled ? 'Account disabled' : 'Waiting for approval'}</div>
        <p className="small">
          {disabled
            ? `Your account for ${user.societyName} has been disabled. Please contact your society admin.`
            : <>Hi {user.name}, your request to join <b>{user.societyName}</b> (flat {user.flatNumber}) has been sent to the society admin. You can use the app as soon as they approve it.</>}
        </p>
        {!disabled && <button className="primary" onClick={check} disabled={checking}>{checking ? 'Checking…' : 'Check again'}</button>}
        <button className="secondary" onClick={logout}>Log out</button>
      </div>
    </div>
  )
}
