import { Check, Clock, Lock, Pencil, X } from 'lucide-react'
import { AmenityIcon, Ic } from '../../components/icons.jsx'
import { useState } from 'react'
import { api } from '../../api.js'
import { useApi } from '../../hooks.js'
import { Empty, ErrorBox } from '../../components/ui.jsx'
import { fmtDate, isoDay } from '../../format.js'
import { FeeLine, ImportMembers, JoinSheet, PLANS } from './clubMembership.jsx'

const AMENITY_TYPES = { POOL: 'Pool', GYM: 'Gym', COURT: 'Court', CLUBHOUSE: 'Clubhouse', PLAY_AREA: 'Play area', HALL: 'Hall', OTHER: 'Other' }
const STATUS = { OPEN: ['Open', 'green'], CLOSED: ['Closed', 'red'], MAINTENANCE: ['Under maintenance', 'orange'] }

export default function ClubTab({ sid, isAdmin, role }) {
  const { data, error, reload } = useApi(`/societies/${sid}/amenities`)
  const [editing, setEditing] = useState(null) // amenity object, or {} for new
  const [members, setMembers] = useState(null) // amenity id
  const [claiming, setClaiming] = useState(null) // amenity id
  const [joining, setJoining] = useState(null) // amenity object
  const [done, setDone] = useState(null)
  const isResident = role === 'RESIDENT'

  return (
    <>
      <ErrorBox error={error} />
      {done && <div className="success">{done}</div>}
      {joining && <JoinSheet sid={sid} amenity={joining} onClose={() => setJoining(null)}
        onDone={(msg) => { setJoining(null); setDone(msg); reload() }} />}
      {isAdmin && !editing && <button className="primary add-btn" onClick={() => setEditing({})}>＋ Add a facility</button>}
      {editing && <AmenityForm sid={sid} amenity={editing} onDone={() => { setEditing(null); reload() }} />}
      {data?.length === 0 && <Empty>No clubhouse facilities added yet.</Empty>}
      <ul className="list">
        {data?.map((a) => {
          const [label, color] = STATUS[a.status]
          return (
            <li key={a.id} className={`card amenity ${members === a.id || claiming === a.id ? 'expanded' : ''}`}>
              <div className="row between">
                <div className="row gap">
                  <span className="amenity-icon"><AmenityIcon type={a.type} size={24} /></span>
                  <div>
                    <div className="title">{a.name}</div>
                    {a.location && <div className="small muted">{a.location}</div>}
                  </div>
                </div>
                <span className={`pill ${color}`}>{label}</span>
              </div>
              {a.statusNote && <div className="small status-note">{a.statusNote}</div>}
              {a.timings && <div className="small with-ic"><Ic as={Clock} />{a.timings}</div>}
              {a.rules && <details className="small"><summary>Rules</summary>{a.rules}</details>}
              <div className="row between">
                {isResident && (a.membersOnly
                  ? (a.myAccess
                    ? <span className="pill green"><Ic as={Check} /> You have access{a.myValidUntil ? ` till ${fmtDate(a.myValidUntil)}` : ''}</span>
                    : a.myRequestPending
                      ? <span className="pill orange">⏳ Membership sent, office to confirm</span>
                      : <span className="pill grey"><Ic as={Lock} /> Members only</span>)
                  : <span className="pill blue">Open to all residents</span>)}
                {isResident && a.membersOnly && a.myAccess && a.myValidUntil && sells(a) && (
                  <button className="secondary small" onClick={() => setJoining(a)}>Renew</button>
                )}
                {isResident && a.myRequestPending && (
                  <button className="link-muted small" onClick={async () => { await api(`/societies/${sid}/amenities/${a.id}/my-membership`, { method: 'DELETE' }); reload() }}>Cancel</button>
                )}
                {!isResident && (
                  <span className="small muted">{a.membersOnly ? `Members only · ${a.memberCount} flat${a.memberCount === 1 ? '' : 's'}` : 'Open to all residents'}</span>
                )}
                {!isResident && a.membersOnly && (
                  <button className="secondary small" onClick={() => setMembers(members === a.id ? null : a.id)}>
                    {members === a.id ? 'Hide members' : 'Members'}
                    {a.pendingRequests > 0 && <span className="pill orange inline-pill">{a.pendingRequests} to confirm</span>}
                  </button>
                )}
              </div>
              {isAdmin && (
                <div className="row gap">
                  <button className="secondary small" onClick={() => setEditing(a)}><Ic as={Pencil} /> Edit / status</button>
                  <button className="danger small" onClick={async () => { if (confirm(`Delete ${a.name}?`)) { await api(`/societies/${sid}/amenities/${a.id}`, { method: 'DELETE' }); reload() } }}>Delete</button>
                </div>
              )}
              {claiming === a.id && <ClaimForm sid={sid} amenity={a} onDone={() => { setClaiming(null); reload() }} />}
              {isResident && a.membersOnly && <FeeLine amenity={a} />}
              {isResident && a.membersOnly && !a.myAccess && !a.myRequestPending && claiming !== a.id && (
                <div className="join-box">
                  {sells(a) && <button className="primary" onClick={() => setJoining(a)}>Join now · pay online</button>}
                  <div className="small muted">
                    Already a member? If your flat is on the office's member list, access shows here by itself.
                    Not showing? <button className="link-inline" onClick={() => setClaiming(a.id)}>Tell the office I'm a member</button>
                  </div>
                </div>
              )}
              {claiming === a.id && <ClaimForm sid={sid} amenity={a} onDone={() => { setClaiming(null); reload() }} />}
              {members === a.id && <Members sid={sid} amenity={a} isAdmin={isAdmin} onChange={reload} />}
            </li>
          )
        })}
      </ul>
    </>
  )
}

