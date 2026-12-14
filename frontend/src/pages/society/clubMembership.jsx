import { FileUp, TriangleAlert, X } from 'lucide-react'
import { Ic } from '../../components/icons.jsx'
import { useState } from 'react'
import { api } from '../../api.js'
import { ErrorBox } from '../../components/ui.jsx'
import { fmtDate, money } from '../../format.js'

export const PLANS = [
  { months: 1, key: 'feeMonthly', label: '1 month' },
  { months: 3, key: 'feeQuarterly', label: '3 months' },
  { months: 12, key: 'feeYearly', label: '1 year' },
]

export const plansOf = (a) => PLANS.filter((p) => a[p.key] != null)

/** "₹600/month · ₹1,600/3 months · ₹6,000/year" */
export function FeeLine({ amenity }) {
  const plans = plansOf(amenity)
  if (!plans.length) return null
  return (
    <div className="rates">
      {plans.map((p) => <span key={p.months} className="rate"><b>{money(amenity[p.key])}</b>/{p.months === 1 ? 'month' : p.months === 12 ? 'year' : '3 months'}</span>)}
    </div>
  )
}

// ---------------------------------------------------------------- join & pay

function addMonths(iso, months) {
  const d = iso ? new Date(iso + 'T00:00:00') : new Date()
  d.setMonth(d.getMonth() + months)
  return d
}

function loadRazorpay() {
  if (window.Razorpay) return Promise.resolve()
  return new Promise((resolve, reject) => {
    const s = document.createElement('script')
    s.src = 'https://checkout.razorpay.com/v1/checkout.js'
    s.onload = resolve
    s.onerror = () => reject(new Error('Could not load the payment page. Check your internet connection.'))
    document.body.appendChild(s)
  })
}

/** Join (or renew) a members-only facility. Paid = active at once, no admin step. */
export function JoinSheet({ sid, amenity, onClose, onDone }) {
  const plans = plansOf(amenity)
  const [months, setMonths] = useState(plans[plans.length - 1]?.months ?? 1)
  const [order, setOrder] = useState(null) // demo mode: waiting for the "pay" tap
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)
  const renewing = amenity.myAccess && amenity.myValidUntil
  const fee = amenity[PLANS.find((p) => p.months === months).key]
  const until = addMonths(renewing ? amenity.myValidUntil : null, months)
  const monthly = amenity.feeMonthly

  const confirm = async (o, body) => {
    const r = await api(`/societies/${sid}/payments/${o.paymentId}/confirm`, { method: 'POST', body })
    onDone(`Payment of ${money(r.amount)} done. You're a ${r.amenityName} member till ${fmtDate(r.validUntil)}.`)
  }

  const start = async () => {
    setBusy(true)
    setError(null)
    try {
      const o = await api(`/societies/${sid}/amenities/${amenity.id}/join`, { method: 'POST', body: { months } })
      if (o.provider === 'DEMO') { setOrder(o); return }
      await loadRazorpay()
      const rzp = new window.Razorpay({
        key: o.keyId, order_id: o.orderId, amount: o.amount * 100, currency: 'INR',
        name: 'SocietySathi', description: `${o.amenityName}, ${o.months} month${o.months > 1 ? 's' : ''}`,
        prefill: { name: o.name, contact: o.phone }, theme: { color: '#23753f' },
        handler: (res) => confirm(o, {
          razorpayOrderId: res.razorpay_order_id, razorpayPaymentId: res.razorpay_payment_id, razorpaySignature: res.razorpay_signature,
        }).catch((e) => { setError(e.message); setBusy(false) }),
        modal: { ondismiss: () => setBusy(false) },
      })
      rzp.on('payment.failed', (r) => setError(r.error?.description || 'Payment failed. No money was taken.'))
      rzp.open()
    } catch (e) {
      setError(e.message)
    } finally {
      setBusy((b) => (window.Razorpay ? b : false))
    }
  }

  return (
    <div className="sheet-backdrop" onClick={onClose}>
      <div className="sheet" onClick={(e) => e.stopPropagation()}>
        <div className="row between">
          <h3>{renewing ? 'Renew' : 'Join'} {amenity.name}</h3>
          <button type="button" className="icon-btn" onClick={onClose} aria-label="Close"><Ic as={X} /></button>
        </div>
        {!order ? (
          <>
            <div className="plan-list">
              {plans.map((p) => {
                const price = amenity[p.key]
                const save = monthly && p.months > 1 ? monthly * p.months - price : 0
                return (
                  <button key={p.months} type="button" className={`plan ${months === p.months ? 'on' : ''}`} onClick={() => setMonths(p.months)}>
                    <span className="plan-name">{p.label}</span>
                    <b>{money(price)}</b>
                    {save > 0 && <span className="plan-save">save {money(save)}</span>}
                  </button>
                )
              })}
            </div>
            <div className="estimate">
              <span className="small muted">{renewing ? `Added on top of your current membership (till ${fmtDate(amenity.myValidUntil)})` : 'Starts today'}</span>
              <span>Access till <b>{fmtDate(until.toISOString().slice(0, 10))}</b> for your whole flat</span>
            </div>
            <p className="small muted">Pay by UPI, card or net banking. Access is given the moment the payment goes through. No approval needed.</p>
            <ErrorBox error={error} />
            <button className="primary" disabled={busy} onClick={start}>{busy ? 'Opening payment…' : `Pay ${money(fee)}`}</button>
          </>
        ) : (
          <>
            <div className="warn">Demo mode: payment keys aren't set up for this society, so no real money moves. Tap below to act as if you paid.</div>
            <div className="estimate"><span>{order.amenityName}, {order.months} month{order.months > 1 ? 's' : ''}</span><b>{money(order.amount)}</b></div>
            <ErrorBox error={error} />
            <button className="primary" disabled={busy} onClick={async () => { setBusy(true); try { await confirm(order, {}) } catch (e) { setError(e.message); setBusy(false) } }}>
              Pay {money(order.amount)} (demo)
            </button>
          </>
        )}
      </div>
    </div>
  )
}

