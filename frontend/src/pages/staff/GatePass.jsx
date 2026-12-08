import { useCallback, useEffect, useState } from 'react'
import QRCode from 'qrcode'
import { api } from '../../api.js'
import { useAuth } from '../../auth.jsx'
import { ErrorBox } from '../../components/ui.jsx'

/** Rotating single-use QR pass the staff member shows to the guard. */
export default function GatePass() {
  const { user } = useAuth()
  const [pass, setPass] = useState(null)
  const [qr, setQr] = useState(null)
  const [left, setLeft] = useState(0)
  const [error, setError] = useState(null)

  const load = useCallback(async () => {
    try {
      const p = await api('/staff/me/gate-pass', { method: 'POST' })
      setQr(await QRCode.toDataURL(p.qrText, { width: 320, margin: 2, errorCorrectionLevel: 'M' }))
      setPass(p)
      setError(null)
    } catch (e) { setError(e.message) }
  }, [])

  useEffect(() => { load() }, [load])

  // Countdown; fetch a new pass a few seconds before expiry so the screen is always valid.
  useEffect(() => {
    if (!pass) return
    const id = setInterval(() => {
      const s = Math.max(0, Math.round((new Date(pass.expiresAt) - Date.now()) / 1000))
      setLeft(s)
      if (s <= 5) load()
    }, 1000)
    return () => clearInterval(id)
  }, [pass, load])

  // Coming back to the app (e.g. after locking the phone) should show a fresh pass.
  useEffect(() => {
    const onVisible = () => document.visibilityState === 'visible' && load()
    document.addEventListener('visibilitychange', onVisible)
    return () => document.removeEventListener('visibilitychange', onVisible)
  }, [load])

  return (
    <>
      <h2>My gate pass</h2>
      <div className="card pass">
        <div className="title">{user.name}</div>
        {qr ? <img src={qr} alt="Gate pass QR code" className="pass-qr" /> : <div className="pass-qr placeholder" />}
        <div className="pass-code">{pass ? `${pass.code.slice(0, 3)} ${pass.code.slice(3)}` : '--- ---'}</div>
        <div className="small muted">Changes in {left}s · works once</div>
        <ErrorBox error={error} />
        <button className="secondary small" onClick={load}>New code</button>
      </div>
      <p className="small muted">
        Show this to the security guard when you enter <b>and</b> when you leave. If their camera doesn't work, tell them the 6-digit number.
        Turn your screen brightness up for faster scanning. Screenshots won't work: the code changes every 90 seconds.
      </p>
    </>
  )
}