const sells = (a) => a.membersOnly && PLANS.some((p) => a[p.key] != null)

function ClaimForm({ sid, amenity, onDone }) {
  const [form, setForm] = useState({ membershipNo: '', validUntil: '' })
  const [error, setError] = useState(null)
  const submit = async (e) => {
    e.preventDefault()
    try {
      await api(`/societies/${sid}/amenities/${amenity.id}/my-membership`, {
        method: 'POST', body: { membershipNo: form.membershipNo || null, validUntil: form.validUntil || null },
      })
      onDone()
    } catch (err) { setError(err.message) }
  }
  return (
    <form className="claim" onSubmit={submit}>
      <div className="title small">Add my {amenity.name} membership</div>
      <div className="row gap wrap">
        <label className="grow">Card / receipt no. (optional)
          <input value={form.membershipNo} maxLength={40} onChange={(e) => setForm({ ...form, membershipNo: e.target.value })} placeholder="e.g. GYM-1042" />
        </label>
        <label>Valid until (optional)
          <input type="date" min={isoDay()} value={form.validUntil} onChange={(e) => setForm({ ...form, validUntil: e.target.value })} />
        </label>
      </div>
      <div className="small muted">This goes to the society admin because your flat isn't on the member list they uploaded. You'll get an alert once it's confirmed.</div>
      <ErrorBox error={error} />
      <div className="row gap">
        <button type="button" className="secondary small" onClick={onDone}>Cancel</button>
        <button className="primary small">Send to admin</button>
      </div>
    </form>
  )
}

const num = (v) => (v === '' || v == null ? null : Number(v))

function AmenityForm({ sid, amenity, onDone }) {
  const isNew = !amenity.id
  const [form, setForm] = useState({
    name: amenity.name ?? '', type: amenity.type ?? 'POOL', location: amenity.location ?? '', timings: amenity.timings ?? '',
    rules: amenity.rules ?? '', membersOnly: amenity.membersOnly ?? false,
    feeMonthly: amenity.feeMonthly ?? '', feeQuarterly: amenity.feeQuarterly ?? '', feeYearly: amenity.feeYearly ?? '', status: amenity.status ?? 'OPEN', statusNote: amenity.statusNote ?? '',
  })
  const [error, setError] = useState(null)
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.type === 'checkbox' ? e.target.checked : e.target.value })

  const save = async (e) => {
    e.preventDefault()
    try {
      await api(`/societies/${sid}/amenities${isNew ? '' : `/${amenity.id}`}`, { method: isNew ? 'POST' : 'PUT', body: { ...form, feeMonthly: num(form.feeMonthly), feeQuarterly: num(form.feeQuarterly), feeYearly: num(form.feeYearly) } })
      onDone()
    } catch (err) { setError(err.message) }
  }

  return (
    <form className="card" onSubmit={save}>
      <div className="title">{isNew ? 'New facility' : `Edit ${amenity.name}`}</div>
      <div className="row gap">
        <label className="grow">Name<input value={form.name} onChange={set('name')} required /></label>
        <label>Type
          <select value={form.type} onChange={set('type')}>
            {Object.entries(AMENITY_TYPES).map(([k, l]) => <option key={k} value={k}>{l}</option>)}
          </select>
        </label>
      </div>
      <label>Location<input value={form.location} onChange={set('location')} placeholder="e.g. Clubhouse, 1st floor" /></label>
      <label>Timings<input value={form.timings} onChange={set('timings')} placeholder="e.g. 6-9 AM, 5-9 PM · closed Mondays" /></label>
      <label>Rules<textarea rows={3} value={form.rules} onChange={set('rules')} /></label>
      <label className="check"><input type="checkbox" checked={form.membersOnly} onChange={set('membersOnly')} /> Members only (paid / registered flats)</label>
      {form.membersOnly && (
        <fieldset>
          <legend>Membership fees (₹). Residents who pay in the app get access at once</legend>
          <div className="rate-inputs">
            <label>1 month<input type="number" min="0" inputMode="numeric" value={form.feeMonthly} onChange={set('feeMonthly')} /></label>
            <label>3 months<input type="number" min="0" inputMode="numeric" value={form.feeQuarterly} onChange={set('feeQuarterly')} /></label>
            <label>1 year<input type="number" min="0" inputMode="numeric" value={form.feeYearly} onChange={set('feeYearly')} /></label>
          </div>
          <span className="hint">Leave a plan empty to not offer it. All empty = joining only through the office.</span>
        </fieldset>
      )}
      <div className="row gap">
        <label>Status
          <select value={form.status} onChange={set('status')}>
            {Object.entries(STATUS).map(([k, [l]]) => <option key={k} value={k}>{l}</option>)}
          </select>
        </label>
        <label className="grow">Status note<input value={form.statusNote} onChange={set('statusNote')} placeholder="e.g. Closed for cleaning till Friday" /></label>
      </div>
      {!isNew && form.status !== amenity.status && <p className="small muted">Residents and guards will be alerted about the status change.</p>}
      <ErrorBox error={error} />
      <div className="row gap">
        <button type="button" className="secondary grow" onClick={onDone}>Cancel</button>
        <button className="primary grow">Save</button>
      </div>
    </form>
  )
}