// ---------------------------------------------------------------- office member list upload

/** Minimal CSV reader: quotes, commas or semicolons, Windows line ends, Excel's BOM. */
export function parseCsv(text) {
  text = text.replace(/^﻿/, '')
  const firstLine = text.split(/\r?\n/, 1)[0]
  const sep = (firstLine.match(/;/g)?.length ?? 0) > (firstLine.match(/,/g)?.length ?? 0) ? ';' : firstLine.includes('\t') && !firstLine.includes(',') ? '\t' : ','
  const rows = []
  let row = [], cell = '', quoted = false
  for (let i = 0; i < text.length; i++) {
    const c = text[i]
    if (quoted) {
      if (c === '"' && text[i + 1] === '"') { cell += '"'; i++ }
      else if (c === '"') quoted = false
      else cell += c
    } else if (c === '"') quoted = true
    else if (c === sep) { row.push(cell.trim()); cell = '' }
    else if (c === '\n' || c === '\r') {
      if (c === '\r' && text[i + 1] === '\n') i++
      row.push(cell.trim()); cell = ''
      if (row.some((x) => x !== '')) rows.push(row)
      row = []
    } else cell += c
  }
  row.push(cell.trim())
  if (row.some((x) => x !== '')) rows.push(row)
  return rows
}

const MONTHS = ['jan', 'feb', 'mar', 'apr', 'may', 'jun', 'jul', 'aug', 'sep', 'oct', 'nov', 'dec']
const iso = (y, m, d) => {
  if (y < 100) y += 2000
  const dt = new Date(Date.UTC(y, m - 1, d))
  return dt.getUTCMonth() === m - 1 && dt.getUTCDate() === d ? dt.toISOString().slice(0, 10) : undefined
}

/** Dates as offices write them: 2027-03-31, 31/03/2027, 31-3-27, 31.03.2027, 31 Mar 2027, Mar 31, 2027. undefined = can't read. */
export function parseDate(s) {
  s = (s ?? '').trim()
  if (!s || /^(-|na|n\/a|none|no expiry|lifetime|life|permanent)$/i.test(s)) return null
  let m
  if ((m = s.match(/^(\d{4})[-/.](\d{1,2})[-/.](\d{1,2})/))) return iso(+m[1], +m[2], +m[3])
  if ((m = s.match(/^(\d{1,2})[-/.](\d{1,2})[-/.](\d{2,4})$/))) return iso(+m[3], +m[2], +m[1]) // Indian day/month/year
  if ((m = s.match(/^(\d{1,2})[\s-]+([a-z]{3})[a-z]*[\s,-]+(\d{2,4})$/i))) return MONTHS.indexOf(m[2].toLowerCase()) >= 0 ? iso(+m[3], MONTHS.indexOf(m[2].toLowerCase()) + 1, +m[1]) : undefined
  if ((m = s.match(/^([a-z]{3})[a-z]*\s+(\d{1,2}),?\s+(\d{2,4})$/i))) return MONTHS.indexOf(m[1].toLowerCase()) >= 0 ? iso(+m[3], MONTHS.indexOf(m[1].toLowerCase()) + 1, +m[2]) : undefined
  return undefined
}

