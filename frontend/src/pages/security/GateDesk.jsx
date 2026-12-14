import { Check, LogIn, LogOut, ScanLine, TriangleAlert } from 'lucide-react'
import { CatLabel, Ic } from '../../components/icons.jsx'
import { useCallback, useEffect, useState } from 'react'
import { api } from '../../api.js'
import { useApi } from '../../hooks.js'
import { Empty, ErrorBox } from '../../components/ui.jsx'
import QrScanner from '../../components/QrScanner.jsx'
import { duration, fmtTime } from '../../format.js'

/** The guard's main screen: search staff → mark IN; list of people inside → mark OUT. */
function ScanResultCard({ r, onNext }) {
  const entry = r.action === 'ENTRY'
  return (
    <div className={`card scan-result ${entry ? 'in' : 'out'}`}>
      <div className="scan-action">{entry ? <><Ic as={LogIn} /> ENTRY recorded</> : <><Ic as={LogOut} /> EXIT recorded</>}</div>
      <div className="scan-name">{r.staff.name}</div>
      <div><CatLabel c={r.staff.category} /> · {r.staff.phone}</div>
      <div>
        {r.staff.verified
          ? <span className="pill green"><Ic as={Check} /> ID verified{r.staff.verifiedBy ? ` by ${r.staff.verifiedBy}` : ''}</span>
          : <span className="pill orange"><Ic as={TriangleAlert} /> ID not verified</span>}
      </div>
      <div className="small">
        {entry ? `In at ${fmtTime(r.log.entryTime)}` : `In ${fmtTime(r.log.entryTime)} → out ${fmtTime(r.log.exitTime)} (${duration(r.log.entryTime, r.log.exitTime)})`}
      </div>
      {r.warning && <div className="warn">⏰ {r.warning}</div>}
      <div className="small muted">Check that this is the person in front of you.</div>
      <button className="primary small" onClick={onNext}>Scan next</button>
    </div>
  )
}

export default function GateDesk() {
  const inside = useApi('/gate/inside', { pollMs: 60000, live: ['gate'] })
  const [q, setQ] = useState('')
  const [results, setResults] = useState([])
  const [msg, setMsg] = useState(null)
  const [error, setError] = useState(null)

  useEffect(() => {
    if (q.trim().length < 2) { setResults([]); return }
    const t = setTimeout(() => api(`/gate/staff?q=${encodeURIComponent(q.trim())}`).then(setResults).catch((e) => setError(e.message)), 250)
    return () => clearTimeout(t)
  }, [q])

  const insideIds = new Set((inside.data ?? []).map((l) => l.staffId))

  const markIn = async (s) => {
    try {
      await api('/gate/entry', { method: 'POST', body: { staffId: s.id } })
      setMsg(`${s.name} marked IN at ${fmtTime(new Date().toISOString())}`)
      setError(null)
      setQ('')
      inside.reload()
    } catch (e) { setError(e.message) }
  }

  const markOut = async (log) => {
    try {
      await api(`/gate/${log.id}/exit`, { method: 'POST' })
      setMsg(`${log.staffName} marked OUT`)
      setError(null)
      inside.reload()
    } catch (e) { setError(e.message) }
  }

  // ---- QR / code scanning ----
  const [scanning, setScanning] = useState(false)
  const [code, setCode] = useState('')
  const [result, setResult] = useState(null)
  const [busy, setBusy] = useState(false)

  const submitCode = useCallback(async (text) => {
    setScanning(false)
    setBusy(true)
    try {
      const r = await api('/gate/scan', { method: 'POST', body: { code: text } })
      setResult(r)
      setError(null)
      setMsg(null)
      setCode('')
      inside.reload()
    } catch (e) {
      setResult(null)
      setError(e.message)
    } finally {
      setBusy(false)
    }
  }, [inside.reload])

  return (
    <div className="two-col">
      <section>
      <h2>Scan gate pass</h2>
      {result && <ScanResultCard r={result} onNext={() => { setResult(null); setScanning(true) }} />}
      {scanning
        ? <QrScanner onScan={submitCode} onClose={() => setScanning(false)} />
        : <button className="primary scan-btn" onClick={() => { setResult(null); setError(null); setScanning(true) }}><Ic as={ScanLine} /> Scan QR</button>}
      <form className="row gap" onSubmit={(e) => { e.preventDefault(); submitCode(code) }}>
        <input className="grow code-input" inputMode="numeric" maxLength={6} placeholder="or type 6-digit code"
          value={code} onChange={(e) => setCode(e.target.value.replace(/\D/g, ''))} />
        <button className="secondary" disabled={code.length !== 6 || busy}>Submit</button>
      </form>

      <h2>Search by name</h2>
      <p className="small muted">For staff without a smartphone.</p>
      <input className="search" autoFocus placeholder="Type staff name or phone number…" value={q} onChange={(e) => setQ(e.target.value)} />
      {msg && <div className="success">{msg}</div>}
      <ErrorBox error={error || inside.error} />
      {q.trim().length >= 2 && results.length === 0 && <Empty>No registered staff found. Ask them to register in the app.</Empty>}
      <ul className="list">
        {results.map((s) => (
          <li key={s.id} className="card row between">
            <div>
              <div className="title">{s.name}</div>
              <div className="small muted"><CatLabel c={s.category} /> · {s.phone}</div>
            </div>
            {insideIds.has(s.id)
              ? <span className="pill green">Inside</span>
              : <button className="primary big-btn" onClick={() => markIn(s)}>IN</button>}
          </li>
        ))}
      </ul>

      </section>
      <section>
      <h2>Inside now {inside.data?.length > 0 && <span className="count">{inside.data.length}</span>}</h2>
      {inside.data?.length === 0 && <Empty>Nobody inside.</Empty>}
      <ul className="list">
        {inside.data?.map((l) => (
          <li key={l.id} className="card row between">
            <div>
              <div className="title">{l.staffName}</div>
              <div className="small muted"><CatLabel c={l.category} /> · in at {fmtTime(l.entryTime)} ({duration(l.entryTime, new Date().toISOString())})</div>
            </div>
            <button className="danger big-btn" onClick={() => markOut(l)}>OUT</button>
          </li>
        ))}
      </ul>
      </section>
    </div>
  )
}