const SOURCE = { PAYMENT: ['Paid in app', 'green'], OFFICE_LIST: ['From office list', 'blue'], CLAIM: ['Confirmed claim', 'grey'], ADMIN: ['Added by admin', 'grey'] }

function Members({ sid, amenity, isAdmin, onChange }) {
  const amenityId = amenity.id
  const [importing, setImporting] = useState(false)
  const { data, error, reload } = useApi(`/societies/${sid}/amenities/${amenityId}/members`)
  const [form, setForm] = useState({ flatNumber: '', validUntil: '' })
  const [err, setErr] = useState(null)

  const add = async (e) => {
    e.preventDefault()
    try {
      await api(`/societies/${sid}/amenities/${amenityId}/members`, { method: 'POST', body: { flatNumber: form.flatNumber, validUntil: form.validUntil || null } })
      setForm({ flatNumber: '', validUntil: '' })
      setErr(null)
      reload()
      onChange()
    } catch (e2) { setErr(e2.message) }
  }

  const approve = async (m) => {
    await api(`/societies/${sid}/amenities/${amenityId}/members/${m.id}/approve`, { method: 'POST' })
    reload()
    onChange()
  }

  const remove = async (m, reject) => {
    if (!confirm(reject ? `Reject flat ${m.flatNumber}'s membership claim?` : `Remove flat ${m.flatNumber}'s access?`)) return
    await api(`/societies/${sid}/amenities/${amenityId}/members/${m.id}`, { method: 'DELETE' })
    reload()
    onChange()
  }

  return (
    <div className="members">
      {isAdmin && (importing
        ? <ImportMembers sid={sid} amenity={amenity} onDone={() => { reload(); onChange() }} />
        : <button className="secondary small" onClick={() => setImporting(true)}>⬆ Upload office member list (CSV)</button>)}
      <ErrorBox error={error || err} />
      {data?.length === 0 && <div className="small muted">No member flats yet.</div>}
      <table>
        <tbody>
          {data?.map((m) => (
            <tr key={m.id} className={m.pending ? 'pending' : m.active ? '' : 'expired'}>
              <td>
                <b>{m.flatNumber}</b>{m.pending && <span className="pill orange inline-pill">To confirm</span>}
                <div className="small muted">{m.residents.join(', ')}</div>
                {m.membershipNo && <div className="small muted">Card no. {m.membershipNo}</div>}
                {!m.pending && m.source && <span className={`pill ${SOURCE[m.source][1]} inline-pill src`}>{SOURCE[m.source][0]}{m.source === 'PAYMENT' && m.paidAmount ? ` · ₹${m.paidAmount.toLocaleString('en-IN')}` : ''}</span>}
                {m.pending && m.requestedBy && !m.residents.includes(m.requestedBy) && <div className="small muted">Claimed by {m.requestedBy}</div>}
              </td>
              <td className="small">{m.validUntil ? `${m.active || m.pending ? 'till' : 'expired'} ${fmtDate(m.validUntil)}` : 'no expiry'}</td>
              {isAdmin && (
                <td className="member-actions">
                  {m.pending
                    ? <>
                        <button className="primary small" onClick={() => approve(m)}>Approve</button>
                        <button className="danger small" onClick={() => remove(m, true)}>Reject</button>
                      </>
                    : <button className="icon-btn" title="Remove" onClick={() => remove(m)}><Ic as={X} /></button>}
                </td>
              )}
            </tr>
          ))}
        </tbody>
      </table>
      {isAdmin && (
        <form className="row gap" onSubmit={add}>
          <input className="grow" placeholder="Flat, e.g. B-204" value={form.flatNumber} onChange={(e) => setForm({ ...form, flatNumber: e.target.value })} required />
          <input type="date" title="Valid until (optional)" value={form.validUntil} onChange={(e) => setForm({ ...form, validUntil: e.target.value })} />
          <button className="primary small">Add</button>
        </form>
      )}
    </div>
  )
}