/** Works out which column is which from the header, whatever the office called them. */
export function readMemberList(text) {
  const rows = parseCsv(text)
  if (!rows.length) return { rows: [], problems: ['The file is empty.'] }
  const head = rows[0].map((h) => h.toLowerCase())
  const find = (re) => head.findIndex((h) => re.test(h))
  let flat = find(/flat|unit|apartment|apt|house|door|villa/)
  let card = find(/card|member(ship)?\s*(no|number|id|#)|receipt|^id$|ref/)
  let until = find(/valid|expir|until|till|end|due/)
  let start = 1
  if (flat < 0) { // no header row: assume flat, card number, valid until
    flat = 0; card = rows[0].length > 1 ? 1 : -1; until = rows[0].length > 2 ? 2 : -1; start = 0
  }
  const out = [], problems = []
  const today = new Date().toLocaleDateString('en-CA') // yyyy-mm-dd, local
  rows.slice(start).forEach((r, i) => {
    const line = i + start + 1
    const rawDate = until >= 0 ? r[until] : ''
    const validUntil = parseDate(rawDate)
    if (validUntil === undefined) { problems.push(`Row ${line}: couldn't read the date "${rawDate}", skipped`); return }
    if (validUntil && validUntil < today) { problems.push(`Row ${line}: ${r[flat] || 'no flat'} expired on ${fmtDate(validUntil)}, skipped`); return }
    out.push({ flat: r[flat] ?? '', membershipNo: card >= 0 ? r[card] || null : null, validUntil })
  })
  return { rows: out, problems, columns: { flat: rows[0][flat], card: card >= 0 ? rows[0][card] : null, until: until >= 0 ? rows[0][until] : null, header: start === 1 } }
}

const TEMPLATE = 'Flat,Card no,Valid until\nA-101,POOL-1001,31/03/2027\nB-204,POOL-1002,\n'

export function ImportMembers({ sid, amenity, onDone }) {
  const [parsed, setParsed] = useState(null)
  const [fileName, setFileName] = useState('')
  const [result, setResult] = useState(null)
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)

  const pick = async (e) => {
    const f = e.target.files[0]
    e.target.value = ''
    if (!f) return
    setResult(null); setError(null); setFileName(f.name)
    if (/\.xlsx?$/i.test(f.name)) { setParsed(null); setError('Excel file: open it in Excel or Google Sheets and use File → Save as / Download → CSV, then upload that.'); return }
    setParsed(readMemberList(await f.text()))
  }

  const upload = async () => {
    setBusy(true)
    try {
      const r = await api(`/societies/${sid}/amenities/${amenity.id}/members/import`, { method: 'POST', body: { rows: parsed.rows } })
      setResult({ ...r, problems: [...parsed.problems, ...r.problems] })
      setParsed(null)
      onDone()
    } catch (e) { setError(e.message) } finally { setBusy(false) }
  }

  return (
    <div className="claim">
      <div className="title small">Upload the office's member list</div>
      <div className="small muted">
        A CSV file with the flat number and, if you have them, the card number and the date it's valid until. Column names can be anything like
        “Flat / Unit”, “Card no / Receipt”, “Valid till / Expiry”. Every flat on the list gets access straight away, and waiting
        “I'm a member” requests from those flats are approved automatically.
      </div>
      <div className="row gap wrap">
        <label className="btn secondary small file-btn"><Ic as={FileUp} /> Choose CSV file<input type="file" accept=".csv,text/csv,.txt,.xls,.xlsx" onChange={pick} hidden /></label>
        <a className="small" download="member-list-template.csv" href={`data:text/csv;charset=utf-8,${encodeURIComponent(TEMPLATE)}`}>Download a sample</a>
      </div>
      <ErrorBox error={error} />
      {parsed && (
        <div className="import-preview">
          <div className="small"><b>{fileName}</b>: {parsed.rows.length} member{parsed.rows.length === 1 ? '' : 's'} found
            {parsed.columns?.header && <> (flat from “{parsed.columns.flat}”{parsed.columns.card && <>, card from “{parsed.columns.card}”</>}{parsed.columns.until && <>, date from “{parsed.columns.until}”</>})</>}
          </div>
          <table>
            <tbody>
              {parsed.rows.slice(0, 5).map((r, i) => <tr key={i}><td>{r.flat}</td><td className="muted">{r.membershipNo ?? '-'}</td><td>{r.validUntil ? fmtDate(r.validUntil) : 'no expiry'}</td></tr>)}
            </tbody>
          </table>
          {parsed.rows.length > 5 && <div className="small muted">…and {parsed.rows.length - 5} more</div>}
          {parsed.problems.map((p) => <div key={p} className="small warn-text"><Ic as={TriangleAlert} /> {p}</div>)}
          <button className="primary small" disabled={busy || !parsed.rows.length} onClick={upload}>{busy ? 'Uploading…' : `Give ${parsed.rows.length} flat${parsed.rows.length === 1 ? '' : 's'} access`}</button>
        </div>
      )}
      {result && (
        <div className="success small">
          Done: {result.added} new, {result.updated} updated, {result.unchanged} already up to date
          {result.claimsApproved > 0 && `, ${result.claimsApproved} waiting request${result.claimsApproved === 1 ? '' : 's'} approved`}.
          {result.problems.map((p) => <div key={p} className="warn-text"><Ic as={TriangleAlert} /> {p}</div>)}
        </div>
      )}
    </div>
  )
}
